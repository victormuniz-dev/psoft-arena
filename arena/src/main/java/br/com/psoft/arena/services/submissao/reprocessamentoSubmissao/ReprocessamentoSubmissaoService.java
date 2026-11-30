package br.com.psoft.arena.services.submissao.reprocessamentoSubmissao;

import br.com.psoft.arena.models.submissao.SubmissaoModel;

/**
 * Contrato de serviço responsável pelo reprocessamento de submissões
 * que apresentaram falha durante a etapa de avaliação (US12).
 */
public interface ReprocessamentoSubmissaoService {


    /**
     * Reprocessa uma submissão com status {@code FALHA}, retornando-a ao estado
     * {@code EM_FILA} e reenfileirando-a para uma nova tentativa de avaliação
     * sem criar uma nova submissão.
     *
     * @param professorId identificador do professor solicitante
     * @param submissaoId identificador da submissão a ser reprocessada
     * @return a {@link SubmissaoModel} atualizada no estado {@code EM_FILA}
     */
    SubmissaoModel reprocessar(Long professorId, Long  submissaoId); 
    
}
