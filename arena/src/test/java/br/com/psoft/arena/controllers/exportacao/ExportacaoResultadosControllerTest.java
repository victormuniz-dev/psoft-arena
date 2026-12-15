package br.com.psoft.arena.controllers.exportacao;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import br.com.psoft.arena.dtos.exportacao.ArquivoExportacaoDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.services.exportacao.ExportacaoResultadosService;

@org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest(ExportacaoResultadosController.class)
class ExportacaoResultadosControllerTest {

    private static final byte[] CONTEUDO = "Estudante;Matrícula\r\nJosé;1\r\n".getBytes(StandardCharsets.UTF_8);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ExportacaoResultadosService exportacaoResultadosService;

    @Test
    void exportaAtividadeComCabecalhosDeDownload() throws Exception {
        when(exportacaoResultadosService.exportarResultadosDaAtividade(1L, 12L))
                .thenReturn(new ArquivoExportacaoDto("resultados-atividade-12.csv", CONTEUDO));

        mockMvc.perform(get("/professores/1/atividades/12/resultados/exportacao"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString("resultados-atividade-12.csv")))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(header().longValue("Content-Length", CONTEUDO.length))
                .andExpect(content().bytes(CONTEUDO));
    }

    @Test
    void exportaTurmaComCabecalhosDeDownload() throws Exception {
        when(exportacaoResultadosService.exportarResultadosDaTurma(1L, 5L))
                .thenReturn(new ArquivoExportacaoDto("resultados-turma-5.csv", CONTEUDO));

        mockMvc.perform(get("/professores/1/turmas/5/resultados/exportacao"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString("resultados-turma-5.csv")))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(content().bytes(CONTEUDO));
    }

    @Test
    void atividadeInexistenteResultaEm404() throws Exception {
        when(exportacaoResultadosService.exportarResultadosDaAtividade(1L, 99L))
                .thenThrow(new ResourceNotFoundException("Atividade", 99L));

        mockMvc.perform(get("/professores/1/atividades/99/resultados/exportacao"))
                .andExpect(status().isNotFound());
    }

    @Test
    void turmaInexistenteResultaEm404() throws Exception {
        when(exportacaoResultadosService.exportarResultadosDaTurma(1L, 99L))
                .thenThrow(new ResourceNotFoundException("Turma", 99L));

        mockMvc.perform(get("/professores/1/turmas/99/resultados/exportacao"))
                .andExpect(status().isNotFound());
    }

    @Test
    void professorSemAcessoResultaEm403NaAtividade() throws Exception {
        when(exportacaoResultadosService.exportarResultadosDaAtividade(2L, 12L))
                .thenThrow(new AcessoNegadoException("Sem acesso"));

        mockMvc.perform(get("/professores/2/atividades/12/resultados/exportacao"))
                .andExpect(status().isForbidden());
    }

    @Test
    void professorSemAcessoResultaEm403NaTurma() throws Exception {
        when(exportacaoResultadosService.exportarResultadosDaTurma(2L, 5L))
                .thenThrow(new AcessoNegadoException("Sem acesso"));

        mockMvc.perform(get("/professores/2/turmas/5/resultados/exportacao"))
                .andExpect(status().isForbidden());
    }

    @Test
    void professorInexistenteResultaEm404() throws Exception {
        when(exportacaoResultadosService.exportarResultadosDaTurma(99L, 5L))
                .thenThrow(new ResourceNotFoundException("Professor", 99L));

        mockMvc.perform(get("/professores/99/turmas/5/resultados/exportacao"))
                .andExpect(status().isNotFound());
    }
}