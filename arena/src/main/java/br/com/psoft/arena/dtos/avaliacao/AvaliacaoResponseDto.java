package br.com.psoft.arena.dtos.avaliacao;

import java.math.BigDecimal;
import java.util.List;

import br.com.psoft.arena.dtos.resultado.ResultadoLLMResponseDto;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;

public record AvaliacaoResponseDto(
        Long id,
        Long submissaoId,
        BigDecimal nota,
        String evidencias,
        String justificativa,
        List<ResultadoLLMResponseDto> resultados) {

    public static AvaliacaoResponseDto de(AvaliacaoModel avaliacao) {
        return new AvaliacaoResponseDto(
                avaliacao.getId(),
                avaliacao.getSubmissao().getId(),
                avaliacao.getNotaFinal() == null ? null : avaliacao.getNotaFinal().getNota(),
                avaliacao.getNotaFinal() == null ? null : avaliacao.getNotaFinal().getEvidencias(),
                avaliacao.getNotaFinal() == null ? null : avaliacao.getNotaFinal().getJustificativa(),
                avaliacao.getResultados().stream()
                        .map(ResultadoLLMResponseDto::de)
                        .toList());
    }
}