package br.com.psoft.arena.services.submissao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import br.com.psoft.arena.dtos.submissao.HistoricoSubmissaoResponseDto;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.avaliacao.NotaFinal;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.estudante.EstudanteRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;

@ExtendWith(MockitoExtension.class)
class HistoricoSubmissaoServiceTest {

    @Mock SubmissaoRepository submissaoRepository;
    @Mock AtividadeRepository atividadeRepository;
    @Mock AvaliacaoRepository avaliacaoRepository;
    @Mock EstudanteRepository estudanteRepository;
    @InjectMocks HistoricoSubmissaoService service;

    @Test
    void estudanteSemSubmissoesRecebeListaVazia() {
        when(estudanteRepository.existsById(1L)).thenReturn(true);
        when(submissaoRepository
            .findByEstudanteIdOrderByDataHoraSubmissaoDescVersaoDesc(1L))
            .thenReturn(List.of());

        assertTrue(service.listarHistorico(1L).isEmpty());

        verify(atividadeRepository, never()).findAllComTurmaByIdIn(any());
        verify(avaliacaoRepository, never()).findBySubmissaoIdIn(any());
    }

    @Test
    void estudanteInexistenteLancaNotFound() {
        when(estudanteRepository.existsById(999L)).thenReturn(false);

        assertThrows(
            ResourceNotFoundException.class,
            () -> service.listarHistorico(999L)
        );

        verify(submissaoRepository, never())
            .findByEstudanteIdOrderByDataHoraSubmissaoDescVersaoDesc(any());
    }

    @Test
    void submissaoNaoConcluidaTemNotaNula() {
        SubmissaoModel submissao = submissao(10L, 5L, 2, StatusSubmissao.EM_FILA);
        TurmaModel turma = turma(7L, "Turma A");
        AtividadeModel atividade = atividade(5L, "Atividade 1", turma);

        when(estudanteRepository.existsById(1L)).thenReturn(true);
        when(submissaoRepository
            .findByEstudanteIdOrderByDataHoraSubmissaoDescVersaoDesc(1L))
            .thenReturn(List.of(submissao));
        when(atividadeRepository.findAllComTurmaByIdIn(Set.of(5L)))
            .thenReturn(List.of(atividade));

        List<HistoricoSubmissaoResponseDto> resultado = service.listarHistorico(1L);

        assertEquals(1, resultado.size());
        assertEquals("Atividade 1", resultado.get(0).atividadeTitulo());
        assertEquals("Turma A", resultado.get(0).turmaNome());
        assertEquals(2, resultado.get(0).versao());
        assertNull(resultado.get(0).nota());
        verify(avaliacaoRepository, never()).findBySubmissaoIdIn(any());
    }

    @Test
    void notaSoEhExpostaParaSubmissaoConcluida() {
        // Cenário de avaliação persistida seguida de falha na conclusão: a
        // submissão FALHA não pode vazar a nota persistida.
        SubmissaoModel concluida = submissao(10L, 5L, 1, StatusSubmissao.CONCLUIDA);
        SubmissaoModel falha = submissao(11L, 5L, 2, StatusSubmissao.FALHA);
        TurmaModel turma = turma(7L, "Turma A");
        AtividadeModel atividade = atividade(5L, "Atividade 1", turma);
        AvaliacaoModel avaliacao = avaliacao(concluida, new BigDecimal("8.5"));

        when(estudanteRepository.existsById(1L)).thenReturn(true);
        when(submissaoRepository
            .findByEstudanteIdOrderByDataHoraSubmissaoDescVersaoDesc(1L))
            .thenReturn(List.of(falha, concluida));
        when(atividadeRepository.findAllComTurmaByIdIn(Set.of(5L)))
            .thenReturn(List.of(atividade));
        when(avaliacaoRepository.findBySubmissaoIdIn(List.of(10L)))
            .thenReturn(List.of(avaliacao));

        List<HistoricoSubmissaoResponseDto> resultado = service.listarHistorico(1L);

        assertEquals(2, resultado.size());
        assertNull(resultado.get(0).nota());
        assertEquals(StatusSubmissao.FALHA, resultado.get(0).status());
        assertEquals(new BigDecimal("8.5"), resultado.get(1).nota());
        assertEquals(StatusSubmissao.CONCLUIDA, resultado.get(1).status());
    }

    @Test
    void listarHistoricoPreservaOrdemEMultiplasVersoes() {
        SubmissaoModel versao2 = submissao(20L, 5L, 2, StatusSubmissao.CONCLUIDA);
        SubmissaoModel versao1 = submissao(19L, 5L, 1, StatusSubmissao.CONCLUIDA);
        TurmaModel turma = turma(7L, "Turma A");
        AtividadeModel atividade = atividade(5L, "Atividade 1", turma);

        when(estudanteRepository.existsById(1L)).thenReturn(true);
        when(submissaoRepository
            .findByEstudanteIdOrderByDataHoraSubmissaoDescVersaoDesc(1L))
            .thenReturn(List.of(versao2, versao1));
        when(atividadeRepository.findAllComTurmaByIdIn(Set.of(5L)))
            .thenReturn(List.of(atividade));
        when(avaliacaoRepository.findBySubmissaoIdIn(List.of(20L, 19L)))
            .thenReturn(List.of());

        List<HistoricoSubmissaoResponseDto> resultado = service.listarHistorico(1L);

        assertEquals(List.of(20L, 19L),
            resultado.stream().map(HistoricoSubmissaoResponseDto::submissaoId).toList());
        assertEquals(List.of(2, 1),
            resultado.stream().map(HistoricoSubmissaoResponseDto::versao).toList());
    }

    @Test
    void detalheDeSubmissaoConcluidaComAvaliacaoExpoeNota() {
        SubmissaoModel submissao = submissao(10L, 5L, 1, StatusSubmissao.CONCLUIDA);
        TurmaModel turma = turma(7L, "Turma A");
        AtividadeModel atividade = atividade(5L, "Atividade 1", turma);
        AvaliacaoModel avaliacao = avaliacao(submissao, new BigDecimal("9.25"));

        when(estudanteRepository.existsById(1L)).thenReturn(true);
        when(submissaoRepository.findByIdAndEstudanteId(10L, 1L))
            .thenReturn(Optional.of(submissao));
        when(atividadeRepository.findAllComTurmaByIdIn(List.of(5L)))
            .thenReturn(List.of(atividade));
        when(avaliacaoRepository.findBySubmissaoId(10L))
            .thenReturn(Optional.of(avaliacao));

        HistoricoSubmissaoResponseDto resultado = service.buscarDetalhe(1L, 10L);

        assertEquals(new BigDecimal("9.25"), resultado.nota());
        assertEquals(StatusSubmissao.CONCLUIDA, resultado.status());
    }

    @Test
    void detalheDeSubmissaoConcluidaSemAvaliacaoTemNotaNula() {
        SubmissaoModel submissao = submissao(10L, 5L, 1, StatusSubmissao.CONCLUIDA);
        TurmaModel turma = turma(7L, "Turma A");
        AtividadeModel atividade = atividade(5L, "Atividade 1", turma);

        when(estudanteRepository.existsById(1L)).thenReturn(true);
        when(submissaoRepository.findByIdAndEstudanteId(10L, 1L))
            .thenReturn(Optional.of(submissao));
        when(atividadeRepository.findAllComTurmaByIdIn(List.of(5L)))
            .thenReturn(List.of(atividade));
        when(avaliacaoRepository.findBySubmissaoId(10L)).thenReturn(Optional.empty());

        HistoricoSubmissaoResponseDto resultado = service.buscarDetalhe(1L, 10L);

        assertNull(resultado.nota());
        assertEquals(StatusSubmissao.CONCLUIDA, resultado.status());
    }

    @Test
    void detalheDeSubmissaoNaoConcluidaNaoConsultaAvaliacao() {
        SubmissaoModel submissao = submissao(10L, 5L, 1, StatusSubmissao.FALHA);
        TurmaModel turma = turma(7L, "Turma A");
        AtividadeModel atividade = atividade(5L, "Atividade 1", turma);

        when(estudanteRepository.existsById(1L)).thenReturn(true);
        when(submissaoRepository.findByIdAndEstudanteId(10L, 1L))
            .thenReturn(Optional.of(submissao));
        when(atividadeRepository.findAllComTurmaByIdIn(List.of(5L)))
            .thenReturn(List.of(atividade));

        HistoricoSubmissaoResponseDto resultado = service.buscarDetalhe(1L, 10L);

        assertNull(resultado.nota());
        verify(avaliacaoRepository, never()).findBySubmissaoId(any());
    }

    @Test
    void detalheDeSubmissaoDeOutroEstudanteLancaNotFound() {
        when(estudanteRepository.existsById(2L)).thenReturn(true);
        when(submissaoRepository.findByIdAndEstudanteId(10L, 2L))
            .thenReturn(Optional.empty());

        assertThrows(
            ResourceNotFoundException.class,
            () -> service.buscarDetalhe(2L, 10L)
        );

        verify(atividadeRepository, never()).findAllComTurmaByIdIn(any());
    }

    private SubmissaoModel submissao(
        Long id,
        Long atividadeId,
        int versao,
        StatusSubmissao status
    ) {
        SubmissaoModel submissao = mock(SubmissaoModel.class);
        when(submissao.getId()).thenReturn(id);
        when(submissao.getAtividadeId()).thenReturn(atividadeId);
        when(submissao.getVersao()).thenReturn(versao);
        when(submissao.getStatus()).thenReturn(status);
        when(submissao.getDataHoraSubmissao()).thenReturn(LocalDateTime.now());

        return submissao;
    }

    private TurmaModel turma(Long id, String nome) {
        TurmaModel turma = mock(TurmaModel.class);
        when(turma.getId()).thenReturn(id);
        when(turma.getNome()).thenReturn(nome);

        return turma;
    }

    private AtividadeModel atividade(Long id, String titulo, TurmaModel turma) {
        AtividadeModel atividade = mock(AtividadeModel.class);
        when(atividade.getId()).thenReturn(id);
        when(atividade.getTitulo()).thenReturn(titulo);
        when(atividade.getTurma()).thenReturn(turma);

        return atividade;
    }

    private AvaliacaoModel avaliacao(SubmissaoModel submissao, BigDecimal nota) {
        return new AvaliacaoModel(
            submissao,
            new NotaFinal(nota, "Boa estrutura", "Código coeso")
        );
    }
}
