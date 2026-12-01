package br.com.psoft.arena.services.notificacao;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import br.com.psoft.arena.models.notificacao.NotificacaoModel;
import br.com.psoft.arena.models.submissao.HistoricoStatusSubmissaoModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.notificacao.NotificacaoRepository;
import br.com.psoft.arena.repositories.submissao.HistoricoStatusSubmissaoRepository;
import lombok.RequiredArgsConstructor;

/**
 * Reconcilia notificações a partir dos eventos de transição persistidos.
 *
 * <p>A transição de estado e a notificação são gravadas em transações
 * independentes. Se a gravação da notificação falhar depois do commit da
 * transição (por indisponibilidade momentânea, por exemplo), o evento continua
 * no histórico e esta reconciliação recria a notificação faltante na próxima
 * consulta do estudante.
 */
@Service
@RequiredArgsConstructor
public class NotificacaoReconciliacaoService {

    private final HistoricoStatusSubmissaoRepository historicoRepository;
    private final NotificacaoRepository notificacaoRepository;
    private final AvaliacaoRepository avaliacaoRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int reconciliar(Long estudanteId) {
        List<HistoricoStatusSubmissaoModel> pendentes = historicoRepository
            .findEventosNotificaveisSemNotificacao(estudanteId);

        int criadas = 0;

        for (HistoricoStatusSubmissaoModel evento : pendentes) {
            SubmissaoModel submissao = evento.getSubmissao();

            if (evento.getStatus() == StatusSubmissao.CONCLUIDA
                && !avaliacaoRepository.existsBySubmissaoId(submissao.getId())) {
                // Não anuncia um resultado que não existe. A submissão concluída
                // sem avaliação continua exposta como resultado indisponível.
                continue;
            }

            if (notificacaoRepository.existsByEventoId(evento.getEventoId())) {
                continue;
            }

            NotificacaoModel notificacao = NotificacaoFactory.criar(submissao, evento);
            notificacaoRepository.save(notificacao);
            criadas++;
        }

        return criadas;
    }
}
