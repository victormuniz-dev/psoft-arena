package br.com.psoft.arena.repositories.submissao;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import jakarta.persistence.LockModeType;

@Repository
public interface SubmissaoRepository extends JpaRepository<SubmissaoModel, Long> {

    @EntityGraph(attributePaths = {"historico", "estudante"})
    @Query("select submissao from SubmissaoModel submissao where submissao.id = :id")
    Optional<SubmissaoModel> findComHistoricoById(@Param("id") Long id);

    /**
     * Carrega a submissão adquirindo um lock de escrita pessimista.
     *
     * <p>O lock é aplicado na própria consulta de carregamento. Não se usa
     * {@code @EntityGraph} aqui porque o Hibernate executaria primeiro uma
     * consulta sem lock e só depois a consulta de bloqueio; nesse intervalo a
     * entidade já estaria no contexto de persistência com o estado antigo, o
     * que permitiria duas transições concorrentes lerem {@code FALHA}. O
     * histórico e o estudante são carregados sob demanda dentro da transação.
     *
     * <p>Serializa transições concorrentes, como o reprocessamento simultâneo
     * de uma submissão em falha (US12).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select submissao from SubmissaoModel submissao where submissao.id = :id")
    Optional<SubmissaoModel> findComHistoricoByIdParaAtualizacao(
        @Param("id") Long id
    );

    @EntityGraph(attributePaths = "estudante")
    List<SubmissaoModel> findByEstudanteIdOrderByDataHoraSubmissaoDescVersaoDesc(
        Long estudanteId
    );

    @EntityGraph(attributePaths = "estudante")
    List<SubmissaoModel> findByEstudanteIdAndAtividadeIdOrderByVersaoDesc(
        Long estudanteId,
        Long atividadeId
    );

    Optional<SubmissaoModel> findTopByEstudanteIdAndAtividadeIdOrderByVersaoDesc(
        Long estudanteId,
        Long atividadeId
    );

    @EntityGraph(attributePaths = {"historico", "estudante"})
    Optional<SubmissaoModel> findByIdAndEstudanteId(Long id, Long estudanteId);

    @EntityGraph(attributePaths = "estudante")
    List<SubmissaoModel> findByAtividadeIdOrderByDataHoraSubmissaoDescVersaoDescIdDesc(
        Long atividadeId
    );

    @EntityGraph(attributePaths = "estudante")
    List<SubmissaoModel> findByAtividadeIdAndStatusOrderByDataHoraSubmissaoDescVersaoDescIdDesc(
        Long atividadeId,
        StatusSubmissao status
    );

    /**
     * Busca a última versão submetida por cada estudante em uma atividade.
     *
     * @param atividadeId identificador da atividade.
     * @return uma submissão por estudante, correspondente à maior versão dele na atividade.
     */
    @EntityGraph(attributePaths = "estudante")
    @Query("""
        select s from SubmissaoModel s
        where s.atividadeId = :atividadeId
          and s.versao = (select max(s2.versao) from SubmissaoModel s2
                          where s2.atividadeId = s.atividadeId
                            and s2.estudante.id = s.estudante.id)
        """)
    List<SubmissaoModel> findUltimasVersoesPorAtividade(@Param("atividadeId") Long atividadeId);
}
