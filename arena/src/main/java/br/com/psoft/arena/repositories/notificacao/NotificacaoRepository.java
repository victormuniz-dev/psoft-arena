package br.com.psoft.arena.repositories.notificacao;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import br.com.psoft.arena.models.notificacao.NotificacaoModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;

@Repository
public interface NotificacaoRepository
    extends JpaRepository<NotificacaoModel, Long> {

    boolean existsBySubmissaoId(Long submissaoId);

    List<NotificacaoModel> findBySubmissaoIdOrderByDataHoraAscIdAsc(
        Long submissaoId
    );

    Optional<NotificacaoModel> findBySubmissaoIdAndStatusAndDataHora(
        Long submissaoId,
        StatusSubmissao status,
        LocalDateTime dataHora
    );

    @EntityGraph(attributePaths = "submissao")
    List<NotificacaoModel> findByEstudanteIdOrderByDataHoraDesc(Long estudanteId);
}
