package br.com.psoft.arena.repositories.feedback;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.repository.CrudRepository;

import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.avaliacao.NotaFinal;
import br.com.psoft.arena.models.estrategia.EstrategiaAvaliacaoModel;
import br.com.psoft.arena.models.estrategia.TipoEstrategia;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.feedback.FeedbackModel;
import br.com.psoft.arena.models.feedback.PosicaoFeedback;
import br.com.psoft.arena.models.problema.ProblemaModel;
import br.com.psoft.arena.models.professor.ProfessorModel;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.models.turma.TurmaModel;

@DataJpaTest
@DisplayName("FeedbackRepository (US19)")
class FeedbackRepositoryTest {

    private static final LocalDateTime BASE = LocalDateTime.of(2026, 12, 7, 9, 0);

    @Autowired
    private FeedbackRepository feedbackRepository;

    @Autowired
    private TestEntityManager em;

    private EstudanteModel carlos;
    private EstudanteModel maria;
    private AvaliacaoModel avaliacaoCarlos;
    private AvaliacaoModel avaliacaoMaria;
    private AvaliacaoModel segundaAvaliacaoCarlos;
    private TurmaModel turmaDoProfessor;
    private TurmaModel turmaDoOutroProfessor;

    @BeforeEach
    void setUp() {
        ProfessorModel responsavel = em.persist(new ProfessorModel("Prof. Responsável"));
        ProfessorModel outro = em.persist(new ProfessorModel("Prof. Outro"));
        turmaDoProfessor = em.persist(new TurmaModel("Turma A", "T-A", "2026.2", responsavel));
        turmaDoOutroProfessor = em.persist(new TurmaModel("Turma B", "T-B", "2026.2", outro));

        carlos = em.persist(new EstudanteModel("Carlos", "R1", "r1@arena.psoft.ufcg.edu.br"));
        maria = em.persist(new EstudanteModel("Maria", "R2", "r2@arena.psoft.ufcg.edu.br"));

        AtividadeModel atividadeA = atividade(turmaDoProfessor, "Atividade A");
        AtividadeModel atividadeB = atividade(turmaDoOutroProfessor, "Atividade B");

        avaliacaoCarlos = avaliacao(submissao(carlos, atividadeA, 1));
        avaliacaoMaria = avaliacao(submissao(maria, atividadeB, 1));
        segundaAvaliacaoCarlos = avaliacao(submissao(carlos, atividadeA, 2));
    }

    @Test
    @DisplayName("lista os feedbacks do estudante para uma submissão em ordem cronológica")
    void listaDoEstudantePorSubmissaoEmOrdemCronologica() {
        FeedbackModel segundo = feedback(avaliacaoCarlos, carlos, BASE.plusHours(2), PosicaoFeedback.DISCORDO);
        FeedbackModel primeiro = feedback(avaliacaoCarlos, carlos, BASE, PosicaoFeedback.CONCORDO);
        em.flush();

        List<FeedbackModel> feedbacks = feedbackRepository.listarDoEstudantePorSubmissao(
            carlos.getId(),
            avaliacaoCarlos.getSubmissao().getId()
        );

        assertThat(feedbacks).extracting(FeedbackModel::getId)
            .containsExactly(primeiro.getId(), segundo.getId());
        assertThat(feedbackRepository.findAll()).hasSize(2);
    }

    @Test
    @DisplayName("desempata pela data e, quando as datas são iguais, pelo identificador")
    void desempataDataEmpatadaPeloIdentificador() {
        // Inseridos fora da ordem esperada: o segundo a ser gravado tem data anterior.
        FeedbackModel maisAntigo = feedback(avaliacaoCarlos, carlos, BASE, PosicaoFeedback.CONCORDO);
        FeedbackModel maisRecente = feedback(avaliacaoCarlos, carlos, BASE.plusMinutes(1), PosicaoFeedback.DISCORDO);
        FeedbackModel empateDoPrimeiro = feedback(avaliacaoCarlos, carlos, BASE, PosicaoFeedback.DISCORDO);
        em.flush();

        List<FeedbackModel> feedbacks = feedbackRepository.listarDoEstudantePorSubmissao(
            carlos.getId(),
            avaliacaoCarlos.getSubmissao().getId()
        );

        assertThat(feedbacks).extracting(FeedbackModel::getId)
            .containsExactly(
                maisAntigo.getId(),
                empateDoPrimeiro.getId(),
                maisRecente.getId()
            );
    }

    @Test
    @DisplayName("não mistura feedbacks de avaliações diferentes do mesmo estudante")
    void naoMisturaAvaliacoesDiferentes() {
        FeedbackModel daPrimeira = feedback(avaliacaoCarlos, carlos, BASE, PosicaoFeedback.CONCORDO);
        feedback(segundaAvaliacaoCarlos, carlos, BASE.plusMinutes(1), PosicaoFeedback.DISCORDO);
        em.flush();

        assertThat(feedbackRepository.listarDoEstudantePorSubmissao(
            carlos.getId(),
            avaliacaoCarlos.getSubmissao().getId()
        )).extracting(FeedbackModel::getId).containsExactly(daPrimeira.getId());
    }

    @Test
    @DisplayName("não mistura feedbacks de estudantes diferentes para a mesma submissão")
    void naoMisturaEstudantesDiferentes() {
        FeedbackModel doCarlos = feedback(avaliacaoCarlos, carlos, BASE, PosicaoFeedback.CONCORDO);
        feedback(avaliacaoCarlos, maria, BASE.plusMinutes(1), PosicaoFeedback.DISCORDO);
        em.flush();

        assertThat(feedbackRepository.listarDoEstudantePorSubmissao(
            carlos.getId(),
            avaliacaoCarlos.getSubmissao().getId()
        )).extracting(FeedbackModel::getId).containsExactly(doCarlos.getId());
    }

    @Test
    @DisplayName("lista todos os feedbacks do estudante em ordem cronológica, sem os de outros estudantes")
    void listaTodosDoEstudante() {
        FeedbackModel primeiro = feedback(avaliacaoCarlos, carlos, BASE, PosicaoFeedback.CONCORDO);
        FeedbackModel segundo = feedback(segundaAvaliacaoCarlos, carlos, BASE.plusMinutes(30), PosicaoFeedback.DISCORDO);
        feedback(avaliacaoMaria, maria, BASE, PosicaoFeedback.CONCORDO);
        em.flush();

        assertThat(feedbackRepository.listarDoEstudante(carlos.getId(), null, null))
            .extracting(FeedbackModel::getId)
            .containsExactly(primeiro.getId(), segundo.getId());
    }

    @Test
    @DisplayName("filtra os feedbacks do estudante por atividade e por submissão, isoladamente e em conjunto")
    void filtraDoEstudantePorAtividadeESubmissao() {
        Long atividadeA = avaliacaoCarlos.getSubmissao().getAtividadeId();
        Long submissaoDaSegunda = segundaAvaliacaoCarlos.getSubmissao().getId();

        feedback(avaliacaoCarlos, carlos, BASE, PosicaoFeedback.CONCORDO);
        FeedbackModel daSegunda = feedback(segundaAvaliacaoCarlos, carlos, BASE.plusMinutes(1), PosicaoFeedback.DISCORDO);
        em.flush();

        assertThat(feedbackRepository.listarDoEstudante(carlos.getId(), atividadeA, null)).hasSize(2);
        assertThat(feedbackRepository.listarDoEstudante(carlos.getId(), atividadeA + 999, null)).isEmpty();
        assertThat(feedbackRepository.listarDoEstudante(carlos.getId(), null, submissaoDaSegunda))
            .extracting(FeedbackModel::getId).containsExactly(daSegunda.getId());
        assertThat(feedbackRepository.listarDoEstudante(carlos.getId(), atividadeA, submissaoDaSegunda))
            .hasSize(1);
        assertThat(feedbackRepository.listarDoEstudante(carlos.getId(), atividadeA + 999, submissaoDaSegunda))
            .isEmpty();
    }

    @Test
    @DisplayName("lista os feedbacks do professor apenas das turmas informadas")
    void listaApenasDasTurmasInformadas() {
        FeedbackModel daTurmaA = feedback(avaliacaoCarlos, carlos, BASE, PosicaoFeedback.CONCORDO);
        feedback(avaliacaoMaria, maria, BASE.plusMinutes(5), PosicaoFeedback.DISCORDO);
        em.flush();

        List<FeedbackModel> feedbacks = feedbackRepository.listarDasTurmas(
            List.of(turmaDoProfessor.getId()),
            null,
            null
        );

        assertThat(feedbacks).extracting(FeedbackModel::getId).containsExactly(daTurmaA.getId());
    }

    @Test
    @DisplayName("lista os feedbacks de todas as turmas informadas quando o professor tem mais de uma")
    void listaDeTodasAsTurmas() {
        FeedbackModel daTurmaA = feedback(avaliacaoCarlos, carlos, BASE, PosicaoFeedback.CONCORDO);
        FeedbackModel daTurmaB = feedback(avaliacaoMaria, maria, BASE.plusMinutes(5), PosicaoFeedback.DISCORDO);
        em.flush();

        assertThat(feedbackRepository.listarDasTurmas(
            List.of(turmaDoProfessor.getId(), turmaDoOutroProfessor.getId()),
            null,
            null
        )).extracting(FeedbackModel::getId).containsExactly(daTurmaA.getId(), daTurmaB.getId());
    }

    @Test
    @DisplayName("lista vazia quando o conjunto de turmas é vazio, sem lançar exceção")
    void listaVaziaSemTurmas() {
        feedback(avaliacaoCarlos, carlos, BASE, PosicaoFeedback.CONCORDO);
        em.flush();

        assertThat(feedbackRepository.listarDasTurmas(List.of(), null, null)).isEmpty();
    }

    @Test
    @DisplayName("filtra os feedbacks do professor por atividade")
    void filtraPorAtividade() {
        feedback(avaliacaoCarlos, carlos, BASE, PosicaoFeedback.CONCORDO);
        em.flush();

        assertThat(feedbackRepository.listarDasTurmas(
            List.of(turmaDoProfessor.getId()),
            avaliacaoCarlos.getSubmissao().getAtividadeId(),
            null
        )).hasSize(1);

        assertThat(feedbackRepository.listarDasTurmas(
            List.of(turmaDoProfessor.getId()),
            avaliacaoCarlos.getSubmissao().getAtividadeId() + 999,
            null
        )).isEmpty();
    }

    @Test
    @DisplayName("filtra os feedbacks do professor por submissão, sem vazar submissão de outra turma")
    void filtraPorSubmissao() {
        FeedbackModel daPrimeira = feedback(avaliacaoCarlos, carlos, BASE, PosicaoFeedback.CONCORDO);
        feedback(segundaAvaliacaoCarlos, carlos, BASE.plusMinutes(1), PosicaoFeedback.DISCORDO);
        FeedbackModel daTurmaB = feedback(avaliacaoMaria, maria, BASE, PosicaoFeedback.CONCORDO);
        em.flush();

        assertThat(feedbackRepository.listarDasTurmas(
            List.of(turmaDoProfessor.getId()),
            null,
            avaliacaoCarlos.getSubmissao().getId()
        )).extracting(FeedbackModel::getId).containsExactly(daPrimeira.getId());

        assertThat(feedbackRepository.listarDasTurmas(
            List.of(turmaDoProfessor.getId()),
            null,
            avaliacaoMaria.getSubmissao().getId()
        )).isEmpty();

        assertThat(feedbackRepository.listarDasTurmas(
            List.of(turmaDoOutroProfessor.getId()),
            null,
            null
        )).extracting(FeedbackModel::getId).containsExactly(daTurmaB.getId());
    }

    @Test
    @DisplayName("busca o feedback com os detalhes necessários à montagem do DTO")
    void buscaComDetalhes() {
        FeedbackModel feedback = feedback(avaliacaoCarlos, carlos, BASE, PosicaoFeedback.DISCORDO);
        em.flush();
        em.clear();

        FeedbackModel encontrado = feedbackRepository.buscarComDetalhes(feedback.getId()).orElseThrow();

        assertThat(encontrado.getId()).isEqualTo(feedback.getId());
        assertThat(encontrado.getEstudante().getMatricula()).isEqualTo("R1");
        assertThat(encontrado.getAvaliacao().getSubmissao().getAtividadeId())
            .isEqualTo(avaliacaoCarlos.getSubmissao().getAtividadeId());
        assertThat(feedbackRepository.buscarComDetalhes(feedback.getId() + 999)).isEmpty();
    }

    @Test
    @DisplayName("o feedback é imutável: a entidade não tem setters, campos públicos mutáveis nem métodos de edição")
    void entidadeNaoExpoeEscrita() {
        assertThat(FeedbackModel.class).as("sanidade do teste de reflexão").isNotNull();
        List<String> setters = Arrays.stream(FeedbackModel.class.getDeclaredMethods())
            .filter(method -> Modifier.isPublic(method.getModifiers()))
            .map(Method::getName)
            .filter(name -> name.startsWith("set") || name.startsWith("update") || name.startsWith("alterar"))
            .toList();
        List<String> camposPublicos = Arrays.stream(FeedbackModel.class.getDeclaredFields())
            .filter(field -> Modifier.isPublic(field.getModifiers()) && !Modifier.isFinal(field.getModifiers()))
            .map(field -> field.getName())
            .toList();

        assertThat(setters).isEmpty();
        assertThat(camposPublicos).isEmpty();
        assertThat(Arrays.stream(FeedbackModel.class.getDeclaredConstructors())
            .noneMatch(constructor -> Modifier.isPublic(constructor.getModifiers())
                && constructor.getParameterCount() == 0))
            .as("não existe construtor público vazio para criar registro inconsistente")
            .isTrue();
    }

    @Test
    @DisplayName("o repository só declara consultas: nenhum método de remoção ou atualização")
    void repositoryNaoExpoeOperacoesDeRemocaoOuAtualizacao() {
        Set<String> proprios = Arrays.stream(FeedbackRepository.class.getDeclaredMethods())
            .filter(method -> !method.isSynthetic() && !method.isBridge())
            .map(Method::getName)
            .collect(Collectors.toSet());

        assertThat(proprios).containsExactlyInAnyOrder(
            "buscarComDetalhes",
            "findTopByAvaliacaoIdOrderByDataHoraEnvioDescIdDesc",
            "listarDoEstudantePorSubmissao",
            "listarDoEstudante",
            "listarDasTurmas"
        );
        assertThat(proprios).noneMatch(nome -> nome.toLowerCase().contains("delete")
            || nome.toLowerCase().contains("remove")
            || nome.toLowerCase().contains("update")
            || nome.toLowerCase().contains("save"));
    }

    @Test
    @DisplayName("um novo envio para a mesma avaliação cria outro registro, sem sobrescrever o anterior")
    void novoEnvioAcrescentaRegistro() {
        FeedbackModel primeiro = feedback(avaliacaoCarlos, carlos, BASE, PosicaoFeedback.DISCORDO);
        em.flush();

        FeedbackModel segundo = feedback(avaliacaoCarlos, carlos, BASE.plusMinutes(1), PosicaoFeedback.CONCORDO);
        em.flush();

        assertThat(feedbackRepository.findAll()).hasSize(2);
        assertThat(feedbackRepository.findById(primeiro.getId()).orElseThrow())
            .extracting(FeedbackModel::getComentario).isEqualTo("Comentário");
        assertThat(segundo.getId()).isNotEqualTo(primeiro.getId());
    }

    private AtividadeModel atividade(TurmaModel turma, String titulo) {
        AtividadeModel atividade = new AtividadeModel(
            titulo,
            "Descrição",
            LocalDateTime.now().plusDays(7)
        );
        atividade.setTurma(turma);
        atividade.definirProblema(em.persist(new ProblemaModel(
            "Problema " + titulo,
            "Descrição",
            List.of("RF1"),
            List.of("RP1")
        )));
        atividade.definirEstrategia(em.persist(EstrategiaAvaliacaoModel.builder()
            .nome("Estratégia " + titulo)
            .tipo(TipoEstrategia.CODE_SMELL)
            .descricao("Descrição")
            .promptAvaliacao("Prompt")
            .build()));

        return em.persist(atividade);
    }

    private SubmissaoModel submissao(EstudanteModel estudante, AtividadeModel atividade, int versao) {
        SubmissaoModel submissao = new SubmissaoModel(
            estudante,
            atividade.getId(),
            "public class Solucao { }",
            versao
        );
        submissao.encaminharParaFila();
        submissao.iniciarProcessamento();
        submissao.concluir();

        return em.persist(submissao);
    }

    private AvaliacaoModel avaliacao(SubmissaoModel submissao) {
        return em.persist(new AvaliacaoModel(
            submissao,
            new NotaFinal(new BigDecimal("8.5"), "Evidências", "Justificativa")
        ));
    }

    private FeedbackModel feedback(
        AvaliacaoModel avaliacao,
        EstudanteModel estudante,
        LocalDateTime dataHora,
        PosicaoFeedback posicao
    ) {
        return em.persist(new FeedbackModel(
            avaliacao,
            estudante,
            "Comentário",
            posicao,
            dataHora
        ));
    }
}
