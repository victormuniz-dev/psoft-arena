package br.com.psoft.arena.controllers.llm;

import java.util.List;
import br.com.psoft.arena.dtos.llm.*;
import br.com.psoft.arena.services.llm.ModeloLlmService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/professores/{professorId}/modelos-llm")
@RequiredArgsConstructor
@Tag(name = "Catálogo de modelos de LLM")
@ApiResponse(responseCode = "404", description = "Professor ou modelo inexistente")
public class ModeloLlmController {
    private final ModeloLlmService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastrar modelo de LLM do professor")
    @ApiResponse(responseCode = "201", description = "Modelo cadastrado", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Dados obrigatórios inválidos")
    @ApiResponse(responseCode = "422", description = "URL ou chave inválida")
    public ModeloLlmResponseDto criar(@PathVariable Long professorId, @Valid @RequestBody ConfiguracaoLlmRequestDto dados) {
        return service.criar(professorId, dados);
    }

    @GetMapping
    @Operation(summary = "Listar modelos cadastrados pelo professor")
    @ApiResponse(responseCode = "200", description = "Modelos do professor", useReturnTypeSchema = true)
    public List<ModeloLlmResponseDto> listar(@PathVariable Long professorId) {
        return service.listar(professorId);
    }

    @GetMapping("/{modeloId}")
    @Operation(summary = "Consultar modelo sem apresentar a chave de acesso")
    @ApiResponse(responseCode = "200", description = "Modelo encontrado", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "Modelo de outro professor")
    public ModeloLlmResponseDto consultar(@PathVariable Long professorId, @PathVariable Long modeloId) {
        return service.consultar(professorId, modeloId);
    }

    @PutMapping("/{modeloId}")
    @Operation(summary = "Editar modelo", description = "Trocar host, porta ou caminho base exige uma chave diferente. Para o mesmo destino, omita a chave para mantê-la.")
    @ApiResponse(responseCode = "200", description = "Modelo atualizado", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "Modelo de outro professor")
    @ApiResponse(responseCode = "400", description = "Dados obrigatórios inválidos")
    @ApiResponse(responseCode = "422", description = "URL ou chave inválida")
    public ModeloLlmResponseDto editar(@PathVariable Long professorId, @PathVariable Long modeloId,
                                       @Valid @RequestBody ModeloLlmUpdateDto dados) {
        return service.editar(professorId, modeloId, dados);
    }

    @DeleteMapping("/{modeloId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Excluir modelo sem vínculos ativos")
    @ApiResponse(responseCode = "204", description = "Modelo excluído")
    @ApiResponse(responseCode = "403", description = "Modelo de outro professor")
    @ApiResponse(responseCode = "422", description = "Modelo ainda vinculado a atividade")
    public void remover(@PathVariable Long professorId, @PathVariable Long modeloId) {
        service.remover(professorId, modeloId);
    }
}
