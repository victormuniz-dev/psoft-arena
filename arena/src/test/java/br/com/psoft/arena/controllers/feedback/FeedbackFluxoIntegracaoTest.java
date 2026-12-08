package br.com.psoft.arena.controllers.feedback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import br.com.psoft.arena.models.feedback.FeedbackModel;
import br.com.psoft.arena.models.feedback.PosicaoFeedback;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.feedback.FeedbackRepository;
import br.com.psoft.arena.repositories.notificacao.NotificacaoRepository;
import br.com.psoft.arena.repositories.submissao.HistoricoStatusSubmissaoRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.services.submissao.FilaSubmissao;
import br.com.psoft.arena.support.SuporteIntegracaoArena;

/**
 * Integração da US19 com as US já implementadas, no contexto Spring real e com
 * os componentes de cada US (não apenas mocks):
 *
 * <ul>
 *   <li>US1–US6: cadastro de professor, turma, estudante, problema, estratégia e atividade;</li>
 *   <li>US5: associação do estudante à turma;</li>
 *   <li>US8: submissão da solução;</li>
 *   <li>US9/US10: processamento assíncrono pela fila até Concluída ou Falha
 *       (avaliação simulada pelo {@code AvaliadorControlavel} do projeto);</li>
 *   <li>US11: consulta do resultado da avaliação;</li>
 *   <li>US12: reprocessamento de submissão em falha;</li>
 *   <li>US13: nova versão da submissão;</li>
 *   <li>US14: consulta das submissões da atividade pelo professor;</li>
 *   <li>US19: envio e consulta de feedback.</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(SuporteIntegracaoArena.class)
@TestPropertySource(properties = SuporteIntegracaoArena.CHAVE_MESTRA_PROPRIEDADE)
@DisplayName("US19 - integração com as US existentes")
class FeedbackFluxoIntegracaoTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SuporteIntegracaoArena suporte;

    @Autowired
    private FeedbackRepository feedbackRepository;

    @Autowired
    private AvaliacaoRepository avaliacaoRepository;

    @Autowired
    private NotificacaoRepository notificacaoRepository;

    @Autowired
    private HistoricoStatusSubmissaoRepository historicoRepository;

    @Autowired
    private SubmissaoRepository submissaoRepository;

    @Autowired
    private FilaSubmissao filaSubmissao;

    private SuporteIntegracaoArena.Cenario cenario;

    @BeforeEach
    void setUp() {
        limpar();
        cenario = suporte.criarCenario();
    }

    @AfterEach
    void tearDown() {
        filaSubmissao.liberarDrenagem();
        limpar();
    }

    @Test
    @DisplayName("fluxo ponta a ponta: cadastro (US1-US6) → submissão (US8) → avaliação concluída (US9/US10) → resultado (US11) → feedback (US19)")
    void deveExecutarFluxoPontaAPontaComFeedback() throws Exception {
        // O cenário já cadastrou professor, turma, estudante associado, problema,
        // estratégia e atividade pelos services das US1 a US6.
        Long estudanteId = cenario.carlos();
        Long submissaoId = suporte.submeterConcluida(cenario, estudanteId);

        // US11: resultado disponível com nota.
        mockMvc.perform(get("/submissoes/estudante/{estudanteId}/{submissaoId}/resultado",
                estudanteId, submissaoId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.situacao").value("CONCLUIDA"))
            .andExpect(jsonPath("$.disponivel").value(true))
            .andExpect(jsonPath("$.nota").value(8.5))
            .andExpect(jsonPath("$.justificativa").isNotEmpty())
            .andExpect(jsonPath("$.evidencias").isNotEmpty());

        String resultadoAntesDoFeedback = mockMvc.perform(get(
                "/submissoes/estudante/{estudanteId}/{submissaoId}/resultado", estudanteId, submissaoId))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

        // US19: envio do feedback pelo estudante.
        ResultActions envio = mockMvc.perform(post(
                "/estudantes/{id}/feedbacks/submissoes/{sub}", estudanteId, submissaoId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "DISCORDO", "comentario": "A justificativa ignorou os testes." }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.submissaoId").value(submissaoId))
            .andExpect(jsonPath("$.atividadeId").value(cenario.atividade()))
            .andExpect(jsonPath("$.estudanteMatricula").value("2026001"));

        Long feedbackId = idDoFeedback(envio);

        // US19: consulta como estudante.
        mockMvc.perform(get("/estudantes/{id}/feedbacks", estudanteId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(feedbackId))
            .andExpect(jsonPath("$[0].posicao").value("DISCORDO"));

        // US11 continua retornando exatamente o mesmo resultado depois do feedback.
        assertThat(mockMvc.perform(get("/submissoes/estudante/{estudanteId}/{submissaoId}/resultado",
                estudanteId, submissaoId))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString())
            .isEqualTo(resultadoAntesDoFeedback);

        // US19: consulta como professor responsável pela turma.
        mockMvc.perform(get("/professores/{id}/feedbacks", cenario.professor())
                .param("atividadeId", String.valueOf(cenario.atividade())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(feedbackId))
            .andExpect(jsonPath("$[0].estudanteNome").value("Carlos"))
            .andExpect(jsonPath("$[0].comentario").value("A justificativa ignorou os testes."));
    }

    @Test
    @DisplayName("submissão em Falha não aceita feedback; após reprocessamento (US12) concluído, passa a aceitar")
    void deveLiberarFeedbackAposReprocessamentoBemSucedido() throws Exception {
        Long estudanteId = cenario.carlos();
        Long submissaoId = suporte.submeterComFalhaTransitoria(cenario, estudanteId);

        // US10/US11: resultado indisponível para submissão em falha.
        mockMvc.perform(get("/submissoes/estudante/{estudanteId}/{submissaoId}/resultado",
                estudanteId, submissaoId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.situacao").value("FALHA"))
            .andExpect(jsonPath("$.disponivel").value(false));

        enviarFeedback(estudanteId, submissaoId, "CONCORDO", "Comentário")
            .andExpect(status().isUnprocessableEntity())
            .andExpect(content().string(FeedbackModel.MENSAGEM_AVALIACAO_NAO_CONCLUIDA));

        // US12: reprocessamento pelo professor responsável; a avaliação é refeita
        // sobre o mesmo código e conclui com sucesso.
        suporte.reprocessar(cenario, submissaoId, StatusSubmissao.CONCLUIDA);

        enviarFeedback(estudanteId, submissaoId, "CONCORDO", "Comentário")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.submissaoId").value(submissaoId));
    }

    @Test
    @DisplayName("nova versão (US13): feedback da avaliação anterior fica na avaliação antiga e a nova só aceita feedback após concluir")
    void deveSepararFeedbacksPorVersaoDaSubmissao() throws Exception {
        Long estudanteId = cenario.carlos();

        Long primeiraVersao = suporte.submeterConcluida(cenario, estudanteId);
        Long feedbackDaPrimeira = idDoFeedback(
            enviarFeedback(estudanteId, primeiraVersao, "DISCORDO", "Discordo da nota da v1")
        );
        Long avaliacaoDaPrimeira = avaliacaoRepository.findBySubmissaoId(primeiraVersao)
            .orElseThrow()
            .getId();

        // US8/US13: nova versão da solução.
        Long segundaVersao = suporte.submeterConcluida(cenario, estudanteId);

        assertThat(segundaVersao).isNotEqualTo(primeiraVersao);

        // O feedback continua associado à avaliação da primeira versão.
        mockMvc.perform(get("/estudantes/{id}/feedbacks/submissoes/{sub}", estudanteId, primeiraVersao))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(feedbackDaPrimeira))
            .andExpect(jsonPath("$[0].avaliacaoId").value(avaliacaoDaPrimeira))
            .andExpect(jsonPath("$[0].submissaoId").value(primeiraVersao));

        mockMvc.perform(get("/estudantes/{id}/feedbacks/submissoes/{sub}", estudanteId, segundaVersao))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        // O histórico do estudante mostra os feedbacks das duas versões separadamente.
        mockMvc.perform(get("/estudantes/{id}/feedbacks", estudanteId)
                .param("atividadeId", String.valueOf(cenario.atividade())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].submissaoId").value(primeiraVersao));
    }

    @Test
    @DisplayName("nova versão em falha não aceita feedback até ser concluída")
    void novaVersaoEmFalhaNaoAceitaFeedback() throws Exception {
        Long estudanteId = cenario.carlos();
        suporte.submeterConcluida(cenario, estudanteId);

        Long segundaVersao = suporte.submeterComFalhaTransitoria(cenario, estudanteId);

        enviarFeedback(estudanteId, segundaVersao, "CONCORDO", "Comentário")
            .andExpect(status().isUnprocessableEntity());

        suporte.reprocessar(cenario, segundaVersao, StatusSubmissao.CONCLUIDA);

        enviarFeedback(estudanteId, segundaVersao, "CONCORDO", "Comentário")
            .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("a existência de feedback não altera as respostas da consulta de submissões do professor (US14)")
    void feedbackNaoAlteraConsultasDoProfessor() throws Exception {
        Long estudanteId = cenario.carlos();
        Long submissaoId = suporte.submeterConcluida(cenario, estudanteId);
        String rotaListagem = "/professores/" + cenario.professor() + "/atividades/"
            + cenario.atividade() + "/submissoes";

        String antesDaListagem = mockMvc.perform(get(rotaListagem))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
        String antesDoDetalhe = mockMvc.perform(get(rotaListagem + "/" + submissaoId))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
        String antesDoFiltro = mockMvc.perform(get(rotaListagem).param("status", "CONCLUIDA"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

        enviarFeedback(estudanteId, submissaoId, "DISCORDO", "Discordo")
            .andExpect(status().isCreated());

        assertThat(mockMvc.perform(get(rotaListagem))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString())
            .isEqualTo(antesDaListagem);
        assertThat(mockMvc.perform(get(rotaListagem + "/" + submissaoId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString())
            .isEqualTo(antesDoDetalhe);
        assertThat(mockMvc.perform(get(rotaListagem).param("status", "CONCLUIDA"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString())
            .isEqualTo(antesDoFiltro);

        // O feedback continua disponível para o professor, na consulta da US19.
        mockMvc.perform(get("/professores/{id}/feedbacks", cenario.professor())
                .param("submissaoId", String.valueOf(submissaoId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].posicao").value(PosicaoFeedback.DISCORDO.name()));
    }

    @Test
    @DisplayName("o histórico de feedbacks sobrevive à nova versão e mantém a ordem cronológica")
    void historicoDeFeedbacksPreservadoEntreVersoes() throws Exception {
        Long estudanteId = cenario.carlos();
        Long primeiraVersao = suporte.submeterConcluida(cenario, estudanteId);
        enviarFeedback(estudanteId, primeiraVersao, "DISCORDO", "Primeiro")
            .andExpect(status().isCreated());
        enviarFeedback(estudanteId, primeiraVersao, "CONCORDO", "Segundo")
            .andExpect(status().isCreated());

        Long segundaVersao = suporte.submeterConcluida(cenario, estudanteId);
        enviarFeedback(estudanteId, segundaVersao, "CONCORDO", "Terceiro")
            .andExpect(status().isCreated());

        mockMvc.perform(get("/estudantes/{id}/feedbacks", estudanteId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3))
            .andExpect(jsonPath("$[0].comentario").value("Primeiro"))
            .andExpect(jsonPath("$[0].maisRecente").value(false))
            .andExpect(jsonPath("$[1].comentario").value("Segundo"))
            .andExpect(jsonPath("$[1].maisRecente").value(true))
            .andExpect(jsonPath("$[2].comentario").value("Terceiro"))
            .andExpect(jsonPath("$[2].maisRecente").value(true));
    }

    private ResultActions enviarFeedback(
        Long estudanteId,
        Long submissaoId,
        String posicao,
        String comentario
    ) throws Exception {
        return mockMvc.perform(post("/estudantes/{id}/feedbacks/submissoes/{sub}", estudanteId, submissaoId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                { "posicao": "%s", "comentario": "%s" }
                """.formatted(posicao, comentario)));
    }

    private Long idDoFeedback(ResultActions resultado) throws Exception {
        String location = resultado.andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getHeader("Location");

        return Long.valueOf(location.substring(location.lastIndexOf('/') + 1));
    }

    private void limpar() {
        feedbackRepository.deleteAll();
        notificacaoRepository.deleteAll();
        avaliacaoRepository.deleteAll();
        historicoRepository.deleteAll();
        suporte.limparCadastros();
        submissaoRepository.deleteAll();
    }
}
