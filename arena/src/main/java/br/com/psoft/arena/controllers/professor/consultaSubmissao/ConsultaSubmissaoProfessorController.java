package br.com.psoft.arena.controllers.professor.consultaSubmissao;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.psoft.arena.dtos.submissao.submissaoProfessor.SubmissaoDetalheProfessorResponseDto;
import br.com.psoft.arena.dtos.submissao.submissaoProfessor.SubmissaoProfessorResponseDto;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.services.professor.consultaSubmissao.ConsultaSubmissaoProfessorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Consulta de Submissões (Professor)", description = "Consulta, pelo professor responsável, das submissões de uma atividade e do resultado da avaliação.")
@RestController
@RequestMapping("/professores/{professorId}/atividades/{atividadeId}/submissoes")
@RequiredArgsConstructor
public class ConsultaSubmissaoProfessorController {

    private final ConsultaSubmissaoProfessorService consultaSubmissaoService;

    @Operation(summary = "Listar submissões de uma atividade", description = "Retorna as submissões dos estudantes da turma associada à atividade, da mais recente para a mais antiga, com filtro opcional por status. A nota é exibida somente quando a submissão está concluída.")
    @ApiResponse(responseCode = "200", description = "Submissões da atividade.")
    @ApiResponse(responseCode = "400", description = "Status informado é inválido.")
    @ApiResponse(responseCode = "403", description = "Professor não é responsável pela turma da atividade.")
    @ApiResponse(responseCode = "404", description = "Professor ou atividade não encontrado.")
    @GetMapping
    public ResponseEntity<List<SubmissaoProfessorResponseDto>> listarSubmissoes(
        @Parameter(description = "Identificador do professor responsável pela turma.") @PathVariable Long professorId,
        @Parameter(description = "Identificador da atividade.") @PathVariable Long atividadeId,
        @Parameter(description = "Filtro opcional por status da submissão: SUBMETIDA, EM_FILA, PROCESSANDO, CONCLUIDA ou FALHA.") @RequestParam(required = false) StatusSubmissao status
    ) {
        return ResponseEntity.ok(
            consultaSubmissaoService.listarSubmissoes(professorId, atividadeId, status)
        );
    }

    @Operation(summary = "Detalhar submissão de uma atividade", description = "Retorna o detalhe da submissão, com código-fonte, versão, estado atual, histórico de mudanças e o resultado da avaliação quando disponível.")
    @ApiResponse(responseCode = "200", description = "Detalhe da submissão.")
    @ApiResponse(responseCode = "403", description = "Professor não é responsável pela turma da atividade.")
    @ApiResponse(responseCode = "404", description = "Professor, atividade ou submissão não encontrado.")
    @GetMapping("/{submissaoId}")
    public ResponseEntity<SubmissaoDetalheProfessorResponseDto> detalharSubmissao(
        @Parameter(description = "Identificador do professor responsável pela turma.") @PathVariable Long professorId,
        @Parameter(description = "Identificador da atividade.") @PathVariable Long atividadeId,
        @Parameter(description = "Identificador da submissão.") @PathVariable Long submissaoId
    ) {
        return ResponseEntity.ok(
            consultaSubmissaoService.detalharSubmissao(professorId, atividadeId, submissaoId)
        );
    }
}
