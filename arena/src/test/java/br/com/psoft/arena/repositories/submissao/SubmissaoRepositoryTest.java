package br.com.psoft.arena.repositories.submissao;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.util.ReflectionTestUtils;

import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.estrategia.EstrategiaAvaliacaoModel;
import br.com.psoft.arena.models.estrategia.TipoEstrategia;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.problema.ProblemaModel;
import br.com.psoft.arena.models.professor.ProfessorModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.estudante.EstudanteRepository;
import br.com.psoft.arena.repositories.estrategia.EstrategiaAvaliacaoRepository;
import br.com.psoft.arena.repositories.problema.ProblemaRepository;
import br.com.psoft.arena.repositories.professor.ProfessorRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;

@DataJpaTest
@DisplayName("SubmissaoRepository - consulta por atividade")
class SubmissaoRepositoryTest {

    @Autowired
    private SubmissaoRepository submissaoRepository;

    @Autowired
    private AtividadeRepository atividadeRepository;

    @Autowired
    private TurmaRepository turmaRepository;

    @Autowired
    private EstudanteRepository estudanteRepository;

    @Autowired
    private ProfessorRepository professorRepository;

    @Autowired
    private ProblemaRepository problemaRepository;

    @Autowired
    private EstrategiaAvaliacaoRepository estrategiaRepository;

    private TurmaModel turma;
    private ProblemaModel problema;
    private EstrategiaAvaliacaoModel estrategia;
    private AtividadeModel atividade;
    private AtividadeModel outraAtividade;
    private SubmissaoModel concluida;
    private EstudanteModel carlos;
    private EstudanteModel maria;

    @BeforeEach
    void setUp() {
        ProfessorModel professor = professorRepository.save(new ProfessorModel("Prof. Giovanni"));

        carlos = estudanteRepository.save(
            new EstudanteModel("Carlos", "124567855", "carlos@exemplo.com")
        );
        maria = estudanteRepository.save(
            new EstudanteModel("Maria", "124256546", "maria@exemplo.com")
        );

        turma = turmaRepository.save(
            new TurmaModel("Projeto de Software", "PSOFT", "2026.1", professor)
        );

        problema = problemaRepository.save(new ProblemaModel(
            "Problema US14",
            "Descrição do problema",
            List.of("RF1"),
            List.of("RP1")
        ));

        estrategia = estrategiaRepository.save(
            EstrategiaAvaliacaoModel.builder()
                .nome("Avaliação por LLM")
                .tipo(TipoEstrategia.CODE_SMELL)
                .descricao("Descrição da estratégia")
                .promptAvaliacao("Prompt de avaliação")
                .build()
        );

        atividade = atividadeRepository.save(
            novaAtividade("Refatoração de módulo", turma, problema, estrategia)
        );
        outraAtividade = atividadeRepository.save(
            novaAtividade("Árvores AVL", turma, problema, estrategia)
        );

        concluida = submissaoRepository.save(submissao(carlos, atividade, 1, StatusSubmissao.CONCLUIDA));
        submissaoRepository.save(submissao(maria, atividade, 1, StatusSubmissao.PROCESSANDO));
        submissaoRepository.save(submissao(carlos, atividade, 2, StatusSubmissao.CONCLUIDA));
        submissaoRepository.save(
            submissao(maria, outraAtividade, 1, StatusSubmissao.CONCLUIDA)
        );
    }

    @Test
    @DisplayName("Deve listar apenas as submissões da atividade informada, da mais recente para a mais antiga")
    void deveListarSubmissoesDaAtividadeOrdenadas() {
        List<SubmissaoModel> resultado = submissaoRepository
            .findByAtividadeIdOrderByDataHoraSubmissaoDescVersaoDescIdDesc(atividade.getId());

        assertThat(resultado).hasSize(3);
        assertThat(resultado)
            .extracting(SubmissaoModel::getAtividadeId)
            .containsOnly(atividade.getId());
        assertThat(resultado.stream().map(SubmissaoModel::getDataHoraSubmissao).toList())
            .isSortedAccordingTo(Comparator.reverseOrder());
        assertThat(resultado)
            .extracting(submissao -> submissao.getEstudante().getMatricula())
            .contains("124567855", "124256546");
    }

    @Test
    @DisplayName("Deve filtrar as submissões da atividade pelo status informado")
    void deveFiltrarSubmissoesDaAtividadePorStatus() {
        List<SubmissaoModel> resultado = submissaoRepository
            .findByAtividadeIdAndStatusOrderByDataHoraSubmissaoDescVersaoDescIdDesc(
                atividade.getId(),
                StatusSubmissao.CONCLUIDA
            );

        assertThat(resultado).hasSize(2);
        assertThat(resultado)
            .extracting(SubmissaoModel::getStatus)
            .containsOnly(StatusSubmissao.CONCLUIDA);
        assertThat(resultado)
            .allSatisfy(submissao -> assertThat(submissao.getAtividadeId()).isEqualTo(atividade.getId()));
    }

    @Test
    @DisplayName("Deve carregar o histórico e o estudante do detalhe sem consulta extra")
    void deveCarregarHistoricoEEstudanteNoDetalhe() {
        SubmissaoModel carregada = submissaoRepository
            .findComHistoricoById(concluida.getId())
            .orElseThrow();

        assertThat(org.hibernate.Hibernate.isInitialized(carregada.getHistorico())).isTrue();
        assertThat(org.hibernate.Hibernate.isInitialized(carregada.getEstudante())).isTrue();
        assertThat(carregada.getHistorico()).hasSize(4);
    }

    @Test
    @DisplayName("Deve usar o id como desempate quando data e versão são iguais")
    void deveDesempatarPeloIdQuandoDataEVersaoSaoIguais() {
        LocalDateTime mesmaData = LocalDateTime.of(2026, 11, 28, 14, 20);
        AtividadeModel atividadeEmpate = atividadeRepository.save(
            novaAtividade("Atividade com empate", turma, problema, estrategia)
        );

        SubmissaoModel menorId = submissao(carlos, atividadeEmpate, 1, StatusSubmissao.CONCLUIDA);
        ReflectionTestUtils.setField(menorId, "dataHoraSubmissao", mesmaData);
        menorId = submissaoRepository.saveAndFlush(menorId);

        SubmissaoModel maiorId = submissao(maria, atividadeEmpate, 1, StatusSubmissao.CONCLUIDA);
        ReflectionTestUtils.setField(maiorId, "dataHoraSubmissao", mesmaData);
        maiorId = submissaoRepository.saveAndFlush(maiorId);

        List<SubmissaoModel> resultado = submissaoRepository
            .findByAtividadeIdOrderByDataHoraSubmissaoDescVersaoDescIdDesc(atividadeEmpate.getId());

        assertThat(resultado)
            .extracting(SubmissaoModel::getId)
            .containsExactly(maiorId.getId(), menorId.getId());
    }

    @Test
    @DisplayName("Deve usar a versão como desempate quando apenas a data é igual")
    void deveDesempatarPelaVersaoQuandoDataEIgual() {
        LocalDateTime mesmaData = LocalDateTime.of(2026, 11, 28, 15, 0);
        AtividadeModel atividadeVersao = atividadeRepository.save(
            novaAtividade("Atividade com empate de data", turma, problema, estrategia)
        );

        SubmissaoModel versao2 = submissao(carlos, atividadeVersao, 2, StatusSubmissao.CONCLUIDA);
        ReflectionTestUtils.setField(versao2, "dataHoraSubmissao", mesmaData);
        versao2 = submissaoRepository.saveAndFlush(versao2);

        SubmissaoModel versao1 = submissao(carlos, atividadeVersao, 1, StatusSubmissao.CONCLUIDA);
        ReflectionTestUtils.setField(versao1, "dataHoraSubmissao", mesmaData);
        versao1 = submissaoRepository.saveAndFlush(versao1);

        List<SubmissaoModel> resultado = submissaoRepository
            .findByAtividadeIdOrderByDataHoraSubmissaoDescVersaoDescIdDesc(atividadeVersao.getId());

        assertThat(resultado).hasSize(2);
        assertThat(resultado)
            .extracting(SubmissaoModel::getVersao)
            .containsExactly(2, 1);
    }

    @Test
    @DisplayName("Deve devolver lista vazia quando a atividade não possui submissões do status informado")
    void deveDevolverListaVaziaParaStatusSemSubmissoes() {
        List<SubmissaoModel> resultado = submissaoRepository
            .findByAtividadeIdAndStatusOrderByDataHoraSubmissaoDescVersaoDescIdDesc(
                atividade.getId(),
                StatusSubmissao.FALHA
            );

        assertThat(resultado).isEmpty();
    }

    private AtividadeModel novaAtividade(
        String titulo,
        TurmaModel turma,
        ProblemaModel problema,
        EstrategiaAvaliacaoModel estrategia
    ) {
        AtividadeModel atividade = new AtividadeModel(
            titulo,
            "Descrição de " + titulo,
            LocalDateTime.now().plusDays(7)
        );
        atividade.setTurma(turma);
        atividade.definirProblema(problema);
        atividade.definirEstrategia(estrategia);

        return atividade;
    }

    private SubmissaoModel submissao(
        EstudanteModel estudante,
        AtividadeModel atividade,
        int versao,
        StatusSubmissao status
    ) {
        SubmissaoModel submissao = new SubmissaoModel(
            estudante,
            atividade.getId(),
            "public class Solucao { }",
            versao
        );
        submissao.encaminharParaFila();
        submissao.iniciarProcessamento();
        if (status == StatusSubmissao.CONCLUIDA) {
            submissao.concluir();
        }

        return submissao;
    }
}
