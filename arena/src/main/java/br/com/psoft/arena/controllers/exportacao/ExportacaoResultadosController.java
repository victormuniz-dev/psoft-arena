package br.com.psoft.arena.controllers.exportacao;

import java.nio.charset.StandardCharsets;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.psoft.arena.dtos.exportacao.ArquivoExportacaoDto;
import br.com.psoft.arena.services.exportacao.ExportacaoResultadosService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Exposição HTTP da exportação de resultados em CSV (US20).
 *
 * <p>O controller não contém regra de negócio: repassa os identificadores ao
 * {@link ExportacaoResultadosService} e transforma o arquivo recebido em resposta HTTP.
 * Erros de professor, atividade ou turma inexistente (404) e de professor sem acesso (403)
 * são lançados pelo service e convertidos pelo {@code GlobalExceptionHandler}.
 */
@Tag(name = "Exportação de Resultados (Professor)", description = "Exportação, pelo professor responsável, dos resultados dos estudantes em formato CSV.")
@RestController
@RequestMapping("/professores/{professorId}")
@RequiredArgsConstructor
public class ExportacaoResultadosController {

    /** Tipo de conteúdo da resposta: {@code text/csv; charset=UTF-8}. */
    private static final MediaType TEXT_CSV_UTF8 =
            new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final ExportacaoResultadosService exportacaoResultadosService;

    @Operation(summary = "Exportar resultados de uma atividade",
            description = "Gera um arquivo CSV com uma linha por estudante da turma da atividade. "
                    + "Estudantes sem submissão aparecem com quantidade 0 e nota vazia.")
    @ApiResponse(responseCode = "200", description = "Arquivo CSV (UTF-8 com BOM, separador ';').")
    @ApiResponse(responseCode = "403", description = "Professor não é responsável pela turma da atividade.")
    @ApiResponse(responseCode = "404", description = "Professor ou atividade não encontrado.")
    @GetMapping("/atividades/{atividadeId}/resultados/exportacao")
    public ResponseEntity<byte[]> exportarResultadosDaAtividade(
            @Parameter(description = "Identificador do professor responsável pela turma.") @PathVariable Long professorId,
            @Parameter(description = "Identificador da atividade.") @PathVariable Long atividadeId) {
        return montarResposta(
                exportacaoResultadosService.exportarResultadosDaAtividade(professorId, atividadeId));
    }

    @Operation(summary = "Exportar resultados de uma turma",
            description = "Gera um arquivo CSV com uma linha por estudante e por atividade da turma.")
    @ApiResponse(responseCode = "200", description = "Arquivo CSV (UTF-8 com BOM, separador ';').")
    @ApiResponse(responseCode = "403", description = "Professor não é responsável pela turma.")
    @ApiResponse(responseCode = "404", description = "Professor ou turma não encontrado.")
    @GetMapping("/turmas/{turmaId}/resultados/exportacao")
    public ResponseEntity<byte[]> exportarResultadosDaTurma(
            @Parameter(description = "Identificador do professor responsável pela turma.") @PathVariable Long professorId,
            @Parameter(description = "Identificador da turma.") @PathVariable Long turmaId) {
        return montarResposta(
                exportacaoResultadosService.exportarResultadosDaTurma(professorId, turmaId));
    }

    /**
     * Converte o arquivo gerado pelo service em uma resposta de download:
     * {@code Content-Type: text/csv; charset=UTF-8}, {@code Content-Disposition: attachment}
     * e {@code Cache-Control: no-store}, porque o arquivo contém dados pessoais dos estudantes.
     */
    private ResponseEntity<byte[]> montarResposta(ArquivoExportacaoDto arquivo) {
        ContentDisposition disposicao = ContentDisposition.attachment()
                .filename(arquivo.nomeArquivo(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(TEXT_CSV_UTF8)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicao.toString())
                .cacheControl(CacheControl.noStore())
                .contentLength(arquivo.conteudo().length)
                .body(arquivo.conteudo());
    }
}