package br.com.psoft.arena.services.submissao.reprocessamentoSubmissao;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.services.notificacao.NotificacaoService;
import br.com.psoft.arena.services.submissao.FilaSubmissao;
import br.com.psoft.arena.services.submissao.SubmissaoProcessador;
import lombok.RequiredArgsConstructor;

/**
 * Implementação do serviço de reprocessamento de submissões falhas (US12).
 * Garante que apenas o professor responsável possa acionar o reprocessamento,
 * preserva a submissão original e reenfileira o processamento assíncrono após o commit.
 */
@Service
@RequiredArgsConstructor
public class ReprocessamentoSubmissaoServiceImpl implements ReprocessamentoSubmissaoService {

    private final SubmissaoRepository submissaoRepository;
    private final AtividadeRepository atividadeRepository;
    private final FilaSubmissao filaSubmissao;
    private final SubmissaoProcessador submissaoProcessador;
    private final NotificacaoService notificacaoService;

    /**
     * Valida a permissão do professor e o estado atual da submissão, transicionando-a
     * de {@code FALHA} para {@code EM_FILA} e agendando sua nova execução na fila centralizada.
     *
     * @param professorId identificador do professor responsável pela atividade
     * @param submissaoId identificador da submissão com falha
     * @return instância persistida da {@link SubmissaoModel} após o reenfileiramento
     * @throws ResourceNotFoundException se a submissão ou a atividade não existir
     * @throws AcessoNegadoException se o professor não for o responsável pela turma
     * @throws br.com.psoft.arena.exception.BusinessRuleException se a submissão não estiver em {@code FALHA}
     */
    @Override
    @Transactional
    public SubmissaoModel reprocessar(Long professorId, Long submissaoId) {
        SubmissaoModel submissao = submissaoRepository.findComHistoricoById(submissaoId)
                .orElseThrow(() -> new ResourceNotFoundException("Submissão", submissaoId));

        AtividadeModel atividade = atividadeRepository.findById(submissao.getAtividadeId())
                .orElseThrow(() -> new ResourceNotFoundException("Atividade", submissao.getAtividadeId()));

        Long professorResponsavelId = atividade.getTurma()
                .getProfessorResponsavel()
                .getId();

        if (professorId == null || !professorId.equals(professorResponsavelId)) {
            throw new AcessoNegadoException(
                "Apenas o professor responsável pela turma pode reprocessar submissões."
            );
        }

        submissao.reprocessar();
        SubmissaoModel submissaoAtualizada = submissaoRepository.save(submissao);
        notificacaoService.notificarReprocessamento(submissaoAtualizada);

        agendarProcessamentoAposCommit(submissaoAtualizada.getId());

        return submissaoAtualizada;
    }

    /**
     * Agenda a inserção da submissão na {@link FilaSubmissao} e o disparo da drenagem
     * assíncrona somente após a confirmação (commit) da transação no banco de dados.
     *
     * @param submissaoId identificador da submissão a ser enfileirada
     */
    private void agendarProcessamentoAposCommit(Long submissaoId) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            enfileirarEDrenar(submissaoId);
            
        }else{
            filaSubmissao.registrarTentativaDeAgendamento();
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override 
                public void afterCommit(){
                    try{
                        enfileirarEDrenar(submissaoId);
                    }finally{
                        filaSubmissao.registrarAgendamentoConcluido();
                    }
                }
                @Override 
                public void afterCompletion(int status){
                    if (status != STATUS_COMMITTED) {
                            filaSubmissao.registrarAgendamentoConcluido();
                        
                    }
                }
            });

        }
    }

    /**
     * Insere o identificador da submissão na fila centralizada e inicia a drenagem
     * assíncrona caso nenhuma thread consumidora esteja ativa no momento.
     *
     * @param submissaoId identificador da submissão
     */
    private void enfileirarEDrenar(Long submissaoId) {
        filaSubmissao.enfileirar(submissaoId);
        if (filaSubmissao.reservarDrenagem()) {
            submissaoProcessador.processarFila();
        }
    }
}