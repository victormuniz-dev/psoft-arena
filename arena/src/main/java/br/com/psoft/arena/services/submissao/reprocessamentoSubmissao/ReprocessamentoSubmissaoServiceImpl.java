package br.com.psoft.arena.services.submissao.reprocessamentoSubmissao;

import org.springframework.core.task.TaskRejectedException;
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
import br.com.psoft.arena.services.submissao.SubmissaoTransicaoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Implementação do serviço de reprocessamento de submissões falhas (US12).
 * Garante que apenas o professor responsável possa acionar o reprocessamento,
 * preserva a submissão original e reenfileira o processamento assíncrono após o commit.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReprocessamentoSubmissaoServiceImpl implements ReprocessamentoSubmissaoService {

    private static final String MOTIVO_FILA_CHEIA =
        "A fila de processamento de submissões está cheia; "
            + "a submissão não pôde ser encaminhada para avaliação.";

    private final SubmissaoRepository submissaoRepository;
    private final AtividadeRepository atividadeRepository;
    private final FilaSubmissao filaSubmissao;
    private final SubmissaoProcessador submissaoProcessador;
    private final NotificacaoService notificacaoService;
    private final SubmissaoTransicaoService submissaoTransicaoService;

    /**
     * Valida a permissão do professor e o estado atual da submissão, transicionando-a
     * de {@code FALHA} para {@code EM_FILA} e agendando sua nova execução na fila centralizada.
     *
     * <p>A submissão é carregada com lock pessimista de escrita. Repetidas
     * solicitações concorrentes são serializadas: apenas a primeira encontra o
     * estado {@code FALHA}, e as demais recebem uma regra de negócio, sem
     * duplicar histórico, notificações ou processamento.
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
        SubmissaoModel submissao = submissaoRepository
                .findComHistoricoByIdParaAtualizacao(submissaoId)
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

        agendarProcessamentoAposCommit(submissaoAtualizada);

        return submissaoAtualizada;
    }

    /**
     * Agenda a notificação, a inserção da submissão na {@link FilaSubmissao} e o
     * disparo da drenagem assíncrona somente após o commit da transação.
     *
     * @param submissao submissão já transicionada para {@code EM_FILA}
     */
    private void agendarProcessamentoAposCommit(SubmissaoModel submissao) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            executarAgendamento(submissao);
            return;
        }

        filaSubmissao.registrarTentativaDeAgendamento();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    executarAgendamento(submissao);
                } finally {
                    filaSubmissao.registrarAgendamentoConcluido();
                }
            }

            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    filaSubmissao.registrarAgendamentoConcluido();
                }
            }
        });
    }

    /**
     * Persiste a notificação de reprocessamento, enfileira a submissão e inicia
     * a drenagem assíncrona. Se o executor recusar a tarefa, a submissão é
     * removida da fila, a drenagem é liberada e o estado é recuperado como
     * {@code FALHA}, com a respectiva notificação.
     */
    private void executarAgendamento(SubmissaoModel submissao) {
        Long submissaoId = submissao.getId();
        boolean enfileirada = false;
        boolean reservouDrenagem = false;

        try {
            filaSubmissao.enfileirar(submissaoId);
            enfileirada = true;

            reservouDrenagem = filaSubmissao.reservarDrenagem();

            if (reservouDrenagem) {
                submissaoProcessador.processarFila();
            }
        } catch (TaskRejectedException filaCheia) {
            recuperarDaRejeicao(submissaoId, enfileirada, reservouDrenagem, filaCheia);
            return;
        } catch (RuntimeException erroAoAgendar) {
            recuperarDaRejeicao(submissaoId, enfileirada, reservouDrenagem, erroAoAgendar);
            return;
        }

        notificarReprocessamento(submissao);
    }

    private void recuperarDaRejeicao(
        Long submissaoId,
        boolean enfileirada,
        boolean reservouDrenagem,
        RuntimeException erro
    ) {
        if (enfileirada) {
            filaSubmissao.remover(submissaoId);
        }

        if (reservouDrenagem) {
            filaSubmissao.liberarDrenagem();
        }

        log.error(
            "A fila recusou a submissão reprocessada #{}. Ela foi removida da fila "
                + "e será marcada como Falha para permitir nova tentativa.",
            submissaoId,
            erro
        );

        try {
            submissaoTransicaoService.falhar(submissaoId, MOTIVO_FILA_CHEIA);
        } catch (RuntimeException erroAoFalhar) {
            log.error(
                "Não foi possível marcar a submissão reprocessada #{} como Falha "
                    + "após a recusa da fila.",
                submissaoId,
                erroAoFalhar
            );
        }
    }

    private void notificarReprocessamento(SubmissaoModel submissao) {
        try {
            notificacaoService.notificarReprocessamento(submissao);
        } catch (RuntimeException erro) {
            log.error(
                "Não foi possível persistir a notificação de reprocessamento da "
                    + "submissão #{}. A submissão já está na fila e a notificação "
                    + "será reconciliada.",
                submissao.getId(),
                erro
            );
        }
    }
}
