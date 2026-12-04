package br.com.psoft.arena.repositories.avaliacao;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;

@Repository
public interface AvaliacaoRepository extends JpaRepository<AvaliacaoModel, Long> {

    @EntityGraph(attributePaths = {"resultados", "resultados.llm"})
    Optional<AvaliacaoModel> findBySubmissaoId(Long submissaoId);

    List<AvaliacaoModel> findBySubmissaoIdIn(Collection<Long> submissaoIds);

    /**
     * Carrega em lote apenas o identificador da submissão e a nota final das
     * avaliações informadas.
     *
     * <p>Usada pela consulta de desempenho do estudante na turma (US16). A
     * projeção evita carregar a avaliação completa e os resultados de LLM, que
     * não são necessários para os indicadores. Avaliações sem nota final, ou
     * cuja nota seja nula, retornam {@code nota} nula e são descartadas pelo
     * serviço.
     *
     * @param submissaoIds identificadores das submissões.
     * @return pares submissão/nota das avaliações existentes.
     */
    @Query("""
        select a.submissao.id as submissaoId, a.notaFinal.nota as nota
        from AvaliacaoModel a
        where a.submissao.id in :submissaoIds
        """)
    List<AvaliacaoNotaProjection> findNotasBySubmissaoIdIn(
        @Param("submissaoIds") Collection<Long> submissaoIds
    );

    boolean existsBySubmissaoId(Long submissaoId);
}
