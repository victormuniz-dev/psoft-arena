package br.com.psoft.arena.controllers.desempenho;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.psoft.arena.dtos.desempenho.DesempenhoEstudanteTurmaResponseDto;
import br.com.psoft.arena.services.desempenho.DesempenhoEstudanteTurmaService;
import lombok.RequiredArgsConstructor;

/**
 * Controlador REST para consulta do desempenho do estudante em uma turma (US16).
 *
 * <p>A rota é somente leitura e segue o padrão da consulta de atividades da US7:
 * {@code GET /api/estudante/{estudanteId}/turma/{turmaId}/desempenho}. Toda a
 * validação e o cálculo ficam em {@link DesempenhoEstudanteTurmaService}.
 *
 * <p><b>Limitação de autenticação:</b> {@code estudanteId} identifica o recurso
 * consultado, mas o sistema ainda não autentica o requisitante. O vínculo entre
 * o estudante e a turma é validado, porém isso não prova a identidade de quem
 * faz a requisição. A proteção efetiva contra consulta cruzada entre estudantes
 * depende da implementação futura de autenticação e autorização. Esta rota não
 * deve ser considerada segura contra acesso cruzado enquanto isso não existir.
 */
@RestController
@RequestMapping("/api/estudante/{estudanteId}/turma/{turmaId}/desempenho")
@RequiredArgsConstructor
public class DesempenhoEstudanteTurmaController {

    private final DesempenhoEstudanteTurmaService desempenhoEstudanteTurmaService;

    /**
     * Consulta o desempenho do estudante em todas as atividades da turma.
     *
     * @param estudanteId identificador do estudante.
     * @param turmaId     identificador da turma.
     * @return {@code 200 OK} com identificação, atividades e indicadores gerais.
     */
    @GetMapping
    public ResponseEntity<DesempenhoEstudanteTurmaResponseDto> consultarDesempenho(
            @PathVariable Long estudanteId,
            @PathVariable Long turmaId) {
        return ResponseEntity.ok(
                desempenhoEstudanteTurmaService.consultarDesempenho(estudanteId, turmaId));
    }
}
