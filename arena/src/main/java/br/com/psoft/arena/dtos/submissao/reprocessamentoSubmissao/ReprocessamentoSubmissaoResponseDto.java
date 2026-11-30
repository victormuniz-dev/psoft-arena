package br.com.psoft.arena.dtos.submissao.reprocessamentoSubmissao;

import java.time.LocalDateTime;

import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO de resposta para a solicitação de reprocessamento de uma submissão com falha (US12).
 */

@Data 
@NoArgsConstructor 
@AllArgsConstructor 
public class ReprocessamentoSubmissaoResponseDto {

    private Long submissaoId; 
    private Long atividadeId; 
    private Integer versao; 
    private StatusSubmissao statusAtual; 
    private LocalDateTime dataHoraSubmissao; 
    private String mensagem; 
    
    /**
     * Converte uma {@link SubmissaoModel} reprocessada em seu respectivo DTO de resposta.
     *
     * @param submissao entidade da submissão já atualizada no estado {@code EM_FILA}
     * @return instância preenchida de {@link ReprocessamentoSubmissaoResponseDto}
     */
    public static ReprocessamentoSubmissaoResponseDto fromModel(SubmissaoModel submissao) {
  return new ReprocessamentoSubmissaoResponseDto(
            submissao.getId(),
            submissao.getAtividadeId(),
            submissao.getVersao(),
            submissao.getStatus(),
            submissao.getDataHoraSubmissao(),
            "Submissão reprocessada com sucesso e encaminhada novamente para a fila de avaliação."
        );
    }
}