package br.com.psoft.arena.dtos.desempenho;

import java.util.List;

/**
 * Resposta da consulta de desempenho de um estudante em uma turma (US16).
 *
 * <p>Reúne a identificação da turma e do estudante, a situação dele em cada
 * atividade da turma e os indicadores gerais calculados apenas sobre as
 * atividades com nota disponível.
 *
 * @param turmaId       identificador da turma.
 * @param nomeTurma     nome da turma.
 * @param estudanteId   identificador do estudante.
 * @param nomeEstudante nome do estudante.
 * @param atividades    atividades da turma, em ordem determinística.
 * @param indicadores   média, maior e menor nota e quantidade de atividades avaliadas.
 */
public record DesempenhoEstudanteTurmaResponseDto(
        Long turmaId,
        String nomeTurma,
        Long estudanteId,
        String nomeEstudante,
        List<DesempenhoAtividadeEstudanteDto> atividades,
        IndicadoresDesempenhoEstudanteDto indicadores) {
}
