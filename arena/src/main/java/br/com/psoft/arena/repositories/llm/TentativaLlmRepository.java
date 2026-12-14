package br.com.psoft.arena.repositories.llm;

import java.util.List;
import br.com.psoft.arena.models.llm.TentativaLlmModel;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TentativaLlmRepository extends JpaRepository<TentativaLlmModel, Long> {
    List<TentativaLlmModel> findBySubmissaoIdOrderById(Long submissaoId);
}
