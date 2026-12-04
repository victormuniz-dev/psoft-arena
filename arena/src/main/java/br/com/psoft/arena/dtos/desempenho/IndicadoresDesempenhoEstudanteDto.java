package br.com.psoft.arena.dtos.desempenho;

import java.math.BigDecimal;

/**
 * Indicadores gerais do estudante na turma (US16).
 *
 * <p>Considera uma nota por atividade, correspondente à nota da última
 * submissão concluída e avaliada. Se nenhuma atividade tiver nota disponível,
 * a média, a maior e a menor nota ficam nulas e a contagem é zero.
 *
 * @param mediaNotas          média das notas disponíveis, ou {@code null}.
 * @param maiorNota           maior nota disponível, ou {@code null}.
 * @param menorNota           menor nota disponível, ou {@code null}.
 * @param atividadesAvaliadas quantidade de atividades com nota disponível.
 */
public record IndicadoresDesempenhoEstudanteDto(
        BigDecimal mediaNotas,
        BigDecimal maiorNota,
        BigDecimal menorNota,
        int atividadesAvaliadas) {
}
