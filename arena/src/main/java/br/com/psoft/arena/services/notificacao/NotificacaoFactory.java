package br.com.psoft.arena.services.notificacao;

import br.com.psoft.arena.models.notificacao.NotificacaoModel;
import br.com.psoft.arena.models.submissao.HistoricoStatusSubmissaoModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;

/**
 * Constrói notificações a partir de eventos de transição de estado.
 *
 * <p>A mensagem e a identidade da notificação derivam exclusivamente do evento
 * persistido no histórico, nunca do estado atual da submissão. Assim, a mesma
 * notificação pode ser recriada de forma idempotente, mesmo que a submissão já
 * tenha avançado para outro estado.
 */
public final class NotificacaoFactory {

    private NotificacaoFactory() {
    }

    public static NotificacaoModel criar(
        SubmissaoModel submissao,
        HistoricoStatusSubmissaoModel evento
    ) {
        if (submissao == null || evento == null) {
            throw new IllegalArgumentException(
                "Submissão e evento de transição são obrigatórios para a notificação."
            );
        }

        return new NotificacaoModel(
            submissao.getEstudante(),
            submissao,
            evento.getStatus(),
            mensagem(submissao, evento),
            evento.getDataHora(),
            evento.getEventoId(),
            submissao.getVersao()
        );
    }

    public static String mensagem(
        SubmissaoModel submissao,
        HistoricoStatusSubmissaoModel evento
    ) {
        Long submissaoId = submissao.getId();
        Integer versao = submissao.getVersao();
        Long atividadeId = submissao.getAtividadeId();
        String identificacao = "A submissão #" + submissaoId
            + " (versão " + versao + ") da atividade #" + atividadeId;

        if (evento.getStatus() == StatusSubmissao.CONCLUIDA) {
            return "A avaliação da submissão #" + submissaoId
                + " (versão " + versao + ") da atividade #" + atividadeId
                + " foi concluída. O resultado está disponível para consulta.";
        }

        if (evento.getStatus() == StatusSubmissao.FALHA) {
            String motivo = evento.getObservacao();
            return "A avaliação da submissão #" + submissaoId
                + " (versão " + versao + ") da atividade #" + atividadeId
                + " apresentou falha."
                + (motivo == null || motivo.isBlank() ? "" : " Motivo: " + motivo)
                + " O professor responsável poderá solicitar o reprocessamento.";
        }

        if (evento.getStatus() == StatusSubmissao.EM_FILA) {
            return identificacao
                + " foi reprocessada pelo professor e encaminhada novamente para avaliação.";
        }

        return identificacao
            + " teve seu estado alterado para " + evento.getStatus().getDescricao() + ".";
    }
}
