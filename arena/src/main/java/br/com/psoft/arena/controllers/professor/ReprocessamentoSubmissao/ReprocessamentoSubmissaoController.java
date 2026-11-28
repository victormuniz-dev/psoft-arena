package br.com.psoft.arena.controllers.professor.ReprocessamentoSubmissao;

import br.com.psoft.arena.ArenaApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.psoft.arena.dtos.submissao.reprocessamentoSubmissao.ReprocessamentoSubmissaoResponseDto;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.services.submissao.reprocessamentoSubmissao.ReprocessamentoSubmissaoService;

/**
 * Controlador REST responsável por expor o endpoint de reprocessamento
 * de submissões com falha para professores (US12).
 */
@RestController 
@RequestMapping ("/api/professor/{professorId}/submissoes/{submissaoId}/reprocessar")
public class ReprocessamentoSubmissaoController {
    private final ArenaApplication arenaApplication;
    private final ReprocessamentoSubmissaoService reprocessamentoService; 

    public ReprocessamentoSubmissaoController(ReprocessamentoSubmissaoService reprocessamentoService, ArenaApplication arenaApplication){
        this.reprocessamentoService = reprocessamentoService;
        this.arenaApplication = arenaApplication; 
    }

    /**
     * Endpoint que permite ao professor solicitar uma nova tentativa de avaliação
     * para uma submissão que encerrou com status {@code FALHA}.
     *
     * @param professorId identificador do professor solicitante
     * @param submissaoId identificador da submissão a ser reprocessada
     * @return resposta HTTP 202 (Accepted) contendo os dados da submissão reenfileirada
     */
    @PostMapping 
    public  ResponseEntity<ReprocessamentoSubmissaoResponseDto> reprocessar(
            @PathVariable  Long professorId,
            @PathVariable  Long submissaoId){
        SubmissaoModel submissao = reprocessamentoService.reprocessar(professorId, submissaoId); 
        return ResponseEntity.accepted().body(ReprocessamentoSubmissaoResponseDto.fromModel(submissao)); 

    }

    
}
