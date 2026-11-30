package br.com.psoft.arena.controllers.professor.reprocessamentoSubmissao;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import br.com.psoft.arena.controllers.professor.ReprocessamentoSubmissao.ReprocessamentoSubmissaoController;
import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.services.submissao.reprocessamentoSubmissao.ReprocessamentoSubmissaoService;

@WebMvcTest(ReprocessamentoSubmissaoController.class)
public class ReprocessamentoSubmissaoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReprocessamentoSubmissaoService reprocessamentoService;

    @Test
    @DisplayName("Deve retornar 202 Accepted e o DTO com status EM_FILA ao reprocessar com sucesso")
    void deveRetornar202AoReprocessarComSucesso() throws Exception {
        EstudanteModel estudante = mock(EstudanteModel.class);
        when(estudante.getMatricula()).thenReturn("123456789");

        SubmissaoModel submissao = new SubmissaoModel(estudante, 10L, "print('hello')", 1);
        ReflectionTestUtils.setField(submissao, "id", 50L);
        submissao.encaminharParaFila();

        when(reprocessamentoService.reprocessar(1L, 50L)).thenReturn(submissao);

        mockMvc.perform(post("/api/professor/1/submissoes/50/reprocessar"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.submissaoId").value(50))
                .andExpect(jsonPath("$.atividadeId").value(10))
                .andExpect(jsonPath("$.versao").value(1))
                .andExpect(jsonPath("$.statusAtual").value("EM_FILA"))
                .andExpect(jsonPath("$.mensagem").isNotEmpty());
    }

    @Test
    @DisplayName("Deve retornar erro de negócio quando a submissão não puder ser reprocessada")
    void deveRetornarErroQuandoRegraDeNegocioFalhar() throws Exception {
        when(reprocessamentoService.reprocessar(1L, 50L))
                .thenThrow(new BusinessRuleException("Transição inválida para o estado atual."));
        mockMvc.perform(post("/api/professor/1/submissoes/50/reprocessar"))
        .andExpect(status().isUnprocessableContent());
    }
}