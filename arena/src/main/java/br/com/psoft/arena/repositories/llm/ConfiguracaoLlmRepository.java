package br.com.psoft.arena.repositories.llm;

import br.com.psoft.arena.models.llm.ConfiguracaoLlmModel;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConfiguracaoLlmRepository extends JpaRepository<ConfiguracaoLlmModel, Long> {
    boolean existsByModeloId(Long modeloId);
}
