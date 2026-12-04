package br.com.psoft.arena.repositories.avaliacao;

import java.math.BigDecimal;

/**
 * Projeção enxuta da nota de uma avaliação usada na consulta de desempenho do
 * estudante na turma (US16).
 *
 * <p>Expõe apenas o identificador da submissão e a nota final. Evita carregar a
 * avaliação completa e, principalmente, os resultados de LLM, que não são
 * necessários para o cálculo dos indicadores.
 */
public interface AvaliacaoNotaProjection {

    Long getSubmissaoId();

    BigDecimal getNota();
}
