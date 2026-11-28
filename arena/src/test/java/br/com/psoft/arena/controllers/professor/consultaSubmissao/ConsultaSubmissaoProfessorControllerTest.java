package br.com.psoft.arena.controllers.professor.consultaSubmissao;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import br.com.psoft.arena.dtos.avaliacao.ResultadoAvaliacaoResponseDto;
import br.com.psoft.arena.dtos.submissao.HistoricoStatusResponseDto;
import br.com.psoft.arena.dtos.submissao.submissaoProfessor.SubmissaoDetalheProfessorResponseDto;
import br.com.psoft.arena.dtos.submissao.submissaoProfessor.SubmissaoProfessorResponseDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.services.professor.consultaSubmissao.ConsultaSubmissaoProfessorService;

@WebMvcTest(ConsultaSubmissaoProfessorController.class)
class ConsultaSubmissaoProfessorControllerTest {

    private static final String ROTA_LISTAGEM = "/professores/1/atividades/100/submissoes";
    private static final String ROTA_DETALHE = "/professores/1/atividades/100/submissoes/10";
    private static final LocalDateTime DATA_SUBMISSAO = LocalDateTime.of(2026, 11, 28, 14, 20);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ConsultaSubmissaoProfessorService consultaSubmissaoService;

    @Test
    @DisplayName("GET listagem - deve retornar 200 com as submissões da atividade")
    void deveListarSubmissoesDaAtividade() throws Exception {
        List<SubmissaoProfessorResponseDto> submissoes = List.of(
            submissao(10L, StatusSubmissao.CONCLUIDA, new BigDecimal("8.5")),
            submissao(9L, StatusSubmissao.PROCESSANDO, null)
        );

        when(consultaSubmissaoService.listarSubmissoes(1L, 100L, null)).thenReturn(submissoes);

        mockMvc.perform(get(ROTA_LISTAGEM).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].id").value(10))
            .andExpect(jsonPath("$[0].estudanteId").value(1))
            .andExpect(jsonPath("$[0].estudanteNome").value("Carlos"))
            .andExpect(jsonPath("$[0].estudanteMatricula").value("124567855"))
            .andExpect(jsonPath("$[0].atividadeId").value(100))
            .andExpect(jsonPath("$[0].dataHoraSubmissao").value("2026-11-28T14:20:00"))
            .andExpect(jsonPath("$[0].versao").value(2))
            .andExpect(jsonPath("$[0].status").value("CONCLUIDA"))
            .andExpect(jsonPath("$[0].descricaoStatus").value("Concluída"))
            .andExpect(jsonPath("$[0].nota").value(8.5))
            .andExpect(jsonPath("$[1].status").value("PROCESSANDO"))
            .andExpect(jsonPath("$[1].nota").doesNotExist());
    }

    @Test
    @DisplayName("GET listagem?status= - deve repassar o filtro de status ao service")
    void deveFiltrarSubmissoesPorStatus() throws Exception {
        when(consultaSubmissaoService.listarSubmissoes(1L, 100L, StatusSubmissao.CONCLUIDA))
            .thenReturn(List.of(submissao(10L, StatusSubmissao.CONCLUIDA, new BigDecimal("8.5"))));

        mockMvc.perform(get(ROTA_LISTAGEM).param("status", "CONCLUIDA"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].status").value("CONCLUIDA"))
            .andExpect(jsonPath("$[0].nota").value(8.5));
    }

    @Test
    @DisplayName("GET listagem?status=INVALIDO - deve retornar 400")
    void deveRetornar400ParaStatusInvalido() throws Exception {
        mockMvc.perform(get(ROTA_LISTAGEM).param("status", "INVALIDO"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET listagem - deve retornar 403 quando o professor não é responsável pela turma")
    void deveRetornar403ParaProfessorNaoResponsavel() throws Exception {
        when(consultaSubmissaoService.listarSubmissoes(eq(2L), eq(100L), isNull()))
            .thenThrow(new AcessoNegadoException(
                "O professor 2 não é responsável pela turma da atividade 100."
            ));

        mockMvc.perform(get("/professores/2/atividades/100/submissoes"))
            .andExpect(status().isForbidden())
            .andExpect(content().string("O professor 2 não é responsável pela turma da atividade 100."));
    }

    @Test
    @DisplayName("GET listagem - deve retornar 404 quando a atividade não existe")
    void deveRetornar404ParaAtividadeInexistente() throws Exception {
        when(consultaSubmissaoService.listarSubmissoes(eq(1L), eq(999L), any()))
            .thenThrow(new ResourceNotFoundException("Atividade", 999L));

        mockMvc.perform(get("/professores/1/atividades/999/submissoes"))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET listagem - deve retornar 404 quando o professor não existe")
    void deveRetornar404ParaProfessorInexistente() throws Exception {
        when(consultaSubmissaoService.listarSubmissoes(eq(999L), eq(100L), any()))
            .thenThrow(new ResourceNotFoundException("Professor", 999L));

        mockMvc.perform(get("/professores/999/atividades/100/submissoes"))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET detalhe - deve retornar 200 com o detalhe e o resultado da avaliação")
    void deveRetornar200AoDetalharSubmissaoComResultado() throws Exception {
        ResultadoAvaliacaoResponseDto resultado = new ResultadoAvaliacaoResponseDto(
            10L,
            StatusSubmissao.CONCLUIDA,
            true,
            "Resultado da avaliação disponível.",
            DATA_SUBMISSAO.plusMinutes(5),
            new BigDecimal("8.5"),
            "Código coeso",
            "Boa estrutura",
            List.of()
        );

        SubmissaoDetalheProfessorResponseDto detalhe = new SubmissaoDetalheProfessorResponseDto(
            10L,
            1L,
            "Carlos",
            "124567855",
            100L,
            "Refatoração de módulo",
            DATA_SUBMISSAO,
            2,
            StatusSubmissao.CONCLUIDA,
            "Concluída",
            "public class Solucao { ... }",
            List.of(new HistoricoStatusResponseDto(
                1L,
                StatusSubmissao.SUBMETIDA,
                "Submetida",
                DATA_SUBMISSAO,
                "Submissão registrada."
            )),
            resultado
        );

        when(consultaSubmissaoService.detalharSubmissao(1L, 100L, 10L)).thenReturn(detalhe);

        mockMvc.perform(get(ROTA_DETALHE).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(10))
            .andExpect(jsonPath("$.atividadeTitulo").value("Refatoração de módulo"))
            .andExpect(jsonPath("$.codigoFonte").value("public class Solucao { ... }"))
            .andExpect(jsonPath("$.versao").value(2))
            .andExpect(jsonPath("$.status").value("CONCLUIDA"))
            .andExpect(jsonPath("$.historico[0].status").value("SUBMETIDA"))
            .andExpect(jsonPath("$.historico[0].descricaoStatus").value("Submetida"))
            .andExpect(jsonPath("$.resultado.disponivel").value(true))
            .andExpect(jsonPath("$.resultado.nota").value(8.5))
            .andExpect(jsonPath("$.resultado.justificativa").value("Código coeso"))
            .andExpect(jsonPath("$.resultado.evidencias").value("Boa estrutura"))
            .andExpect(jsonPath("$.resultado.situacao").value("CONCLUIDA"));
    }

    @Test
    @DisplayName("GET detalhe - deve omitir o resultado quando a submissão não está concluída")
    void deveOmitirResultadoQuandoNaoDisponivel() throws Exception {
        SubmissaoDetalheProfessorResponseDto detalhe = new SubmissaoDetalheProfessorResponseDto(
            10L,
            1L,
            "Carlos",
            "124567855",
            100L,
            "Refatoração de módulo",
            DATA_SUBMISSAO,
            2,
            StatusSubmissao.PROCESSANDO,
            "Processando",
            "public class Solucao { ... }",
            List.of(),
            null
        );

        when(consultaSubmissaoService.detalharSubmissao(1L, 100L, 10L)).thenReturn(detalhe);

        mockMvc.perform(get(ROTA_DETALHE))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PROCESSANDO"))
            .andExpect(jsonPath("$.resultado").doesNotExist());
    }

    @Test
    @DisplayName("GET detalhe - deve retornar 403 quando o professor não é responsável pela turma")
    void deveRetornar403AoDetalharComProfessorNaoResponsavel() throws Exception {
        when(consultaSubmissaoService.detalharSubmissao(2L, 100L, 10L))
            .thenThrow(new AcessoNegadoException(
                "O professor 2 não é responsável pela turma da atividade 100."
            ));

        mockMvc.perform(get("/professores/2/atividades/100/submissoes/10"))
            .andExpect(status().isForbidden())
            .andExpect(content().string("O professor 2 não é responsável pela turma da atividade 100."));
    }

    @Test
    @DisplayName("GET detalhe - deve retornar 404 quando a submissão pertence a outra atividade")
    void deveRetornar404AoDetalharSubmissaoDeOutraAtividade() throws Exception {
        when(consultaSubmissaoService.detalharSubmissao(1L, 100L, 77L))
            .thenThrow(new ResourceNotFoundException(
                "Submissão não encontrada na atividade 100: 77"
            ));

        mockMvc.perform(get("/professores/1/atividades/100/submissoes/77"))
            .andExpect(status().isNotFound());
    }

    private SubmissaoProfessorResponseDto submissao(
        Long id,
        StatusSubmissao status,
        BigDecimal nota
    ) {
        return new SubmissaoProfessorResponseDto(
            id,
            1L,
            "Carlos",
            "124567855",
            100L,
            DATA_SUBMISSAO,
            2,
            status,
            status.getDescricao(),
            nota
        );
    }
}
