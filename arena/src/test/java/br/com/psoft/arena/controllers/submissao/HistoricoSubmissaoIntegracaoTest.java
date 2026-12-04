package br.com.psoft.arena.controllers.submissao;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.avaliacao.NotaFinal;
import br.com.psoft.arena.models.estrategia.EstrategiaAvaliacaoModel;
import br.com.psoft.arena.models.estrategia.TipoEstrategia;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.problema.ProblemaModel;
import br.com.psoft.arena.models.professor.ProfessorModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.estrategia.EstrategiaAvaliacaoRepository;
import br.com.psoft.arena.repositories.estudante.EstudanteRepository;
import br.com.psoft.arena.repositories.notificacao.NotificacaoRepository;
import br.com.psoft.arena.repositories.problema.ProblemaRepository;
import br.com.psoft.arena.repositories.professor.ProfessorRepository;
import br.com.psoft.arena.repositories.submissao.HistoricoStatusSubmissaoRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;

/**
 * Testes de integração da US13: histórico de submissões do estudante e
 * consulta de detalhe, cobrindo visibilidade da nota, múltiplas versões,
 * propriedade da submissão e contrato de estudante inexistente.
 */
@SpringBootTest
@AutoConfigureMockMvc
class HistoricoSubmissaoIntegracaoTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProfessorRepository professorRepository;

    @Autowired
    private EstudanteRepository estudanteRepository;

    @Autowired
    private TurmaRepository turmaRepository;

    @Autowired
    private AtividadeRepository atividadeRepository;

    @Autowired
    private ProblemaRepository problemaRepository;

    @Autowired
    private EstrategiaAvaliacaoRepository estrategiaRepository;

    @Autowired
    private SubmissaoRepository submissaoRepository;

    @Autowired
    private HistoricoStatusSubmissaoRepository historicoRepository;

    @Autowired
    private AvaliacaoRepository avaliacaoRepository;

    @Autowired
    private NotificacaoRepository notificacaoRepository;

    private EstudanteModel carlos;
    private EstudanteModel maria;
    private EstudanteModel semSubmissoes;
    private AtividadeModel atividade;
    private SubmissaoModel versao2;
    private SubmissaoModel versao1ComFalha;

    @BeforeEach
    void setUp() {
        limparDados();

        ProfessorModel professor = professorRepository.save(
            new ProfessorModel("Prof. US13")
        );

        carlos = estudanteRepository.save(
            new EstudanteModel("Carlos US13", "US13-" + System.nanoTime(), "carlos.us13@arena.psoft.ufcg.edu.br")
        );
        maria = estudanteRepository.save(
            new EstudanteModel("Maria US13", "US13-B-" + System.nanoTime(), "maria.us13@arena.psoft.ufcg.edu.br")
        );
        semSubmissoes = estudanteRepository.save(
            new EstudanteModel("Sem Submissões", "US13-C-" + System.nanoTime(), "sem.us13@arena.psoft.ufcg.edu.br")
        );

        TurmaModel turma = turmaRepository.save(
            new TurmaModel("Turma US13", "PSOFT-US13-" + System.nanoTime(), "2026.1", professor)
        );

        ProblemaModel problema = problemaRepository.save(new ProblemaModel(
            "Problema US13",
            "Descrição do problema",
            java.util.List.of("RF1"),
            java.util.List.of("RP1")
        ));

        EstrategiaAvaliacaoModel estrategia = estrategiaRepository.save(
            EstrategiaAvaliacaoModel.builder()
                .nome("Avaliação US13")
                .tipo(TipoEstrategia.CODE_SMELL)
                .descricao("Descrição da estratégia")
                .promptAvaliacao("Prompt de avaliação")
                .build()
        );

        atividade = new AtividadeModel(
            "Atividade US13",
            "Descrição da atividade",
            LocalDateTime.now().plusDays(7)
        );
        atividade.setTurma(turma);
        atividade.definirProblema(problema);
        atividade.definirEstrategia(estrategia);
        atividade = atividadeRepository.save(atividade);

        versao1ComFalha = submissaoRepository.save(
            submissao(carlos, 1, StatusSubmissao.FALHA)
        );
        versao2 = submissaoRepository.save(
            submissao(carlos, 2, StatusSubmissao.CONCLUIDA)
        );
        SubmissaoModel mariaConcluida = submissaoRepository.save(
            submissao(maria, 1, StatusSubmissao.CONCLUIDA)
        );

        // Avaliações persistidas antes da conclusão. A da submissão em FALHA
        // serve para provar que a nota não vaza quando o estado não é CONCLUIDA.
        avaliacaoRepository.save(new AvaliacaoModel(
            versao1ComFalha,
            new NotaFinal(new BigDecimal("4.0"), "Evidências da falha", "Justificativa da falha")
        ));
        avaliacaoRepository.save(new AvaliacaoModel(
            versao2,
            new NotaFinal(new BigDecimal("9.5"), "Evidências da versão 2", "Justificativa da versão 2")
        ));
        avaliacaoRepository.save(new AvaliacaoModel(
            mariaConcluida,
            new NotaFinal(new BigDecimal("7.0"), "Evidências da Maria", "Justificativa da Maria")
        ));
    }

    @Test
    @DisplayName("Deve listar o histórico com múltiplas versões e nota apenas das concluídas")
    void deveListarHistoricoComMultiplasVersoesENotaSomenteDasConcluidas() throws Exception {
        mockMvc.perform(get("/estudantes/{estudanteId}/historico-submissoes", carlos.getId())
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].submissaoId").value(versao2.getId()))
            .andExpect(jsonPath("$[0].versao").value(2))
            .andExpect(jsonPath("$[0].status").value("CONCLUIDA"))
            .andExpect(jsonPath("$[0].atividadeId").value(atividade.getId()))
            .andExpect(jsonPath("$[0].atividadeTitulo").value("Atividade US13"))
            .andExpect(jsonPath("$[0].turmaNome").value("Turma US13"))
            .andExpect(jsonPath("$[0].nota").value(9.5))
            .andExpect(jsonPath("$[1].submissaoId").value(versao1ComFalha.getId()))
            .andExpect(jsonPath("$[1].versao").value(1))
            .andExpect(jsonPath("$[1].status").value("FALHA"))
            .andExpect(jsonPath("$[1].nota").value(nullValue()));
    }

    @Test
    @DisplayName("Deve detalhar a própria submissão concluída com a nota")
    void deveDetalharPropriaSubmissaoConcluidaComNota() throws Exception {
        mockMvc.perform(get("/estudantes/{estudanteId}/historico-submissoes/{submissaoId}",
                carlos.getId(), versao2.getId())
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.submissaoId").value(versao2.getId()))
            .andExpect(jsonPath("$.versao").value(2))
            .andExpect(jsonPath("$.status").value("CONCLUIDA"))
            .andExpect(jsonPath("$.nota").value(9.5));
    }

    @Test
    @DisplayName("Não deve expor nota de submissão não concluída mesmo com avaliação persistida")
    void naoDeveExporNotaDeSubmissaoNaoConcluida() throws Exception {
        mockMvc.perform(get("/estudantes/{estudanteId}/historico-submissoes/{submissaoId}",
                carlos.getId(), versao1ComFalha.getId())
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("FALHA"))
            .andExpect(jsonPath("$.nota").value(nullValue()));
    }

    @Test
    @DisplayName("Deve retornar 404 ao detalhar submissão de outro estudante")
    void deveRetornar404AoDetalharSubmissaoDeOutroEstudante() throws Exception {
        mockMvc.perform(get("/estudantes/{estudanteId}/historico-submissoes/{submissaoId}",
                maria.getId(), versao2.getId()))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Deve retornar lista vazia para estudante sem submissões")
    void deveRetornarListaVaziaParaEstudanteSemSubmissoes() throws Exception {
        mockMvc.perform(get("/estudantes/{estudanteId}/historico-submissoes", semSubmissoes.getId())
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("Estudante inexistente deve seguir o mesmo contrato 404 da listagem de notificações")
    void estudanteInexistenteDeveRetornar404NaListagemENoDetalhe() throws Exception {
        Long inexistente = 999_999L;

        mockMvc.perform(get("/estudantes/{estudanteId}/historico-submissoes", inexistente))
            .andExpect(status().isNotFound());

        mockMvc.perform(get("/estudantes/{estudanteId}/historico-submissoes/{submissaoId}",
                inexistente, versao2.getId()))
            .andExpect(status().isNotFound());

        // Contrato compartilhado: a consulta de notificações do mesmo estudante
        // inexistente também responde 404.
        mockMvc.perform(get("/notificacoes/estudante/{estudanteId}", inexistente))
            .andExpect(status().isNotFound());
    }

    private SubmissaoModel submissao(
        EstudanteModel estudante,
        int versao,
        StatusSubmissao statusFinal
    ) {
        SubmissaoModel submissao = new SubmissaoModel(
            estudante,
            atividade.getId(),
            "public class Solucao { }",
            versao
        );
        submissao.encaminharParaFila();
        submissao.iniciarProcessamento();

        if (statusFinal == StatusSubmissao.CONCLUIDA) {
            submissao.concluir();
        } else if (statusFinal == StatusSubmissao.FALHA) {
            submissao.falhar("Falha simulada da US13");
        }

        return submissao;
    }

    private void limparDados() {
        notificacaoRepository.deleteAll();
        avaliacaoRepository.deleteAll();
        historicoRepository.deleteAll();
        submissaoRepository.deleteAll();
        atividadeRepository.deleteAll();
        turmaRepository.deleteAll();
        problemaRepository.deleteAll();
        estrategiaRepository.deleteAll();
        estudanteRepository.deleteAll();
        professorRepository.deleteAll();
    }
}
