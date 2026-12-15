package br.com.psoft.arena.controllers.feedback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import br.com.psoft.arena.dtos.feedback.FeedbackRequestDto;
import br.com.psoft.arena.dtos.feedback.FeedbackResponseDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.feedback.PosicaoFeedback;
import br.com.psoft.arena.services.feedback.FeedbackService;

@WebMvcTest(FeedbackEstudanteController.class)
@DisplayName("FeedbackEstudanteController (US19)")
class FeedbackEstudanteControllerTest {

    private static final String ROTA_ENVIO = "/estudantes/1/feedbacks/submissoes/10";
    private static final String ROTA_LISTAGEM = "/estudantes/1/feedbacks";
    private static final String ROTA_SUBMISSAO = "/estudantes/1/feedbacks/submissoes/10";
    private static final String ROTA_DETALHE = "/estudantes/1/feedbacks/15";
    private static final LocalDateTime ENVIO = LocalDateTime.of(2026, 12, 7, 10, 30);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FeedbackService feedbackService;

    @Test
    @DisplayName("POST deve retornar 201 com Location, corpo completo e o request validado repassado")
    void deveEnviarFeedback() throws Exception {
        when(feedbackService.enviar(any(), any(), any()))
            .thenReturn(feedback(15L, PosicaoFeedback.DISCORDO, true));

        mockMvc.perform(post(ROTA_ENVIO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "posicao": "DISCORDO",
                        "comentario": "A nota ignorou os testes."
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "/estudantes/1/feedbacks/15"))
            .andExpect(jsonPath("$.id").value(15))
            .andExpect(jsonPath("$.avaliacaoId").value(7))
            .andExpect(jsonPath("$.submissaoId").value(10))
            .andExpect(jsonPath("$.atividadeId").value(100))
            .andExpect(jsonPath("$.posicao").value("DISCORDO"))
            .andExpect(jsonPath("$.descricaoPosicao").value("Discordo"))
            .andExpect(jsonPath("$.estudanteId").value(1))
            .andExpect(jsonPath("$.estudanteEmail").doesNotExist())
            .andExpect(jsonPath("$.chaveApi").doesNotExist())
            .andExpect(jsonPath("$.urlApi").doesNotExist())
            .andExpect(jsonPath("$.dataHoraEnvio").exists())
            .andExpect(jsonPath("$.maisRecente").value(true));

        ArgumentCaptor<FeedbackRequestDto> captor = ArgumentCaptor.forClass(FeedbackRequestDto.class);
        verify(feedbackService).enviar(eq(1L), eq(10L), captor.capture());

        assertThat(captor.getValue().getPosicao()).isEqualTo(PosicaoFeedback.DISCORDO);
        assertThat(captor.getValue().getComentario()).isEqualTo("A nota ignorou os testes.");
    }

    @Test
    @DisplayName("POST deve retornar 400 quando a indicação não é informada")
    void deveRetornar400SemPosicao() throws Exception {
        mockMvc.perform(post(ROTA_ENVIO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "comentario": "Sem indicação" }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().string("A indicação de concordância ou discordância é obrigatória."));

        verify(feedbackService, never()).enviar(any(), any(), any());
    }

    @Test
    @DisplayName("POST deve retornar 400 quando a indicação é nula")
    void deveRetornar400ComPosicaoNula() throws Exception {
        mockMvc.perform(post(ROTA_ENVIO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": null, "comentario": "Sem indicação" }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().string("A indicação de concordância ou discordância é obrigatória."));

        verify(feedbackService, never()).enviar(any(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{ }", "{ \"posicao\": null, \"comentario\": null }", "{ \"comentario\": \"  \" }"})
    @DisplayName("POST sem os dois campos obrigatórios retorna 400 com as duas mensagens")
    void deveRetornar400ComAsDuasMensagensQuandoAmbosFaltam(String corpo) throws Exception {
        String resposta = mockMvc.perform(post(ROTA_ENVIO)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo))
            .andExpect(status().isBadRequest())
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8);

        // A ordem das mensagens segue o binding do Bean Validation e não é garantida entre
        // execuções: comparamos o conjunto, não a sequência.
        assertThat(resposta.split("; ")).containsExactlyInAnyOrder(
            "O comentário é obrigatório.",
            "A indicação de concordância ou discordância é obrigatória."
        );

        verify(feedbackService, never()).enviar(any(), any(), any());
    }

    @ParameterizedTest
    // Observação: "1" não entra aqui — ver teste dedicado abaixo, pois o Jackson o converte no ordinal.
    @ValueSource(strings = {"TALVEZ", "concordo", "true", "[]", "{}", "'CONCORDO'"})
    @DisplayName("POST com posição inválida responde 400 e nunca chama o service")
    void deveRetornar400ParaPosicaoInvalida(String posicao) throws Exception {
        mockMvc.perform(post(ROTA_ENVIO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "%s", "comentario": "Comentário" }
                    """.formatted(posicao)))
            // Texto inválido: 400 sem corpo (o handler global não trata HttpMessageNotReadableException).
            .andExpect(status().isBadRequest());

        verify(feedbackService, never()).enviar(any(), any(), any());
    }

    @Test
    @DisplayName("POST com posição numérica em string segue o comportamento padrão do Jackson (sem restrição global)")
    void posicaoNumericaEmStringSegueComportamentoPadraoDoJackson() throws Exception {
        // Sem FAIL_ON_NUMBERS_FOR_ENUMS=true (configuração global removida), o Jackson mantém
        // seu comportamento padrão de desserialização.
        when(feedbackService.enviar(any(), any(), any()))
            .thenReturn(feedback(15L, PosicaoFeedback.DISCORDO, true));

        mockMvc.perform(post(ROTA_ENVIO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "1", "comentario": "Comentário" }
                    """))
            .andExpect(status().isCreated());

        ArgumentCaptor<FeedbackRequestDto> captor = ArgumentCaptor.forClass(FeedbackRequestDto.class);
        verify(feedbackService).enviar(eq(1L), eq(10L), captor.capture());
        assertThat(captor.getValue().getPosicao()).isEqualTo(PosicaoFeedback.DISCORDO);
    }

    @Test
    @DisplayName("POST deve retornar 400 quando o comentário ultrapassa 2000 caracteres")
    void deveRetornar400ParaComentarioLongo() throws Exception {
        mockMvc.perform(post(ROTA_ENVIO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "CONCORDO", "comentario": "%s" }
                    """.formatted("a".repeat(2001))))
            .andExpect(status().isBadRequest())
            .andExpect(content().string("O comentário não pode ter mais de 2000 caracteres."));

        verify(feedbackService, never()).enviar(any(), any(), any());
    }

    @Test
    @DisplayName("POST deve aceitar comentário de exatamente 2000 caracteres")
    void deveAceitarComentarioNoLimite() throws Exception {
        when(feedbackService.enviar(any(), any(), any()))
            .thenReturn(feedback(15L, PosicaoFeedback.CONCORDO, true));

        mockMvc.perform(post(ROTA_ENVIO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "CONCORDO", "comentario": "%s" }
                    """.formatted("a".repeat(2000))))
            .andExpect(status().isCreated());

        ArgumentCaptor<FeedbackRequestDto> captor = ArgumentCaptor.forClass(FeedbackRequestDto.class);
        verify(feedbackService).enviar(eq(1L), eq(10L), captor.capture());
        assertThat(captor.getValue().getComentario()).hasSize(2000);
    }

    @Test
    @DisplayName("POST deve retornar 400 quando o corpo está ausente")
    void deveRetornar400SemCorpo() throws Exception {
        mockMvc.perform(post(ROTA_ENVIO).contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isBadRequest());

        verify(feedbackService, never()).enviar(any(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{ \"posicao\": \"CONCORDO\"", "{\"posicao\": CONCORDO}", "isto não é json"})
    @DisplayName("POST deve retornar 400 quando o JSON está malformado")
    void deveRetornar400ParaJsonMalformado(String corpo) throws Exception {
        mockMvc.perform(post(ROTA_ENVIO)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo))
            .andExpect(status().isBadRequest());

        verify(feedbackService, never()).enviar(any(), any(), any());
    }

    @Test
    @DisplayName("POST deve retornar 415 quando o corpo não é enviado como JSON")
    void deveRetornar415ParaContentTypeErrado() throws Exception {
        mockMvc.perform(post(ROTA_ENVIO)
                .contentType(MediaType.TEXT_PLAIN)
                .content("{\"posicao\": \"CONCORDO\"}"))
            .andExpect(status().isUnsupportedMediaType());

        verify(feedbackService, never()).enviar(any(), any(), any());
    }

    @Test
    @DisplayName("POST deve retornar 422 quando a avaliação não está concluída")
    void deveRetornar422ParaAvaliacaoNaoConcluida() throws Exception {
        when(feedbackService.enviar(eq(1L), eq(10L), any()))
            .thenThrow(new BusinessRuleException(
                "O feedback só pode ser enviado após a conclusão da avaliação da submissão."
            ));

        mockMvc.perform(post(ROTA_ENVIO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "CONCORDO", "comentario": "Comentário" }
                    """))
            .andExpect(status().isUnprocessableEntity())
            .andExpect(content().string(
                "O feedback só pode ser enviado após a conclusão da avaliação da submissão."
            ));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    @DisplayName("POST deve retornar 400 quando o comentário é vazio ou só com espaços")
    void deveRetornar400ParaComentarioVazio(String comentario) throws Exception {
        mockMvc.perform(post(ROTA_ENVIO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "CONCORDO", "comentario": "%s" }
                    """.formatted(comentario)))
            .andExpect(status().isBadRequest())
            .andExpect(content().string("O comentário é obrigatório."));

        verify(feedbackService, never()).enviar(any(), any(), any());
    }

    @Test
    @DisplayName("POST deve retornar 400 quando o comentário está ausente")
    void deveRetornar400ParaComentarioAusente() throws Exception {
        mockMvc.perform(post(ROTA_ENVIO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "CONCORDO" }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().string("O comentário é obrigatório."));

        verify(feedbackService, never()).enviar(any(), any(), any());
    }

    @Test
    @DisplayName("POST deve retornar 400 quando o comentário é nulo")
    void deveRetornar400ParaComentarioNulo() throws Exception {
        mockMvc.perform(post(ROTA_ENVIO)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "CONCORDO", "comentario": null }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().string("O comentário é obrigatório."));

        verify(feedbackService, never()).enviar(any(), any(), any());
    }

    @Test
    @DisplayName("POST deve retornar 403 para submissão de outro estudante")
    void deveRetornar403ParaOutroEstudante() throws Exception {
        when(feedbackService.enviar(eq(2L), eq(10L), any()))
            .thenThrow(new AcessoNegadoException("O estudante 2 não é autor da submissão 10."));

        mockMvc.perform(post("/estudantes/2/feedbacks/submissoes/10")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "CONCORDO", "comentario": "Comentário" }
                    """))
            .andExpect(status().isForbidden())
            .andExpect(content().string("O estudante 2 não é autor da submissão 10."));
    }

    @Test
    @DisplayName("POST deve retornar 404 para submissão inexistente")
    void deveRetornar404ParaSubmissaoInexistente() throws Exception {
        when(feedbackService.enviar(eq(1L), eq(999L), any()))
            .thenThrow(new ResourceNotFoundException("Submissão", 999L));

        mockMvc.perform(post("/estudantes/1/feedbacks/submissoes/999")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "CONCORDO", "comentario": "Comentário" }
                    """))
            .andExpect(status().isNotFound())
            .andExpect(content().string("Submissão não encontrado com id 999"));
    }

    @Test
    @DisplayName("GET deve listar os feedbacks do estudante sem filtro")
    void deveListarFeedbacksSemFiltro() throws Exception {
        when(feedbackService.consultarDoEstudante(1L, null, null))
            .thenReturn(List.of());

        mockMvc.perform(get(ROTA_LISTAGEM))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        verify(feedbackService).consultarDoEstudante(eq(1L), eq(null), eq(null));
    }

    @Test
    @DisplayName("GET deve listar os feedbacks do estudante repassando os filtros")
    void deveListarFeedbacksDoEstudante() throws Exception {
        when(feedbackService.consultarDoEstudante(1L, 100L, 10L))
            .thenReturn(List.of(
                feedback(1L, PosicaoFeedback.CONCORDO, false),
                feedback(2L, PosicaoFeedback.DISCORDO, true)
            ));

        mockMvc.perform(get(ROTA_LISTAGEM)
                .param("atividadeId", "100")
                .param("submissaoId", "10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].id").value(1))
            .andExpect(jsonPath("$[0].posicao").value("CONCORDO"))
            .andExpect(jsonPath("$[0].maisRecente").value(false))
            .andExpect(jsonPath("$[1].id").value(2))
            .andExpect(jsonPath("$[1].posicao").value("DISCORDO"))
            .andExpect(jsonPath("$[1].maisRecente").value(true));

        verify(feedbackService).consultarDoEstudante(1L, 100L, 10L);
    }

    @Test
    @DisplayName("GET por submissão deve retornar o histórico da avaliação")
    void deveListarFeedbacksDaSubmissao() throws Exception {
        when(feedbackService.consultarDoEstudantePorSubmissao(1L, 10L))
            .thenReturn(List.of(feedback(1L, PosicaoFeedback.CONCORDO, true)));

        mockMvc.perform(get(ROTA_SUBMISSAO))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].submissaoId").value(10));

        verify(feedbackService).consultarDoEstudantePorSubmissao(1L, 10L);
    }

    @Test
    @DisplayName("GET por submissão deve retornar 403 com a mensagem quando a submissão é de outro estudante")
    void deveRetornar403AoConsultarSubmissaoAlheia() throws Exception {
        when(feedbackService.consultarDoEstudantePorSubmissao(2L, 10L))
            .thenThrow(new AcessoNegadoException("O estudante 2 não é autor da submissão 10."));

        mockMvc.perform(get("/estudantes/2/feedbacks/submissoes/10"))
            .andExpect(status().isForbidden())
            .andExpect(content().string("O estudante 2 não é autor da submissão 10."));
    }

    @Test
    @DisplayName("GET detalhe deve retornar o feedback do estudante")
    void deveDetalharFeedback() throws Exception {
        when(feedbackService.consultarDoEstudantePorId(1L, 15L))
            .thenReturn(feedback(15L, PosicaoFeedback.CONCORDO, true));

        mockMvc.perform(get(ROTA_DETALHE))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(15))
            .andExpect(jsonPath("$.comentario").value("Comentário sobre a nota."))
            .andExpect(jsonPath("$.maisRecente").value(true));

        verify(feedbackService).consultarDoEstudantePorId(1L, 15L);
    }

    @Test
    @DisplayName("GET detalhe deve retornar 404 com a mensagem quando o feedback é de outro estudante")
    void deveRetornar404AoDetalharFeedbackAlheio() throws Exception {
        when(feedbackService.consultarDoEstudantePorId(1L, 15L))
            .thenThrow(new ResourceNotFoundException("Feedback não encontrado para o estudante 1: 15"));

        mockMvc.perform(get(ROTA_DETALHE))
            .andExpect(status().isNotFound())
            .andExpect(content().string("Feedback não encontrado para o estudante 1: 15"));
    }

    @Test
    @DisplayName("GET deve retornar 404 para estudante inexistente")
    void deveRetornar404ParaEstudanteInexistente() throws Exception {
        when(feedbackService.consultarDoEstudante(999L, null, null))
            .thenThrow(new ResourceNotFoundException("Estudante", 999L));

        mockMvc.perform(get("/estudantes/999/feedbacks"))
            .andExpect(status().isNotFound())
            .andExpect(content().string("Estudante não encontrado com id 999"));
    }

    @ParameterizedTest
    // "  " em URL testa o ID ausente (o Tomcat do Spring Boot 4 rejeitaria o espaço no caminho).
    @ValueSource(strings = {"abc", "1.5", "%20%20"})
    @DisplayName("IDs com formato inválido retornam erro 400 do padrão do projeto")
    void deveRetornar400ParaIdInvalido(String id) throws Exception {
        mockMvc.perform(get("/estudantes/" + id + "/feedbacks"))
            // MethodArgumentTypeMismatchException também não é tratada pelo handler global: 400 sem corpo.
            .andExpect(status().isBadRequest())
            .andExpect(content().string(""));

        verify(feedbackService, never()).consultarDoEstudante(any(), any(), any());
    }

    @Test
    @DisplayName("ID de filtro com formato inválido retorna erro 400 do padrão do projeto")
    void deveRetornar400ParaFiltroInvalido() throws Exception {
        mockMvc.perform(get(ROTA_LISTAGEM).param("submissaoId", "abc"))
            // MethodArgumentTypeMismatchException também não é tratada pelo handler global: 400 sem corpo.
            .andExpect(status().isBadRequest())
            .andExpect(content().string(""));

        verify(feedbackService, never()).consultarDoEstudante(any(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"PUT", "PATCH", "DELETE"})
    @DisplayName("Não existe endpoint de edição ou remoção de feedback: métodos não suportados retornam 405")
    void deveRetornar405ParaMetodosDeEscrita(String metodo) throws Exception {
        var requisicao = switch (metodo) {
            case "PUT" -> put(ROTA_DETALHE).contentType(MediaType.APPLICATION_JSON)
                .content("{\"posicao\": \"CONCORDO\"}");
            case "PATCH" -> patch(ROTA_DETALHE).contentType(MediaType.APPLICATION_JSON)
                .content("{\"posicao\": \"CONCORDO\"}");
            default -> delete(ROTA_DETALHE);
        };

        mockMvc.perform(requisicao)
            .andExpect(status().isMethodNotAllowed());
    }

    private FeedbackResponseDto feedback(Long id, PosicaoFeedback posicao, boolean maisRecente) {
        return new FeedbackResponseDto(
            id,
            7L,
            10L,
            100L,
            1L,
            "Carlos",
            "124567855",
            posicao,
            posicao.getDescricao(),
            "Comentário sobre a nota.",
            ENVIO,
            maisRecente
        );
    }
}
