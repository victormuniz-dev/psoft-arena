package br.com.psoft.arena.dtos.ranking;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data 
@Builder 
@NoArgsConstructor 
@AllArgsConstructor 
/**
 * Dto que representa a posição, identificação e pontuação de um estudante em um ranking.   
 */
public class ItemRankingDto {
    /**
     * Posicão ocupado pelo o estudante na classificação geral(considerando empates). 
     */
    private Integer posicao;
    /**
     * Identificador único do estudante.
     */
    private  Long estudanteId; 
    /** Nome do estudante no Ranking. */
    private  String estudanteNome; 
   /**
     * Pontuação obtida pelo estudante na atividade ou consolidada na turma.
     */
    private BigDecimal pontuacao; 
    
}
