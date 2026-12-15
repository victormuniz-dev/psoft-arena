package br.com.psoft.arena.dtos.resultado;

import java.math.BigDecimal;

import br.com.psoft.arena.models.resultado_llm.ResultadoLLMModel;

public record ResultadoLLMResponseDto(
        String modelo,
        BigDecimal nota,
        String evidencias,
        String justificativa,
        Long configuracaoId,
        Long modeloCadastroId) {

    public ResultadoLLMResponseDto(String modelo, BigDecimal nota, String evidencias, String justificativa) {
        this(modelo, nota, evidencias, justificativa, null, null);
    }

    public static ResultadoLLMResponseDto de(ResultadoLLMModel resultado) {
        return new ResultadoLLMResponseDto(
                resultado.getNomeModelo(),
                resultado.getNota(),
                resultado.getEvidencias(),
                resultado.getJustificativa(),
                resultado.getLlm().getId(),
                resultado.getLlm().getModeloCadastroId());
    }
}
