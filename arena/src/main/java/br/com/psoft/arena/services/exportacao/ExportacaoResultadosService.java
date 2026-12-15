package br.com.psoft.arena.services.exportacao;

import br.com.psoft.arena.dtos.exportacao.ArquivoExportacaoDto;

/**
 * Exportação dos resultados dos estudantes em formato CSV (US20).
 *
 * <p>As duas operações devolvem o arquivo pronto para download: nome definido e
 * conteúdo já codificado em bytes (UTF-8, com BOM).
 *
 * <p>Erros lançados por ambas as operações:
 * <ul>
 *   <li>{@code ResourceNotFoundException}: professor, atividade ou turma inexistente (404);</li>
 *   <li>{@code AcessoNegadoException}: professor que não é responsável pela turma (403).</li>
 * </ul>
 */
public interface ExportacaoResultadosService {

    /**
     * Gera o CSV com os resultados dos estudantes de uma atividade.
     *
     * <p>Uma linha por estudante da turma da atividade, ordenada por nome. Estudantes sem
     * submissão aparecem com quantidade 0 e última submissão e nota vazias.
     *
     * @param professorId identificador do professor solicitante
     * @param atividadeId identificador da atividade
     * @return arquivo com nome no formato {@code resultados-atividade-{id}.csv}
     */
    ArquivoExportacaoDto exportarResultadosDaAtividade(Long professorId, Long atividadeId);

    /**
     * Gera o CSV com os resultados dos estudantes em todas as atividades de uma turma.
     *
     * <p>Uma linha por estudante e por atividade, ordenada por atividade e depois por
     * nome do estudante.
     *
     * @param professorId identificador do professor solicitante
     * @param turmaId     identificador da turma
     * @return arquivo com nome no formato {@code resultados-turma-{id}.csv}
     */
    ArquivoExportacaoDto exportarResultadosDaTurma(Long professorId, Long turmaId);
}