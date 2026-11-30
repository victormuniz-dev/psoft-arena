package br.com.psoft.arena.services.notificacao;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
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

    @Transactional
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

        String mensagem = "Sua avaliação da submissão #"
            + submissao.getId()
            + " (versão " + submissao.getVersao()
            + ") da atividade #" + submissao.getAtividadeId()
            + " foi concluída. O resultado está disponível para consulta.";

        return notificarTransicao(submissao, StatusSubmissao.CONCLUIDA, mensagem);
    }

    @Transactional
    public NotificacaoModel notificarFalha(SubmissaoModel submissao) {
        if (submissao == null
            || submissao.getStatus() != StatusSubmissao.FALHA) {
            throw new BusinessRuleException(
                "Somente submissões com falha podem gerar notificação de falha."
            );
        }

        String motivo = ultimaObservacao(submissao);
        String mensagem = "A avaliação da submissão #"
            + submissao.getId()
            + " (versão " + submissao.getVersao()
            + ") da atividade #" + submissao.getAtividadeId()
            + " apresentou falha."
            + (motivo == null || motivo.isBlank() ? "" : " Motivo: " + motivo)
            + " O professor responsável poderá solicitar o reprocessamento.";

        return notificarTransicao(submissao, StatusSubmissao.FALHA, mensagem);
    }

    @Transactional
    public NotificacaoModel notificarReprocessamento(SubmissaoModel submissao) {
        if (submissao == null
            || submissao.getStatus() != StatusSubmissao.EM_FILA) {
            throw new BusinessRuleException(
                "Somente submissões reenfileiradas podem gerar notificação de reprocessamento."
            );
        }

        String mensagem = "A submissão #"
            + submissao.getId()
            + " (versão " + submissao.getVersao()
            + ") da atividade #" + submissao.getAtividadeId()
            + " foi reprocessada pelo professor e encaminhada novamente para avaliação.";

        return notificarTransicao(submissao, StatusSubmissao.EM_FILA, mensagem);
    }

    @Transactional(readOnly = true)
    public List<NotificacaoResponseDto> listarPorEstudante(Long estudanteId) {
        if (estudanteId == null
            || !estudanteRepository.existsById(estudanteId)) {
            throw new ResourceNotFoundException("Estudante", estudanteId);
        }

        return notificacaoRepository
            .findByEstudanteIdOrderByDataHoraDesc(estudanteId)
            .stream()
            .map(NotificacaoResponseDto::from)
            .toList();
    }

    private NotificacaoModel notificarTransicao(
        SubmissaoModel submissao,
        StatusSubmissao status,
        String mensagem
    ) {
        LocalDateTime dataHora = dataHoraDaTransicao(submissao);

        return notificacaoRepository
            .findBySubmissaoIdAndStatusAndDataHora(
                submissao.getId(),
                status,
                dataHora
            )
            .orElseGet(() -> notificacaoRepository.save(
                new NotificacaoModel(
                    submissao.getEstudante(),
                    submissao,
                    status,
                    mensagem,
                    dataHora
                )
            ));
    }

    private LocalDateTime dataHoraDaTransicao(SubmissaoModel submissao) {
        List<HistoricoStatusSubmissaoModel> historico = submissao.getHistorico();

        if (!historico.isEmpty()) {
            return historico.get(historico.size() - 1).getDataHora();
        }

        LocalDateTime dataHoraSubmissao = submissao.getDataHoraSubmissao();

        return dataHoraSubmissao == null ? LocalDateTime.now() : dataHoraSubmissao;
    }

    private String ultimaObservacao(SubmissaoModel submissao) {
        List<HistoricoStatusSubmissaoModel> historico = submissao.getHistorico();

        if (historico.isEmpty()) {
            return null;
        }

        return historico.get(historico.size() - 1).getObservacao();
    }
}
