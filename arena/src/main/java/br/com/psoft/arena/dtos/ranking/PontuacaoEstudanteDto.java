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
 * PontuacaoEstudanteDto
 * Dto auxiliar que armazena a pontuação consolidada de um estudante antes da ordenação
 * e da atribuição. 
 */
public class PontuacaoEstudanteDto {
   /**
     * Identificador único do estudante.
     */
    private Long estudanteId;

    /**
     * Nome do estudante, utilizado também como critério alfabético secundário de ordenação.
     */
    private String nome;

    /**
     * Pontuação total acumulada ou obtida pelo estudante.
     */
    private BigDecimal pontuacao;

    
}
