package br.com.psoft.arena.services.llm;

import java.util.List;
import br.com.psoft.arena.models.llm.TentativaLlmModel;
import br.com.psoft.arena.repositories.llm.TentativaLlmRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RegistroTentativaLlmService {
    private final TentativaLlmRepository tentativas;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrar(List<TentativaLlmModel> rodada) {
        tentativas.saveAll(rodada);
    }
}
