package br.com.psoft.arena.repositories.submissao;

import java.util.Collection;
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

    /**
     * Carrega, em uma única consulta, o resumo das submissões de um estudante
     * nas atividades informadas, da maior para a menor versão dentro de cada
     * atividade.
     *
     * <p>Usada pela consulta de desempenho do estudante na turma (US16) para
     * contar as submissões e identificar a última versão sem uma consulta por
     * atividade. A consulta seleciona apenas identificador, atividade, versão e
     * status; o campo {@code codigoFonte} ({@code @Lob}) não é carregado.
     *
     * @param estudanteId  identificador do estudante.
     * @param atividadeIds identificadores das atividades da turma.
     * @return resumo das submissões do estudante nas atividades informadas.
     */
    @Query("""
        select s.id as id, s.atividadeId as atividadeId, s.versao as versao, s.status as status
        from SubmissaoModel s
        where s.estudante.id = :estudanteId
          and s.atividadeId in :atividadeIds
        order by s.atividadeId asc, s.versao desc
        """)
    List<SubmissaoResumoProjection> findByEstudanteIdAndAtividadeIdInOrderByAtividadeIdAscVersaoDesc(
        @Param("estudanteId") Long estudanteId,
        @Param("atividadeIds") Collection<Long> atividadeIds
    );

    /**
     * Carrega, em uma única consulta, o resumo de todas as submissões das
     * atividades informadas, para a exportação de resultados (US20).
     *
     * <p>A ordenação por atividade, estudante e, dentro dele, da maior para a
     * menor versão faz da primeira submissão de cada par estudante/atividade a
     * última versão, e o tamanho do grupo é a quantidade de submissões. O
     * {@code codigoFonte} ({@code @Lob}) não é carregado.
     *
     * @param atividadeIds identificadores das atividades.
     * @return resumo das submissões, ordenado por atividade, estudante e versão decrescente.
     */
    @Query("""
        select s.id as id, s.estudante.id as estudanteId, s.atividadeId as atividadeId,
               s.versao as versao, s.dataHoraSubmissao as dataHoraSubmissao, s.status as status
        from SubmissaoModel s
        where s.atividadeId in :atividadeIds
        order by s.atividadeId asc, s.estudante.id asc, s.versao desc
        """)
    List<SubmissaoExportacaoProjection> findResumosParaExportacao(
        @Param("atividadeIds") Collection<Long> atividadeIds
    );
}