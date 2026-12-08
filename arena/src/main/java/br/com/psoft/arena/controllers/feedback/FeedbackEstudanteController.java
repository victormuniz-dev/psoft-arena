package br.com.psoft.arena.controllers.feedback;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.psoft.arena.dtos.feedback.FeedbackRequestDto;
import br.com.psoft.arena.dtos.feedback.FeedbackResponseDto;
import br.com.psoft.arena.services.feedback.FeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Controller REST do feedback do estudante sobre a avaliação (US19).
 *
 * <p>A rota parte do recurso do estudante, como nas demais consultas do projeto
 * ({@code /submissoes/estudante/{estudanteId}/...}): o estudante envia o
 * feedback de uma submissão sua e consulta o histórico de feedbacks enviados.
 */
@Tag(name = "Feedback do Estudante (US19)", description = "Envio e consulta, pelo estudante, do feedback sobre a avaliação de suas submissões.")
@RestController
@RequestMapping("/estudantes/{estudanteId}/feedbacks")
@RequiredArgsConstructor
public class FeedbackEstudanteController {

    private final FeedbackService feedbackService;

    @Operation(
        summary = "Enviar feedback sobre a avaliação",
        description = "Registra um novo feedback do estudante sobre a avaliação concluída de uma de suas submissões. "
            + "Cada envio cria um novo registro; os feedbacks anteriores são preservados no histórico."
    )
    @ApiResponse(responseCode = "201", description = "Feedback registrado.")
    @ApiResponse(responseCode = "400", description = "Indicação de concordância/discordância ou comentário ausente, nulo ou vazio, comentário com mais de 2000 caracteres, ou valor numérico em campo de enum.")
    @ApiResponse(responseCode = "403", description = "A submissão pertence a outro estudante.")
    @ApiResponse(responseCode = "404", description = "Estudante ou submissão não encontrado.")
    @ApiResponse(responseCode = "422", description = "A avaliação ainda não foi concluída ou não existe para a submissão.")
    @PostMapping("/submissoes/{submissaoId}")
    public ResponseEntity<FeedbackResponseDto> enviar(
        @Parameter(description = "Identificador do estudante autor do feedback.") @PathVariable Long estudanteId,
        @Parameter(description = "Identificador da submissão cuja avaliação é comentada.") @PathVariable Long submissaoId,
        @Valid @RequestBody FeedbackRequestDto request
    ) {
        FeedbackResponseDto feedback = feedbackService.enviar(
            estudanteId,
            submissaoId,
            request
        );

        URI location = URI.create(
            "/estudantes/" + estudanteId + "/feedbacks/" + feedback.id()
        );

        return ResponseEntity.created(location).body(feedback);
    }

    @Operation(
        summary = "Consultar feedbacks enviados pelo estudante",
        description = "Retorna os feedbacks enviados pelo estudante em ordem cronológica. "
            + "O feedback mais recente de cada avaliação é indicado por maisRecente=true."
    )
    @ApiResponse(responseCode = "200", description = "Feedbacks do estudante.")
    @ApiResponse(responseCode = "404", description = "Estudante não encontrado.")
    @GetMapping
    public ResponseEntity<List<FeedbackResponseDto>> listar(
        @Parameter(description = "Identificador do estudante.") @PathVariable Long estudanteId,
        @Parameter(description = "Filtro opcional por atividade.") @RequestParam(required = false) Long atividadeId,
        @Parameter(description = "Filtro opcional por submissão.") @RequestParam(required = false) Long submissaoId
    ) {
        return ResponseEntity.ok(
            feedbackService.consultarDoEstudante(estudanteId, atividadeId, submissaoId)
        );
    }

    @Operation(
        summary = "Consultar feedbacks de uma submissão",
        description = "Retorna o histórico de feedbacks do estudante para a avaliação de uma submissão específica, em ordem cronológica."
    )
    @ApiResponse(responseCode = "200", description = "Feedbacks da submissão.")
    @ApiResponse(responseCode = "403", description = "A submissão pertence a outro estudante.")
    @ApiResponse(responseCode = "404", description = "Estudante ou submissão não encontrado.")
    @GetMapping("/submissoes/{submissaoId}")
    public ResponseEntity<List<FeedbackResponseDto>> listarPorSubmissao(
        @Parameter(description = "Identificador do estudante.") @PathVariable Long estudanteId,
        @Parameter(description = "Identificador da submissão.") @PathVariable Long submissaoId
    ) {
        return ResponseEntity.ok(
            feedbackService.consultarDoEstudantePorSubmissao(estudanteId, submissaoId)
        );
    }

    @Operation(
        summary = "Detalhar um feedback do estudante",
        description = "Retorna um feedback enviado pelo estudante. Feedbacks de outros estudantes não são expostos."
    )
    @ApiResponse(responseCode = "200", description = "Feedback do estudante.")
    @ApiResponse(responseCode = "404", description = "Estudante ou feedback não encontrado para o estudante informado.")
    @GetMapping("/{feedbackId}")
    public ResponseEntity<FeedbackResponseDto> detalhar(
        @Parameter(description = "Identificador do estudante.") @PathVariable Long estudanteId,
        @Parameter(description = "Identificador do feedback.") @PathVariable Long feedbackId
    ) {
        return ResponseEntity.ok(feedbackService.consultarDoEstudantePorId(estudanteId, feedbackId));
    }
}
