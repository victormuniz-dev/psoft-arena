package br.com.psoft.arena.services.avaliacao;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.com.psoft.arena.repositories.avaliacao.AvaliacaoNotaProjection;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import lombok.RequiredArgsConstructor;

/**
 * Consulta em lote a nota final de submissões já concluídas (US14 e US20).
 *
 * <p>Quem chama é responsável por passar apenas submissões {@code CONCLUIDA}.
 * Submissão sem avaliação, ou com nota nula, não aparece no mapa: o chamador
 * trata a ausência como "nota indisponível", nunca como zero.
 */
@Component
@RequiredArgsConstructor
public class NotasSubmissaoConsulta {

    private final AvaliacaoRepository avaliacaoRepository;

    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> notasDasConcluidas(Collection<Long> submissaoIdsConcluidas) {
        if (submissaoIdsConcluidas.isEmpty()) {
            return Map.of();
        }
        return avaliacaoRepository.findNotasBySubmissaoIdIn(submissaoIdsConcluidas).stream()
                .filter(a -> a.getNota() != null)
                .collect(Collectors.toMap(
                        AvaliacaoNotaProjection::getSubmissaoId,
                        AvaliacaoNotaProjection::getNota,
                        (primeira, ignorada) -> primeira));
    }
}