package br.com.psoft.arena.dtos.notificacao;

import java.time.LocalDateTime;

import br.com.psoft.arena.models.notificacao.NotificacaoModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;

public record NotificacaoResponseDto(
    Long id,
    Long submissaoId,
    StatusSubmissao status,
    Integer versao,
    String mensagem,
    LocalDateTime dataHora
) {

    public static NotificacaoResponseDto from(NotificacaoModel notificacao) {
        return new NotificacaoResponseDto(
            notificacao.getId(),
            notificacao.getSubmissao().getId(),
            notificacao.getStatus(),
            notificacao.getVersaoSubmissao(),
            notificacao.getMensagem(),
            notificacao.getDataHora()
        );
    }
}
