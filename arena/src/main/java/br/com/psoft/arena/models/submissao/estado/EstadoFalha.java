package br.com.psoft.arena.models.submissao.estado;

import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;

public class EstadoFalha implements EstadoSubmissao {

    @Override
    public StatusSubmissao getStatus() {
        return StatusSubmissao.FALHA;
    }

    /**
     * Realiza a transição da submissão do estado {@link StatusSubmissao#FALHA} para
     * {@link StatusSubmissao#EM_FILA}, preservando o histórico da submissão.
     *
     * @param submissao submissão em estado de falha que será reenfileirada
     */
    @Override
    public void reprocessar(SubmissaoModel submissao) {
        submissao.transicionarPara(
            StatusSubmissao.EM_FILA,
            "Submissão reprocessada pelo professor e encaminhada novamente para a fila.",
            true
        );
    }
}
