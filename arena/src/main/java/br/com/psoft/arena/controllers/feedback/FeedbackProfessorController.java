package br.com.psoft.arena.controllers.feedback;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.psoft.arena.dtos.feedback.FeedbackResponseDto;
import br.com.psoft.arena.services.feedback.FeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Controller REST da consulta dos feedbacks pelo professor (US19).
 *
 * <p>Segue o padrão da US14: a rota parte do professor e a consulta é restrita
 * às turmas pelas quais ele é responsável.
 */
@Tag(name = "Feedbacks das Turmas (Professor)", description = "Consulta, pelo professor responsável, dos feedbacks enviados pelos estudantes de suas turmas.")
@RestController
@RequestMapping("/professores/{professorId}/feedbacks")
@RequiredArgsConstructor
public class FeedbackProfessorController {

    private final FeedbackService feedbackService;

    @Operation(
        summary = "Consultar feedbacks das turmas do professor",
        description = "Retorna os feedbacks enviados pelos estudantes das turmas pelas quais o professor é responsável, "
            + "em ordem cronológica. Permite filtrar por atividade e por submissão."
    )
    @ApiResponse(responseCode = "200", description = "Feedbacks das turmas do professor.")
    @ApiResponse(responseCode = "403", description = "A atividade ou submissão informada pertence a uma turma de outro professor.")
    @ApiResponse(responseCode = "404", description = "Professor, atividade ou submissão não encontrado.")
    @GetMapping
    public ResponseEntity<List<FeedbackResponseDto>> listar(
        @Parameter(description = "Identificador do professor responsável.") @PathVariable Long professorId,
        @Parameter(description = "Filtro opcional por atividade.") @RequestParam(required = false) Long atividadeId,
        @Parameter(description = "Filtro opcional por submissão.") @RequestParam(required = false) Long submissaoId
    ) {
        return ResponseEntity.ok(
            feedbackService.consultarDoProfessor(professorId, atividadeId, submissaoId)
        );
    }
}
