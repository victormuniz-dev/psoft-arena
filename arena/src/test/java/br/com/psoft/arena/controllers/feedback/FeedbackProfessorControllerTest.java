package br.com.psoft.arena.controllers.feedback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import br.com.psoft.arena.dtos.feedback.FeedbackResponseDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.feedback.PosicaoFeedback;
import br.com.psoft.arena.services.feedback.FeedbackService;

@WebMvcTest(FeedbackProfessorController.class)
@DisplayName("FeedbackProfessorController (US19)")
class FeedbackProfessorControllerTest {

    private static final String ROTA = "/professores/10/feedbacks";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FeedbackService feedbackService;

    @Test
    @DisplayName("GET deve listar os feedbacks das turmas do professor")
    void deveListarFeedbacksDasTurmas() throws Exception {
        when(feedbackService.consultarDoProfessor(10L, null, null))
            .thenReturn(List.of(feedback(1L, "Carlos", PosicaoFeedback.CONCORDO)));

        mockMvc.perform(get(ROTA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].estudanteNome").value("Carlos"))
            .andExpect(jsonPath("$[0].estudanteMatricula").value("124567855"))
            .andExpect(jsonPath("$[0].posicao").value("CONCORDO"))
            .andExpect(jsonPath("$[0].descricaoPosicao").value("Concordo"))
            .andExpect(jsonPath("$[0].maisRecente").value(true))
            .andExpect(jsonPath("$[0].dataHoraEnvio").exists())
            .andExpect(jsonPath("$[0].chaveApi").doesNotExist())
            .andExpect(jsonPath("$[0].urlApi").doesNotExist())
            .andExpect(jsonPath("$[0].nota").doesNotExist());

        verify(feedbackService).consultarDoProfessor(10L, null, null);
    }

    @Test
    @DisplayName("GET de professor sem turmas retorna lista vazia com 200")
    void semTurmasRetornaListaVazia() throws Exception {
        when(feedbackService.consultarDoProfessor(10L, null, null)).thenReturn(List.of());

        mockMvc.perform(get(ROTA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("GET deve repassar os filtros de atividade e submissão")
    void deveRepassarFiltros() throws Exception {
        when(feedbackService.consultarDoProfessor(10L, 100L, 10L))
            .thenReturn(List.of(feedback(2L, "Maria", PosicaoFeedback.DISCORDO)));

        mockMvc.perform(get(ROTA)
                .param("atividadeId", "100")
                .param("submissaoId", "10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].estudanteNome").value("Maria"));

        verify(feedbackService).consultarDoProfessor(10L, 100L, 10L);
    }

    @Test
    @DisplayName("GET deve repassar apenas o filtro de atividade")
    void deveRepassarApenasAtividade() throws Exception {
        when(feedbackService.consultarDoProfessor(10L, 100L, null)).thenReturn(List.of());

        mockMvc.perform(get(ROTA).param("atividadeId", "100"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        verify(feedbackService).consultarDoProfessor(10L, 100L, null);
    }

    @Test
    @DisplayName("GET deve repassar apenas o filtro de submissão")
    void deveRepassarApenasSubmissao() throws Exception {
        when(feedbackService.consultarDoProfessor(10L, null, 10L)).thenReturn(List.of());

        mockMvc.perform(get(ROTA).param("submissaoId", "10"))
            .andExpect(status().isOk());

        verify(feedbackService).consultarDoProfessor(10L, null, 10L);
    }

    @Test
    @DisplayName("GET deve retornar 403 com a mensagem para atividade de turma de outro professor")
    void deveRetornar403() throws Exception {
        when(feedbackService.consultarDoProfessor(20L, 100L, null))
            .thenThrow(new AcessoNegadoException(
                "O professor 20 não é responsável pela turma da atividade 100."
            ));

        mockMvc.perform(get("/professores/20/feedbacks").param("atividadeId", "100"))
            .andExpect(status().isForbidden())
            .andExpect(content().string(
                "O professor 20 não é responsável pela turma da atividade 100."
            ));
    }

    @Test
    @DisplayName("GET deve retornar 403 para submissão de turma de outro professor")
    void deveRetornar403ParaSubmissaoDeOutraTurma() throws Exception {
        when(feedbackService.consultarDoProfessor(20L, null, 500L))
            .thenThrow(new AcessoNegadoException(
                "O professor 20 não é responsável pela turma da atividade 1000."
            ));

        mockMvc.perform(get("/professores/20/feedbacks").param("submissaoId", "500"))
            .andExpect(status().isForbidden())
            .andExpect(content().string(
                "O professor 20 não é responsável pela turma da atividade 1000."
            ));
    }

    @Test
    @DisplayName("GET deve retornar 404 com a mensagem para professor inexistente")
    void deveRetornar404() throws Exception {
        when(feedbackService.consultarDoProfessor(999L, null, null))
            .thenThrow(new ResourceNotFoundException("Professor", 999L));

        mockMvc.perform(get("/professores/999/feedbacks"))
            .andExpect(status().isNotFound())
            .andExpect(content().string("Professor não encontrado com id 999"));
    }

    @Test
    @DisplayName("GET deve retornar 404 para atividade inexistente no filtro")
    void deveRetornar404ParaAtividadeInexistente() throws Exception {
        when(feedbackService.consultarDoProfessor(10L, 999L, null))
            .thenThrow(new ResourceNotFoundException("Atividade", 999L));

        mockMvc.perform(get(ROTA).param("atividadeId", "999"))
            .andExpect(status().isNotFound())
            .andExpect(content().string("Atividade não encontrado com id 999"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "1.5"})
    @DisplayName("IDs com formato inválido retornam erro 400 do padrão do projeto")
    void deveRetornar400ParaIdInvalido(String id) throws Exception {
        mockMvc.perform(get("/professores/" + id + "/feedbacks"))
            .andExpect(status().isBadRequest());

        verify(feedbackService, never()).consultarDoProfessor(any(), any(), any());
    }

    @Test
    @DisplayName("ID de filtro com formato inválido retorna erro 400 do padrão do projeto")
    void deveRetornar400ParaFiltroInvalido() throws Exception {
        mockMvc.perform(get(ROTA).param("atividadeId", "abc"))
            .andExpect(status().isBadRequest());

        verify(feedbackService, never()).consultarDoProfessor(any(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"POST", "PUT", "PATCH", "DELETE"})
    @DisplayName("Não existe endpoint de escrita do professor: métodos não suportados retornam 405")
    void deveRetornar405ParaMetodosDeEscrita(String metodo) throws Exception {
        var requisicao = switch (metodo) {
            case "POST" -> post(ROTA);
            case "PUT" -> put(ROTA);
            case "PATCH" -> patch(ROTA);
            default -> delete(ROTA);
        };

        mockMvc.perform(requisicao)
            .andExpect(status().isMethodNotAllowed());

        verify(feedbackService, never()).consultarDoProfessor(any(), any(), any());
    }

    private FeedbackResponseDto feedback(Long id, String nome, PosicaoFeedback posicao) {
        return new FeedbackResponseDto(
            id,
            7L,
            10L,
            100L,
            1L,
            nome,
            "124567855",
            posicao,
            posicao.getDescricao(),
            "Comentário",
            LocalDateTime.of(2026, 12, 7, 10, 30),
            true
        );
    }
}
