package br.com.psoft.arena.repositories.submissao;

import java.time.LocalDateTime;

import br.com.psoft.arena.models.submissao.StatusSubmissao;

/**
 * Resumo de uma submissão para a exportação de resultados (US20).
 *
 * <p>Expõe apenas os campos necessários para contar as submissões de cada
 * estudante, identificar a última versão e montar a linha do CSV. Não expõe
 * {@code codigoFonte}, que é um {@code @Lob} e não deve ser carregado por essa consulta.
 */
public interface SubmissaoExportacaoProjection {

    Long getId();

    Long getEstudanteId();

    Long getAtividadeId();

    Integer getVersao();

    LocalDateTime getDataHoraSubmissao();

    StatusSubmissao getStatus();
}