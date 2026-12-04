package br.com.psoft.arena.services.submissao;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.services.notificacao.NotificacaoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubmissaoTransicaoService {

    private final SubmissaoRepository submissaoRepository;
    private final NotificacaoService notificacaoService;

    @Transactional
    public SubmissaoModel encaminharParaFila(Long submissaoId) {
        SubmissaoModel submissao = buscar(submissaoId);
        submissao.encaminharParaFila();

        return submissao;
    }

    @Transactional
    public SubmissaoModel iniciarProcessamento(Long submissaoId) {
        SubmissaoModel submissao = buscar(submissaoId);
        submissao.iniciarProcessamento();

        return submissao;
    }

    @Transactional
    public SubmissaoModel concluir(Long submissaoId) {
        SubmissaoModel submissao = buscar(submissaoId);
        submissao.concluir();
        notificarAposCommit(
            submissao.getId(),
            "resultado disponível",
            () -> notificacaoService.notificarResultadoDisponivel(submissao)
        );

        return submissao;
    }

    @Transactional
    public SubmissaoModel falhar(Long submissaoId, String motivo) {
        SubmissaoModel submissao = buscar(submissaoId);
        submissao.falhar(motivo);
        notificarAposCommit(
            submissao.getId(),
            "falha",
            () -> notificacaoService.notificarFalha(submissao)
        );

        return submissao;
    }

    @Transactional(readOnly = true)
    public SubmissaoModel buscarDoEstudante(Long submissaoId, Long estudanteId) {
        return submissaoRepository.findByIdAndEstudanteId(submissaoId, estudanteId)
            .orElseThrow(() -> new ResourceNotFoundException("Submissão", submissaoId));
    }

    private SubmissaoModel buscar(Long submissaoId) {
        return submissaoRepository.findComHistoricoById(submissaoId)
            .orElseThrow(() -> new ResourceNotFoundException("Submissão", submissaoId));
    }

    /**
     * Executa a persistência da notificação somente depois do commit da
     * transição. A falha da notificação é registrada em log, mas nunca desfaz a
     * mudança de estado já confirmada. O evento correspondente permanece no
     * histórico e pode ser reconciliado posteriormente.
     */
    private void notificarAposCommit(Long submissaoId, String tipo, Runnable notificacao) {
        Runnable tarefa = () -> {
            try {
                notificacao.run();
            } catch (RuntimeException erro) {
                log.error(
                    "Não foi possível persistir a notificação de {} da submissão #{}. "
                        + "A transição já foi confirmada e a notificação será reconciliada.",
                    tipo,
                    submissaoId,
                    erro
                );
            }
        };

        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            tarefa.run();
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(
            new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    tarefa.run();
                }
            }
        );
    }
}
