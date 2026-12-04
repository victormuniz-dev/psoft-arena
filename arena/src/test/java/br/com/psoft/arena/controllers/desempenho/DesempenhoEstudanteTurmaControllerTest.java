package br.com.psoft.arena.controllers.desempenho;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import br.com.psoft.arena.dtos.desempenho.DesempenhoAtividadeEstudanteDto;
import br.com.psoft.arena.dtos.desempenho.DesempenhoEstudanteTurmaResponseDto;
import br.com.psoft.arena.dtos.desempenho.IndicadoresDesempenhoEstudanteDto;
import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.atividade.StatusAtividade;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.services.desempenho.DesempenhoEstudanteTurmaService;

/**
 * Testes da camada web de {@link DesempenhoEstudanteTurmaController} (US16).
 *
 * <p>O service é mockado; aqui verificamos rota, status HTTP, formato do JSON e
 * a conversão das exceções pelo tratamento global.
 */
@WebMvcTest(DesempenhoEstudanteTurmaController.class)
@DisplayName("DesempenhoEstudanteTurmaController")
class DesempenhoEstudanteTurmaControllerTest {

    private static final String ROTA = "/api/estudante/{estudanteId}/turma/{turmaId}/desempenho";
    private static final Long ESTUDANTE_ID = 5L;
    private static final Long TURMA_ID = 10L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DesempenhoEstudanteTurmaService service;

    @Nested
    @DisplayName("GET /api/estudante/{id}/turma/{turmaId}/desempenho")
    class Consulta {

        @Test
        @DisplayName("retorna 200 com identificação, atividades e indicadores")
        void retornaDesempenhoCompleto() throws Exception {
            DesempenhoEstudanteTurmaResponseDto resposta = new DesempenhoEstudanteTurmaResponseDto(
                    TURMA_ID,
                    "Turma de PSoft",
                    ESTUDANTE_ID,
                    "Ana",
                    List.of(
                            new DesempenhoAtividadeEstudanteDto(
                                    1L, "Atividade 1", StatusAtividade.CONCLUIDA,
                                    2, 12L, 2, StatusSubmissao.CONCLUIDA, new BigDecimal("8.50")),
                            new DesempenhoAtividadeEstudanteDto(
                                    2L, "Atividade 2", StatusAtividade.ABERTA,
                                    0, null, null, null, null)),
                    new IndicadoresDesempenhoEstudanteDto(
                            new BigDecimal("8.50"), new BigDecimal("8.50"),
                            new BigDecimal("8.50"), 1));

            when(service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID)).thenReturn(resposta);

            mockMvc.perform(get(ROTA, ESTUDANTE_ID, TURMA_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.turmaId").value(TURMA_ID))
                    .andExpect(jsonPath("$.nomeTurma").value("Turma de PSoft"))
                    .andExpect(jsonPath("$.estudanteId").value(ESTUDANTE_ID))
                    .andExpect(jsonPath("$.nomeEstudante").value("Ana"))
                    .andExpect(jsonPath("$.atividades.length()").value(2))
                    .andExpect(jsonPath("$.atividades[0].atividadeId").value(1))
                    .andExpect(jsonPath("$.atividades[0].titulo").value("Atividade 1"))
                    .andExpect(jsonPath("$.atividades[0].statusAtividade").value("CONCLUIDA"))
                    .andExpect(jsonPath("$.atividades[0].quantidadeSubmissoes").value(2))
                    .andExpect(jsonPath("$.atividades[0].ultimaSubmissaoId").value(12))
                    .andExpect(jsonPath("$.atividades[0].ultimaSubmissaoVersao").value(2))
                    .andExpect(jsonPath("$.atividades[0].ultimaSubmissaoStatus").value("CONCLUIDA"))
                    .andExpect(jsonPath("$.atividades[0].nota").value(8.5))
                    .andExpect(jsonPath("$.atividades[1].quantidadeSubmissoes").value(0))
                    .andExpect(jsonPath("$.atividades[1].ultimaSubmissaoId").doesNotExist())
                    .andExpect(jsonPath("$.atividades[1].ultimaSubmissaoStatus").doesNotExist())
                    .andExpect(jsonPath("$.atividades[1].nota").doesNotExist())
                    .andExpect(jsonPath("$.indicadores.mediaNotas").value(8.5))
                    .andExpect(jsonPath("$.indicadores.maiorNota").value(8.5))
                    .andExpect(jsonPath("$.indicadores.menorNota").value(8.5))
                    .andExpect(jsonPath("$.indicadores.atividadesAvaliadas").value(1));

            verify(service).consultarDesempenho(ESTUDANTE_ID, TURMA_ID);
        }

        @Test
        @DisplayName("turma sem atividades retorna 200 com lista vazia e indicadores nulos")
        void semAtividades() throws Exception {
            when(service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID)).thenReturn(
                    new DesempenhoEstudanteTurmaResponseDto(
                            TURMA_ID, "Turma de PSoft", ESTUDANTE_ID, "Ana",
                            List.of(), new IndicadoresDesempenhoEstudanteDto(null, null, null, 0)));

            mockMvc.perform(get(ROTA, ESTUDANTE_ID, TURMA_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.atividades.length()").value(0))
                    .andExpect(jsonPath("$.indicadores.mediaNotas").doesNotExist())
                    .andExpect(jsonPath("$.indicadores.maiorNota").doesNotExist())
                    .andExpect(jsonPath("$.indicadores.menorNota").doesNotExist())
                    .andExpect(jsonPath("$.indicadores.atividadesAvaliadas").value(0));
        }

        @Test
        @DisplayName("estudante inexistente retorna 404")
        void estudanteInexistente() throws Exception {
            when(service.consultarDesempenho(99L, TURMA_ID))
                    .thenThrow(new ResourceNotFoundException("Estudante não encontrado com id 99"));

            mockMvc.perform(get(ROTA, 99L, TURMA_ID))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("turma inexistente retorna 404")
        void turmaInexistente() throws Exception {
            when(service.consultarDesempenho(ESTUDANTE_ID, 99L))
                    .thenThrow(new ResourceNotFoundException("Turma não encontrada com id 99"));

            mockMvc.perform(get(ROTA, ESTUDANTE_ID, 99L))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("estudante que não pertence à turma retorna 422")
        void estudanteForaDaTurma() throws Exception {
            when(service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID))
                    .thenThrow(new BusinessRuleException("O estudante não participa desta turma"));

            mockMvc.perform(get(ROTA, ESTUDANTE_ID, TURMA_ID))
                    .andExpect(status().isUnprocessableEntity());
        }

        @Test
        @DisplayName("estudanteId não numérico retorna 400 e não chama o service")
        void estudanteIdInvalido() throws Exception {
            mockMvc.perform(get(ROTA, "abc", TURMA_ID))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(service);
        }

        @Test
        @DisplayName("turmaId não numérico retorna 400 e não chama o service")
        void turmaIdInvalido() throws Exception {
            mockMvc.perform(get(ROTA, ESTUDANTE_ID, "abc"))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(service);
        }
    }
}
