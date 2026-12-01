package br.com.psoft.arena.services.notificacao;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import br.com.psoft.arena.dtos.notificacao.NotificacaoResponseDto;
import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.notificacao.NotificacaoModel;
import br.com.psoft.arena.models.submissao.HistoricoStatusSubmissaoModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.estudante.EstudanteRepository;
import br.com.psoft.arena.repositories.notificacao.NotificacaoRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class NotificacaoService {

    private final NotificacaoRepository notificacaoRepository;
    private final EstudanteRepository estudanteRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final NotificacaoReconciliacaoService reconciliacaoService;

    /**
     * Persiste a notificação de resultado disponível em uma transação própria.
     *
     * <p>A notificação é criada depois do commit da transição de estado e é
     * idempotente pelo identificador do evento do histórico. Uma falha aqui não
     * desfaz a conclusão da submissão; o evento permanece disponível para
     * reconciliação.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public NotificacaoModel notificarResultadoDisponivel(
        SubmissaoModel submissao
    ) {
        if (submissao == null
            || submissao.getStatus() != StatusSubmissao.CONCLUIDA) {
            throw new BusinessRuleException(
                "Somente submissões concluídas podem gerar notificação de resultado."
            );
        }

        if (!avaliacaoRepository.existsBySubmissaoId(submissao.getId())) {
            throw new BusinessRuleException(
                "Não é possível gerar notificação para submissão sem avaliação persistida."
            );
        }

        return criarNotificacao(
            submissao,
            localizarEvento(submissao, StatusSubmissao.CONCLUIDA)
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public NotificacaoModel notificarFalha(SubmissaoModel submissao) {
        if (submissao == null
            || submissao.getStatus() != StatusSubmissao.FALHA) {
            throw new BusinessRuleException(
                "Somente submissões com falha podem gerar notificação de falha."
            );
        }

        return criarNotificacao(
            submissao,
            localizarEvento(submissao, StatusSubmissao.FALHA)
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public NotificacaoModel notificarReprocessamento(SubmissaoModel submissao) {
        if (submissao == null
            || submissao.getStatus() != StatusSubmissao.EM_FILA) {
            throw new BusinessRuleException(
                "Somente submissões reenfileiradas podem gerar notificação de reprocessamento."
            );
        }

        return criarNotificacao(
            submissao,
            localizarEvento(submissao, StatusSubmissao.EM_FILA)
        );
    }

    /**
     * Lista as notificações do estudante. A reconciliação é executada em
     * transação própria e confirmada antes da consulta, garantindo que uma
     * notificação recuperada apareça imediatamente na listagem.
     */
    public List<NotificacaoResponseDto> listarPorEstudante(Long estudanteId) {
        if (estudanteId == null
            || !estudanteRepository.existsById(estudanteId)) {
            throw new ResourceNotFoundException("Estudante", estudanteId);
        }

        // Recupera notificações cujo evento já foi confirmado no histórico,
        // mas cuja gravação falhou depois do commit da transição.
        reconciliacaoService.reconciliar(estudanteId);

        return notificacaoRepository
            .findByEstudanteIdOrderByDataHoraDesc(estudanteId)
            .stream()
            .map(NotificacaoResponseDto::from)
            .toList();
    }

    private NotificacaoModel criarNotificacao(
        SubmissaoModel submissao,
        HistoricoStatusSubmissaoModel evento
    ) {
        Optional<NotificacaoModel> existente = notificacaoRepository
            .findByEventoId(evento.getEventoId());

        if (existente.isPresent()) {
            return existente.get();
        }

        return notificacaoRepository.save(
            NotificacaoFactory.criar(submissao, evento)
        );
    }

    /**
     * Localiza o evento de transição correspondente ao status informado,
     * priorizando eventos marcados como notificáveis. O fallback cobre
     * históricos gravados antes da introdução do identificador de evento.
     */
    private HistoricoStatusSubmissaoModel localizarEvento(
        SubmissaoModel submissao,
        StatusSubmissao status
    ) {
        List<HistoricoStatusSubmissaoModel> historico = submissao.getHistorico();

        for (int indice = historico.size() - 1; indice >= 0; indice--) {
            HistoricoStatusSubmissaoModel evento = historico.get(indice);

            if (evento.getStatus() == status && evento.isNotificavel()) {
                return evento;
            }
        }

        for (int indice = historico.size() - 1; indice >= 0; indice--) {
            HistoricoStatusSubmissaoModel evento = historico.get(indice);

            if (evento.getStatus() == status) {
                return evento;
            }
        }

        throw new BusinessRuleException(
            "Não há evento de transição para o status " + status
                + " na submissão " + submissao.getId() + "."
        );
    }
}
