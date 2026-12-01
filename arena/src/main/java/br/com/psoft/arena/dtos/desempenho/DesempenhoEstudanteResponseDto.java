package br.com.psoft.arena.dtos.desempenho;

import java.math.BigDecimal;

import br.com.psoft.arena.models.submissao.StatusSubmissao;

public record DesempenhoEstudanteResponseDto(
        Long estudanteId,
        String nome,
        String matricula,
        boolean realizouSubmissao,
        Long submissaoId,
        Integer versao,
        StatusSubmissao statusSubmissao,
        BigDecimal nota) {
}
