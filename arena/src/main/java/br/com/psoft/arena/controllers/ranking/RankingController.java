package br.com.psoft.arena.controllers.ranking;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.psoft.arena.dtos.ranking.RankingResponseDto;
import br.com.psoft.arena.services.ranking.RankingService;
import lombok.RequiredArgsConstructor;
/**
 * 
 * RankingController
 * Controller REST responsável por expor os endpoints de consulta de ranking
 * por atividade e por turma.  
 */
@RestController 
@RequiredArgsConstructor 
public class RankingController {

    private final RankingService rankingService; 

    /**
     * Endpoint para consultar o ranking de estudante em uma atividade 
     * específica. 
     * 
     * @param atividadeId identificador da atividade 
     * @param usuarioId Identificador do usuário solicitante (estudante ou professor)
     * @return {@link ResponseEntity} contendo o {@link RankingResponseDto} com status HTTP 200 (OK)
     * 
     */
    @GetMapping("/atividades/{atividadeId}/ranking")
    public ResponseEntity<RankingResponseDto> consultarRankingAtividade(
        @PathVariable  Long atividadeId,
        @RequestParam Long usuarioId ){
        return  ResponseEntity.ok(rankingService.consultarRankingAtividade(atividadeId, usuarioId)); 
        }

    /**
     * Endpoint para consultar o ranking geral de estudantes em uma turma.
   *  @param turmaId   identificador da turma
     * @param usuarioId identificador do usuário solicitante (estudante ou professor)
     * @return {@link ResponseEntity} contendo o {@link RankingResponseDto} com status HTTP 200 (OK)
     */
    @GetMapping("/turmas/{turmaId}/ranking")
    public ResponseEntity<RankingResponseDto> consultarRankingTurma(
        @PathVariable  Long turmaId, 
        @RequestParam  Long usuarioId){
        return  ResponseEntity.ok(rankingService.consultarRankingTurma(turmaId, usuarioId));             
        }
    
}
