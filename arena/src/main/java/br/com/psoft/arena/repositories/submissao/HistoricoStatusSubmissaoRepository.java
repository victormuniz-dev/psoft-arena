package br.com.psoft.arena.repositories.submissao;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import br.com.psoft.arena.models.submissao.HistoricoStatusSubmissaoModel;

@Repository
public interface HistoricoStatusSubmissaoRepository
    extends JpaRepository<HistoricoStatusSubmissaoModel, Long> {

    List<HistoricoStatusSubmissaoModel> findBySubmissaoIdOrderByDataHoraAscIdAsc(
        Long submissaoId
    );

    /**
     * Retorna os eventos de transição notificáveis de um estudante que ainda
     * não possuem notificação persistida. Usado para reconciliar notificações
     * cuja gravação falhou depois do commit da transição.
     */
    @Query("""
        select h from HistoricoStatusSubmissaoModel h
        join fetch h.submissao s
        join fetch s.estudante e
        where e.id = :estudanteId
          and h.notificavel = true
          and not exists (
              select n from NotificacaoModel n where n.eventoId = h.eventoId
          )
        order by h.dataHora asc, h.id asc
        """)
    List<HistoricoStatusSubmissaoModel> findEventosNotificaveisSemNotificacao(
        @Param("estudanteId") Long estudanteId
    );
}
