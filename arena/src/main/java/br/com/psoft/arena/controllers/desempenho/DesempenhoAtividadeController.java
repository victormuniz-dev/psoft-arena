package br.com.psoft.arena.controllers.desempenho;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.psoft.arena.dtos.desempenho.DesempenhoAtividadeResponseDto;
import br.com.psoft.arena.dtos.desempenho.DesempenhoEstudanteDetalheResponseDto;
import br.com.psoft.arena.dtos.desempenho.DesempenhoEstudanteResponseDto;
import br.com.psoft.arena.services.desempenho.DesempenhoAtividadeService;
import lombok.RequiredArgsConstructor;

/**
 * Controlador REST para consulta de desempenho em uma atividade (US15).
 *
 * <p>Todas as rotas ficam sob {@code /atividades/{atividadeId}/desempenho} e são
 * somente leitura. A lógica de cálculo e agregação fica em
 * {@link DesempenhoAtividadeService}; este controlador apenas delega a chamada e
 * devolve o resultado com status {@code 200 OK}.
 */
@RestController
@RequestMapping("/atividades/{atividadeId}/desempenho")
@RequiredArgsConstructor
public class DesempenhoAtividadeController {

    private final DesempenhoAtividadeService desempenhoAtividadeService;

    /**
     * Consulta o resumo agregado de desempenho da atividade.
     *
     * <p>{@code GET /atividades/{atividadeId}/desempenho}
     *
     * @param atividadeId identificador da atividade.
     * @return {@code 200 OK} com o resumo da atividade (totais, média, maior e menor nota).
     */
    @GetMapping
    public ResponseEntity<DesempenhoAtividadeResponseDto> consultarDesempenho(
            @PathVariable Long atividadeId) {
        return ResponseEntity.ok(desempenhoAtividadeService.consultarDesempenho(atividadeId));
    }

    /**
     * Lista o desempenho de cada estudante na atividade.
     *
     * <p>{@code GET /atividades/{atividadeId}/desempenho/estudantes}
     *
     * @param atividadeId identificador da atividade.
     * @return {@code 200 OK} com uma entrada de desempenho por estudante.
     */
    @GetMapping("/estudantes")
    public ResponseEntity<List<DesempenhoEstudanteResponseDto>> listarDesempenhoEstudantes(
            @PathVariable Long atividadeId) {
        return ResponseEntity.ok(desempenhoAtividadeService.listarDesempenhoEstudantes(atividadeId));
    }

    /**
     * Consulta o desempenho detalhado de um estudante específico na atividade.
     *
     * <p>{@code GET /atividades/{atividadeId}/desempenho/estudantes/{estudanteId}}
     *
     * @param atividadeId identificador da atividade.
     * @param estudanteId identificador do estudante.
     * @return {@code 200 OK} com o detalhe do desempenho do estudante.
     */
    @GetMapping("/estudantes/{estudanteId}")
    public ResponseEntity<DesempenhoEstudanteDetalheResponseDto> consultarDesempenhoEstudante(
            @PathVariable Long atividadeId,
            @PathVariable Long estudanteId) {
        return ResponseEntity.ok(
                desempenhoAtividadeService.consultarDesempenhoEstudante(atividadeId, estudanteId));
    }
}