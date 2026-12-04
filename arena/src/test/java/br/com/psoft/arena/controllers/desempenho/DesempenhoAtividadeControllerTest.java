package br.com.psoft.arena.controllers.desempenho;

import static org.mockito.ArgumentMatchers.anyLong;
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

import br.com.psoft.arena.dtos.desempenho.DesempenhoAtividadeResponseDto;
import br.com.psoft.arena.dtos.desempenho.DesempenhoEstudanteDetalheResponseDto;
import br.com.psoft.arena.dtos.desempenho.DesempenhoEstudanteResponseDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.services.desempenho.DesempenhoAtividadeService;

/**
 * Testes da camada web do {@link DesempenhoAtividadeController} (US15).
 *
 * <p>Sobe apenas o controller (e o tratamento global de exceções) com o
 * {@link DesempenhoAtividadeService} mockado. As regras de negócio são testadas
 * no teste do service; aqui verificamos rotas, status HTTP, formato do JSON e a
 * conversão das exceções.
 */
@WebMvcTest(DesempenhoAtividadeController.class)
@DisplayName("DesempenhoAtividadeController")
class DesempenhoAtividadeControllerTest {

    private static final String BASE = "/atividades/{atividadeId}/desempenho";
    private static final Long PROFESSOR_ID = 100L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DesempenhoAtividadeService desempenhoAtividadeService;

    @Nested
    @DisplayName("GET /atividades/{id}/desempenho")
    class Resumo {

        @Test
        @DisplayName("retorna 200 com o resumo da turma")
        void retornaResumo() throws Exception {
            when(desempenhoAtividadeService.consultarDesempenho(PROFESSOR_ID, 1L)).thenReturn(
                    new DesempenhoAtividadeResponseDto(1L, "Atividade 1", 30, 25, 20,
                            new BigDecimal("7.50"), new BigDecimal("10.00"), new BigDecimal("3.00")));

            mockMvc.perform(get(BASE, 1L).param("professorId", PROFESSOR_ID.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.atividadeId").value(1))
                    .andExpect(jsonPath("$.tituloAtividade").value("Atividade 1"))
                    .andExpect(jsonPath("$.totalEstudantes").value(30))
                    .andExpect(jsonPath("$.estudantesComSubmissao").value(25))
                    .andExpect(jsonPath("$.avaliacoesConcluidas").value(20))
                    .andExpect(jsonPath("$.mediaNotas").value(7.5))
                    .andExpect(jsonPath("$.maiorNota").value(10.0))
                    .andExpect(jsonPath("$.menorNota").value(3.0));

            verify(desempenhoAtividadeService).consultarDesempenho(PROFESSOR_ID, 1L);
        }

        @Test
        @DisplayName("sem avaliações, média, maior e menor nota saem como null no JSON")
        void semAvaliacoes() throws Exception {
            when(desempenhoAtividadeService.consultarDesempenho(PROFESSOR_ID, 1L)).thenReturn(
                    new DesempenhoAtividadeResponseDto(1L, "Atividade 1", 30, 0, 0, null, null, null));

            mockMvc.perform(get(BASE, 1L).param("professorId", PROFESSOR_ID.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.mediaNotas").doesNotExist())
                    .andExpect(jsonPath("$.maiorNota").doesNotExist())
                    .andExpect(jsonPath("$.menorNota").doesNotExist());
        }

        @Test
        @DisplayName("atividade inexistente retorna 404")
        void atividadeInexistente() throws Exception {
            when(desempenhoAtividadeService.consultarDesempenho(PROFESSOR_ID, 99L))
                    .thenThrow(new ResourceNotFoundException("Atividade não encontrada: 99"));

            mockMvc.perform(get(BASE, 99L).param("professorId", PROFESSOR_ID.toString()))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("atividade ainda aberta retorna 422")
        void atividadeAberta() throws Exception {
            when(desempenhoAtividadeService.consultarDesempenho(PROFESSOR_ID, 2L))
                    .thenThrow(new BusinessRuleException(
                            "O desempenho só pode ser consultado para atividades concluídas."));

            mockMvc.perform(get(BASE, 2L).param("professorId", PROFESSOR_ID.toString()))
                    .andExpect(status().isUnprocessableEntity());
        }

        @Test
        @DisplayName("id não numérico retorna 400 e não chama o service")
        void idInvalido() throws Exception {
            mockMvc.perform(get(BASE, "abc").param("professorId", PROFESSOR_ID.toString()))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(desempenhoAtividadeService);
        }

        @Test
        @DisplayName("professor sem vínculo com a turma retorna 403")
        void professorSemVinculo() throws Exception {
            Long outroProfessor = 200L;
            when(desempenhoAtividadeService.consultarDesempenho(outroProfessor, 1L))
                    .thenThrow(new AcessoNegadoException(
                            "O professor " + outroProfessor + " não é responsável pela turma da atividade 1."));

            mockMvc.perform(get(BASE, 1L).param("professorId", outroProfessor.toString()))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("professorId ausente retorna 400 e não chama o service")
        void professorIdAusente() throws Exception {
            mockMvc.perform(get(BASE, 1L))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(desempenhoAtividadeService);
        }
    }

    @Nested
    @DisplayName("GET /atividades/{id}/desempenho/estudantes")
    class Lista {

        @Test
        @DisplayName("retorna 200 com a lista individual")
        void retornaLista() throws Exception {
            when(desempenhoAtividadeService.listarDesempenhoEstudantes(PROFESSOR_ID, 1L)).thenReturn(List.of(
                    new DesempenhoEstudanteResponseDto(1L, "Ana", "111", true, 11L, 2,
                            StatusSubmissao.CONCLUIDA, new BigDecimal("8.50")),
                    new DesempenhoEstudanteResponseDto(2L, "Bruno", "222", false, null, null, null, null)));

            mockMvc.perform(get(BASE + "/estudantes", 1L).param("professorId", PROFESSOR_ID.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2))
                    .andExpect(jsonPath("$[0].nome").value("Ana"))
                    .andExpect(jsonPath("$[0].realizouSubmissao").value(true))
                    .andExpect(jsonPath("$[0].versao").value(2))
                    .andExpect(jsonPath("$[0].statusSubmissao").value("CONCLUIDA"))
                    .andExpect(jsonPath("$[0].nota").value(8.5))
                    .andExpect(jsonPath("$[1].nome").value("Bruno"))
                    .andExpect(jsonPath("$[1].realizouSubmissao").value(false))
                    .andExpect(jsonPath("$[1].nota").doesNotExist());
        }

        @Test
        @DisplayName("turma sem estudantes retorna 200 com lista vazia")
        void listaVazia() throws Exception {
            when(desempenhoAtividadeService.listarDesempenhoEstudantes(PROFESSOR_ID, 1L)).thenReturn(List.of());

            mockMvc.perform(get(BASE + "/estudantes", 1L).param("professorId", PROFESSOR_ID.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(0));
        }

        @Test
        @DisplayName("atividade inexistente retorna 404")
        void atividadeInexistente() throws Exception {
            when(desempenhoAtividadeService.listarDesempenhoEstudantes(PROFESSOR_ID, 99L))
                    .thenThrow(new ResourceNotFoundException("Atividade não encontrada: 99"));

            mockMvc.perform(get(BASE + "/estudantes", 99L).param("professorId", PROFESSOR_ID.toString()))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("atividade ainda aberta retorna 422")
        void atividadeAberta() throws Exception {
            when(desempenhoAtividadeService.listarDesempenhoEstudantes(PROFESSOR_ID, 2L))
                    .thenThrow(new BusinessRuleException(
                            "O desempenho só pode ser consultado para atividades concluídas."));

            mockMvc.perform(get(BASE + "/estudantes", 2L).param("professorId", PROFESSOR_ID.toString()))
                    .andExpect(status().isUnprocessableEntity());
        }
    }

    @Nested
    @DisplayName("GET /atividades/{id}/desempenho/estudantes/{estudanteId}")
    class Detalhe {

        @Test
        @DisplayName("retorna 200 e repassa os dois ids ao service")
        void retornaDetalhe() throws Exception {
            when(desempenhoAtividadeService.consultarDesempenhoEstudante(PROFESSOR_ID, 1L, 5L)).thenReturn(
                    new DesempenhoEstudanteDetalheResponseDto(5L, "Ana", "111", 11L, 2,
                            StatusSubmissao.CONCLUIDA, null));

            mockMvc.perform(get(BASE + "/estudantes/{estudanteId}", 1L, 5L).param("professorId", PROFESSOR_ID.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.estudanteId").value(5))
                    .andExpect(jsonPath("$.nome").value("Ana"))
                    .andExpect(jsonPath("$.matricula").value("111"))
                    .andExpect(jsonPath("$.submissaoId").value(11))
                    .andExpect(jsonPath("$.versao").value(2))
                    .andExpect(jsonPath("$.statusSubmissao").value("CONCLUIDA"));

            verify(desempenhoAtividadeService).consultarDesempenhoEstudante(PROFESSOR_ID, 1L, 5L);
        }

        @Test
        @DisplayName("estudante sem submissão retorna 200 com os campos da submissão nulos")
        void semSubmissao() throws Exception {
            when(desempenhoAtividadeService.consultarDesempenhoEstudante(PROFESSOR_ID, 1L, 5L)).thenReturn(
                    new DesempenhoEstudanteDetalheResponseDto(5L, "Ana", "111", null, null, null, null));

            mockMvc.perform(get(BASE + "/estudantes/{estudanteId}", 1L, 5L).param("professorId", PROFESSOR_ID.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.nome").value("Ana"))
                    .andExpect(jsonPath("$.submissaoId").doesNotExist())
                    .andExpect(jsonPath("$.avaliacao").doesNotExist());
        }

        @Test
        @DisplayName("estudante fora da turma retorna 404")
        void estudanteForaDaTurma() throws Exception {
            when(desempenhoAtividadeService.consultarDesempenhoEstudante(PROFESSOR_ID, 1L, 99L))
                    .thenThrow(new ResourceNotFoundException(
                            "O estudante 99 não pertence à turma da atividade 1"));

            mockMvc.perform(get(BASE + "/estudantes/{estudanteId}", 1L, 99L).param("professorId", PROFESSOR_ID.toString()))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("atividade ainda aberta retorna 422")
        void atividadeAberta() throws Exception {
            when(desempenhoAtividadeService.consultarDesempenhoEstudante(PROFESSOR_ID, 2L, 5L))
                    .thenThrow(new BusinessRuleException(
                            "O desempenho só pode ser consultado para atividades concluídas."));

            mockMvc.perform(get(BASE + "/estudantes/{estudanteId}", 2L, 5L).param("professorId", PROFESSOR_ID.toString()))
                    .andExpect(status().isUnprocessableEntity());
        }

        @Test
        @DisplayName("estudanteId não numérico retorna 400 e não chama o service")
        void estudanteIdInvalido() throws Exception {
            mockMvc.perform(get(BASE + "/estudantes/{estudanteId}", 1L, "xyz").param("professorId", PROFESSOR_ID.toString()))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(desempenhoAtividadeService);
        }
    }
}
