package br.com.psoft.arena.dtos.desempenho;

import java.math.BigDecimal;

public record DesempenhoAtividadeResponseDto(
        Long atividadeId,
        String tituloAtividade,
        int totalEstudantes,
        int estudantesComSubmissao,
        int avaliacoesConcluidas,
        BigDecimal mediaNotas,
        BigDecimal maiorNota,
        BigDecimal menorNota) {
}
