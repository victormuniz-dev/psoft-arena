package br.com.psoft.arena.services.avaliacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import br.com.psoft.arena.repositories.avaliacao.AvaliacaoNotaProjection;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;

@ExtendWith(MockitoExtension.class)
class NotasSubmissaoConsultaTest {

    @Mock
    private AvaliacaoRepository avaliacaoRepository;

    @InjectMocks
    private NotasSubmissaoConsulta consulta;

    @Test
    @DisplayName("lista vazia não consulta o banco")
    void listaVaziaNaoConsultaBanco() {
        Map<Long, BigDecimal> notas = consulta.notasDasConcluidas(List.of());

        assertThat(notas).isEmpty();
        verifyNoInteractions(avaliacaoRepository);
    }

    @Test
    @DisplayName("consulta em lote e retorna apenas notas válidas sem converter ausência em zero")
    void consultaEmLoteERetornaNotasValidas() {
        AvaliacaoNotaProjection comNota = mock(AvaliacaoNotaProjection.class);
        when(comNota.getSubmissaoId()).thenReturn(10L);
        when(comNota.getNota()).thenReturn(new BigDecimal("8.50"));

        AvaliacaoNotaProjection notaNula = mock(AvaliacaoNotaProjection.class);
        when(notaNula.getNota()).thenReturn(null);

        // submissão 12 ausente da projeção (sem avaliação) - não deve virar zero
        when(avaliacaoRepository.findNotasBySubmissaoIdIn(List.of(10L, 11L, 12L)))
            .thenReturn(List.of(comNota, notaNula));

        Map<Long, BigDecimal> notas = consulta.notasDasConcluidas(List.of(10L, 11L, 12L));

        assertThat(notas).containsExactlyEntriesOf(Map.of(10L, new BigDecimal("8.50")));
        assertThat(notas).doesNotContainKey(11L);
        assertThat(notas).doesNotContainKey(12L);
        verify(avaliacaoRepository).findNotasBySubmissaoIdIn(List.of(10L, 11L, 12L));
    }
}
