package br.com.psoft.arena.controllers.ranking;
import br.com.psoft.arena.dtos.ranking.ItemRankingDto;
import br.com.psoft.arena.dtos.ranking.RankingResponseDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.services.ranking.RankingService;


import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Testes da camada web para {@link RankingController}.
 */
@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class RankingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RankingService rankingService;

    @Test
    @DisplayName("GET /atividades/{atividadeId}/ranking deve retornar status 200 e o ranking ordenado")
    void deveRetornarRankingAtividadeComSucesso() throws Exception {
        RankingResponseDto response = RankingResponseDto.builder()
                .referenciaId(200L)
                .titulo("Lista 01")
                .tipo("ATIVIDADE")
                .classificacao(List.of(
                        ItemRankingDto.builder()
                                .posicao(1)
                                .estudanteId(10L)
                                .estudanteNome("Ana")
                                .pontuacao(new BigDecimal("9.5"))
                                .build()
                ))
                .build();

        when(rankingService.consultarRankingAtividade(200L, 10L)).thenReturn(response);

        mockMvc.perform(get("/atividades/{atividadeId}/ranking", 200L)
                        .param("usuarioId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.referenciaId").value(200L))
                .andExpect(jsonPath("$.tipo").value("ATIVIDADE"))
                .andExpect(jsonPath("$.classificacao[0].posicao").value(1))
                .andExpect(jsonPath("$.classificacao[0].estudanteNome").value("Ana"))
                .andExpect(jsonPath("$.classificacao[0].pontuacao").value(9.5));
    }

    @Test
    @DisplayName("GET /turmas/{turmaId}/ranking deve retornar status 200 e o ranking da turma")
    void deveRetornarRankingTurmaComSucesso() throws Exception {
        RankingResponseDto response = RankingResponseDto.builder()
                .referenciaId(100L)
                .titulo("Projeto de Software")
                .tipo("TURMA")
                .classificacao(List.of(
                        ItemRankingDto.builder()
                                .posicao(1)
                                .estudanteId(20L)
                                .estudanteNome("Bruno")
                                .pontuacao(new BigDecimal("18.0"))
                                .build()
                ))
                .build();

        when(rankingService.consultarRankingTurma(100L, 1L)).thenReturn(response);

        mockMvc.perform(get("/turmas/{turmaId}/ranking", 100L)
                        .param("usuarioId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.referenciaId").value(100L))
                .andExpect(jsonPath("$.tipo").value("TURMA"))
                .andExpect(jsonPath("$.classificacao[0].estudanteNome").value("Bruno"));
    }

    @Test
    @DisplayName("Deve retornar erro de acesso negado quando usuário não tiver permissão na turma")
    void deveRetornarErroQuandoAcessoNegado() throws Exception {
        when(rankingService.consultarRankingTurma(100L, 999L))
                .thenThrow(new AcessoNegadoException("Usuário não tem permissão."));

        mockMvc.perform(get("/turmas/{turmaId}/ranking", 100L)
                        .param("usuarioId", "999"))
                .andExpect(status().isForbidden());
    }
}