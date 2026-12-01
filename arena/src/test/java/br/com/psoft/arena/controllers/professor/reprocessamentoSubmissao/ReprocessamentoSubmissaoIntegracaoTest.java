package br.com.psoft.arena.controllers.professor.reprocessamentoSubmissao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.estrategia.EstrategiaAvaliacaoModel;
import br.com.psoft.arena.models.estrategia.TipoEstrategia;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.notificacao.NotificacaoModel;
import br.com.psoft.arena.models.problema.ProblemaModel;
import br.com.psoft.arena.models.professor.ProfessorModel;
import br.com.psoft.arena.models.submissao.HistoricoStatusSubmissaoModel;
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
import br.com.psoft.arena.services.submissao.FilaSubmissao;
import br.com.psoft.arena.services.submissao.reprocessamentoSubmissao.ReprocessamentoSubmissaoService;
import br.com.psoft.arena.support.AvaliadorControlavel;

/**
 * Testes de integração da US12: reprocessamento de submissões em falha,
 * incluindo a serialização de solicitações concorrentes.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ReprocessamentoSubmissaoIntegracaoTest {

    private static final Duration TEMPO_MAXIMO = Duration.ofSeconds(20);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ReprocessamentoSubmissaoService reprocessamentoService;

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

    @Autowired
    private AvaliadorControlavel avaliadorControlavel;

    @Autowired
    private FilaSubmissao filaSubmissao;

    private ProfessorModel professor;
    private SubmissaoModel submissao;

    @BeforeEach
    void setUp() {
        avaliadorControlavel.reiniciar();
        filaSubmissao.limpar();
        limparDados();

        professor = professorRepository.save(new ProfessorModel("Prof. US12"));

        EstudanteModel estudante = estudanteRepository.save(
            new EstudanteModel("Estudante US12", "US12-" + System.nanoTime(), "us12@arena.psoft.ufcg.edu.br")
        );

        TurmaModel turma = turmaRepository.save(
            new TurmaModel("Turma US12", "PSOFT-US12-" + System.nanoTime(), "2026.1", professor)
        );

        ProblemaModel problema = problemaRepository.save(new ProblemaModel(
            "Problema US12",
            "Descrição do problema",
            java.util.List.of("RF1"),
            java.util.List.of("RP1")
        ));

        EstrategiaAvaliacaoModel estrategia = estrategiaRepository.save(
            EstrategiaAvaliacaoModel.builder()
                .nome("Avaliação US12")
                .tipo(TipoEstrategia.CODE_SMELL)
                .descricao("Descrição da estratégia")
                .promptAvaliacao("Prompt de avaliação")
                .build()
        );

        AtividadeModel atividade = new AtividadeModel(
            "Atividade US12",
            "Descrição da atividade",
            LocalDateTime.now().plusDays(7)
        );
        atividade.setTurma(turma);
        atividade.definirProblema(problema);
        atividade.definirEstrategia(estrategia);
        atividade = atividadeRepository.save(atividade);

        submissao = new SubmissaoModel(estudante, atividade.getId(), "print('hello')", 1);
        submissao.encaminharParaFila();
        submissao.iniciarProcessamento();
        submissao.falhar("Erro interno na avaliação");
        submissao = submissaoRepository.save(submissao);
    }

    @AfterEach
    void tearDown() {
        avaliadorControlavel.liberarAvaliacoes();
        await().atMost(TEMPO_MAXIMO).until(() -> filaSubmissao.estaVazia());
        await().atMost(TEMPO_MAXIMO).until(() ->
            submissaoRepository.findById(submissao.getId())
                .map(atual -> atual.getStatus() != StatusSubmissao.PROCESSANDO)
                .orElse(true)
        );
    }

    @Test
    @DisplayName("Deve reprocessar via endpoint e manter código, versão e uma única notificação")
    void deveReprocessarViaEndpoint() throws Exception {
        avaliadorControlavel.segurarAvaliacoes();

        mockMvc.perform(post("/api/professor/{professorId}/submissoes/{submissaoId}/reprocessar",
                professor.getId(), submissao.getId()))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.submissaoId").value(submissao.getId()))
            .andExpect(jsonPath("$.atividadeId").value(submissao.getAtividadeId()))
            .andExpect(jsonPath("$.versao").value(1))
            .andExpect(jsonPath("$.statusAtual").value("EM_FILA"))
            .andExpect(jsonPath("$.mensagem").isNotEmpty());

        SubmissaoModel atual = submissaoRepository.findById(submissao.getId()).orElseThrow();
        assertThat(atual.getCodigoFonte()).isEqualTo("print('hello')");
        assertThat(atual.getVersao()).isEqualTo(1);

        await().atMost(TEMPO_MAXIMO).untilAsserted(() ->
            assertThat(notificacoesReprocessamento(submissao.getId())).hasSize(1)
        );
        assertThat(eventosReprocessamento(submissao.getId())).hasSize(1);

        avaliadorControlavel.liberarAvaliacoes();
        await().atMost(TEMPO_MAXIMO).untilAsserted(() ->
            assertThat(submissaoRepository.findById(submissao.getId()).orElseThrow().getStatus())
                .isEqualTo(StatusSubmissao.CONCLUIDA)
        );

        mockMvc.perform(post("/api/professor/{professorId}/submissoes/{submissaoId}/reprocessar",
                professor.getId(), submissao.getId()))
            .andExpect(status().isUnprocessableContent());
    }

    @Test
    @DisplayName("Solicitações concorrentes de reprocessamento devem produzir apenas um sucesso")
    void solicitacoesConcorrentesDevemProduzirApenasUmSucesso() throws Exception {
        avaliadorControlavel.segurarAvaliacoes();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch largada = new CountDownLatch(1);

        Callable<Object> tentativa = () -> {
            largada.await(10, TimeUnit.SECONDS);

            try {
                return reprocessamentoService.reprocessar(professor.getId(), submissao.getId());
            } catch (RuntimeException erro) {
                return erro;
            }
        };

        try {
            Future<Object> primeira = executor.submit(tentativa);
            Future<Object> segunda = executor.submit(tentativa);
            largada.countDown();

            Object resultadoPrimeira = primeira.get(20, TimeUnit.SECONDS);
            Object resultadoSegunda = segunda.get(20, TimeUnit.SECONDS);

            long sucessos = List.of(resultadoPrimeira, resultadoSegunda).stream()
                .filter(resultado -> resultado instanceof SubmissaoModel)
                .count();
            long recusas = List.of(resultadoPrimeira, resultadoSegunda).stream()
                .filter(resultado -> resultado instanceof BusinessRuleException)
                .count();

            assertThat(sucessos).isEqualTo(1);
            assertThat(recusas).isEqualTo(1);

            SubmissaoModel atual = submissaoRepository.findById(submissao.getId()).orElseThrow();
            assertThat(atual.getStatus())
                .isIn(StatusSubmissao.EM_FILA, StatusSubmissao.PROCESSANDO);
            assertThat(atual.getVersao()).isEqualTo(1);
            assertThat(atual.getCodigoFonte()).isEqualTo("print('hello')");

            // Apenas a primeira solicitação gerou o evento de reprocessamento,
            // sua notificação e o reenfileiramento.
            assertThat(eventosReprocessamento(submissao.getId())).hasSize(1);
            await().atMost(TEMPO_MAXIMO).untilAsserted(() ->
                assertThat(notificacoesReprocessamento(submissao.getId())).hasSize(1)
            );
        } finally {
            executor.shutdownNow();
        }
    }

    private List<HistoricoStatusSubmissaoModel> eventosReprocessamento(Long submissaoId) {
        return historicoRepository
            .findBySubmissaoIdOrderByDataHoraAscIdAsc(submissaoId)
            .stream()
            .filter(evento -> evento.getStatus() == StatusSubmissao.EM_FILA)
            .filter(HistoricoStatusSubmissaoModel::isNotificavel)
            .toList();
    }

    private List<NotificacaoModel> notificacoesReprocessamento(Long submissaoId) {
        return notificacaoRepository
            .findBySubmissaoIdOrderByDataHoraAscIdAsc(submissaoId)
            .stream()
            .filter(notificacao -> notificacao.getStatus() == StatusSubmissao.EM_FILA)
            .toList();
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
