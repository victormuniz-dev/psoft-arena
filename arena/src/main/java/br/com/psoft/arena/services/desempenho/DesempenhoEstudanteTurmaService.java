package br.com.psoft.arena.services.desempenho;

import br.com.psoft.arena.dtos.desempenho.DesempenhoEstudanteTurmaResponseDto;

/**
 * Contrato de consulta do desempenho de um estudante em uma turma (US16).
 */
public interface DesempenhoEstudanteTurmaService {

    /**
     * Consulta o desempenho do estudante em todas as atividades da turma.
     *
     * @param estudanteId identificador do estudante.
     * @param turmaId     identificador da turma.
     * @return identificação, situação por atividade e indicadores gerais.
     */
    DesempenhoEstudanteTurmaResponseDto consultarDesempenho(Long estudanteId, Long turmaId);
}
