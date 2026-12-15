package br.com.psoft.arena.repositories.llm;

import java.util.List;
import java.util.Optional;
import br.com.psoft.arena.models.llm.ModeloLlmModel;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;

public interface ModeloLlmRepository extends JpaRepository<ModeloLlmModel, Long> {
    List<ModeloLlmModel> findByProfessorIdOrderById(Long professorId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ModeloLlmModel> findModeloById(Long id);
}
