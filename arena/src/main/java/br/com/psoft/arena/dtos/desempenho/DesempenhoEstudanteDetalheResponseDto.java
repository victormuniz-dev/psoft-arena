package br.com.psoft.arena.dtos.desempenho;

import br.com.psoft.arena.dtos.avaliacao.AvaliacaoResponseDto;
import br.com.psoft.arena.models.submissao.StatusSubmissao;

public record DesempenhoEstudanteDetalheResponseDto(
        Long estudanteId,
        String nome,
        String matricula,
        Long submissaoId,
        Integer versao,
        StatusSubmissao statusSubmissao,
        AvaliacaoResponseDto avaliacao) {
}
