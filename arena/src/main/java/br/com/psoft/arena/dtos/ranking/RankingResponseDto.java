package br.com.psoft.arena.dtos.ranking;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data 
@Builder 
@NoArgsConstructor 
@AllArgsConstructor 

/**
 * 
 * RankingResponseDto
 * DTO de resposta para consultas de ranking de uma atividade ou turma.
*/
public class RankingResponseDto {

    /**
     * Identificador da entidade consultada (ID da atividade ou ID da turma).
     */
    private Long referenciaId;
     /**
     * Título da atividade ou nome da turma correspondente ao ranking.
     */
    private String titulo; 
    /**
     * Escopo do ranking consultado (ex.: "ATIVIDADE" ou "TURMA").
     */
    private String tipo;
    
    /**
     * Lista ordenada de estudantes com suas respectivas posições e pontuações.
     */
    private List<ItemRankingDto> classificacao; 
    
}
