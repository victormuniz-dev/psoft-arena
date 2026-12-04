package br.com.psoft.arena.repositories.submissao;

import br.com.psoft.arena.models.submissao.StatusSubmissao;

/**
 * Projeção enxuta de uma submissão usada na consulta de desempenho do
 * estudante na turma (US16).
 *
 * <p>Expõe apenas os campos necessários para contar as submissões, identificar
 * a última versão e o status. Em especial, não expõe {@code codigoFonte}, que é
 * um {@code @Lob} e não deve ser carregado por essa consulta.
 */
public interface SubmissaoResumoProjection {

    Long getId();

    Long getAtividadeId();

    Integer getVersao();

    StatusSubmissao getStatus();
}
