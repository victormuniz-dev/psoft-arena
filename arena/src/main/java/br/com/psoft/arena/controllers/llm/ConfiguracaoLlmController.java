package br.com.psoft.arena.controllers.llm;

import java.util.List;
import br.com.psoft.arena.dtos.llm.ConfiguracaoLlmResponseDto;
import br.com.psoft.arena.services.llm.ConfiguracaoLlmService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/professores/{professorId}/atividades/{atividadeId}/modelos-llm")
@RequiredArgsConstructor
@Tag(name = "Modelos de LLM da atividade")
@ApiResponse(responseCode = "404", description = "Recurso inexistente")
@ApiResponse(responseCode = "403", description = "Professor sem permissão")
public class ConfiguracaoLlmController {
    private final ConfiguracaoLlmService service;

    @GetMapping
    @Operation(summary = "Listar o modelo padrão e os adicionais ativos")
    @ApiResponse(responseCode = "200", description = "Configurações ativas", useReturnTypeSchema = true)
    public List<ConfiguracaoLlmResponseDto> listar(@PathVariable Long professorId, @PathVariable Long atividadeId) {
        return service.listar(professorId, atividadeId);
    }

    @PostMapping("/{modeloId}")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Adicionar um modelo do catálogo à atividade")
    @ApiResponse(responseCode = "201", description = "Configuração criada", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "422", description = "Modelo já associado")
    public ConfiguracaoLlmResponseDto adicionar(@PathVariable Long professorId, @PathVariable Long atividadeId,
                                               @PathVariable Long modeloId) {
        return service.adicionar(professorId, atividadeId, modeloId);
    }

    @DeleteMapping("/configuracoes/{configuracaoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Desvincular um adicional pelo id da configuração, preservando o cadastro e o histórico")
    @ApiResponse(responseCode = "204", description = "Configuração desvinculada")
    @ApiResponse(responseCode = "422", description = "O modelo padrão não pode ser removido")
    public void remover(@PathVariable Long professorId, @PathVariable Long atividadeId, @PathVariable Long configuracaoId) {
        service.remover(professorId, atividadeId, configuracaoId);
    }
}
