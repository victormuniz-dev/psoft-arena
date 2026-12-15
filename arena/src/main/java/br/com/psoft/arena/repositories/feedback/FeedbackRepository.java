package br.com.psoft.arena.repositories.feedback;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import br.com.psoft.arena.models.feedback.FeedbackModel;

/**
 * Repositório de persistência dos feedbacks sobre avaliações (US19).
 *
 * <p>Não há operações de atualização nem de remoção: os feedbacks são registros
 * imutáveis e o histórico é preservado por construção. As consultas retornam os
 * registros em ordem cronológica (da data e hora de envio e, em caso de empate,
 * do identificador), deixando o mais recente por último.
 */
@Repository
public interface FeedbackRepository extends JpaRepository<FeedbackModel, Long> {

    @EntityGraph(attributePaths = {"estudante", "avaliacao", "avaliacao.submissao"})
    @Query("select f from FeedbackModel f where f.id = :id")
    Optional<FeedbackModel> buscarComDetalhes(@Param("id") Long id);

    /**
     * Retorna o feedback mais recente de uma avaliação.
     *
     * <p>Usado para marcar o indicador {@code maisRecente} na consulta de
     * detalhe sem depender do tamanho da lista carregada.
     */
    Optional<FeedbackModel> findTopByAvaliacaoIdOrderByDataHoraEnvioDescIdDesc(Long avaliacaoId);

    @EntityGraph(attributePaths = {"estudante", "avaliacao", "avaliacao.submissao"})
    @Query("""
        select f from FeedbackModel f
        where f.estudante.id = :estudanteId
          and f.avaliacao.submissao.id = :submissaoId
        order by f.dataHoraEnvio asc, f.id asc
        """)
    List<FeedbackModel> listarDoEstudantePorSubmissao(
        @Param("estudanteId") Long estudanteId,
        @Param("submissaoId") Long submissaoId
    );

    /**
     * Lista todos os feedbacks enviados por um estudante, em ordem cronológica,
     * com filtros opcionais por atividade e por submissão.
     *
     * @param estudanteId identificador do estudante autor.
     * @param atividadeId filtro opcional por atividade.
     * @param submissaoId filtro opcional por submissão.
     * @return feedbacks do estudante em ordem cronológica.
     */
    @EntityGraph(attributePaths = {"estudante", "avaliacao", "avaliacao.submissao"})
    @Query("""
        select f from FeedbackModel f
        where f.estudante.id = :estudanteId
          and (:atividadeId is null or f.avaliacao.submissao.atividadeId = :atividadeId)
          and (:submissaoId is null or f.avaliacao.submissao.id = :submissaoId)
        order by f.dataHoraEnvio asc, f.id asc
        """)
    List<FeedbackModel> listarDoEstudante(
        @Param("estudanteId") Long estudanteId,
        @Param("atividadeId") Long atividadeId,
        @Param("submissaoId") Long submissaoId
    );

    /**
     * Lista os feedbacks enviados pelos estudantes de um conjunto de turmas,
     * em ordem cronológica, com filtros opcionais por atividade e por
     * submissão.
     *
     * <p>A restrição às turmas informadas é aplicada na própria consulta, de
     * modo que o professor não recebe feedbacks de turmas pelas quais não é
     * responsável, mesmo com identificadores de outras turmas na requisição.
     *
     * @param turmaIds identificadores das turmas do professor.
     * @param atividadeId filtro opcional por atividade.
     * @param submissaoId filtro opcional por submissão.
     * @return feedbacks das turmas informadas em ordem cronológica.
     */
    @EntityGraph(attributePaths = {"estudante", "avaliacao", "avaliacao.submissao"})
    @Query("""
        select f from FeedbackModel f
        join AtividadeModel a on a.id = f.avaliacao.submissao.atividadeId
        where a.turma.id in :turmaIds
          and (:atividadeId is null or a.id = :atividadeId)
          and (:submissaoId is null or f.avaliacao.submissao.id = :submissaoId)
        order by f.dataHoraEnvio asc, f.id asc
        """)
    List<FeedbackModel> listarDasTurmas(
        @Param("turmaIds") Collection<Long> turmaIds,
        @Param("atividadeId") Long atividadeId,
        @Param("submissaoId") Long submissaoId
    );
}
