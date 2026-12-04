package br.com.psoft.arena.dtos.desempenho;

import java.math.BigDecimal;

import br.com.psoft.arena.models.atividade.StatusAtividade;
import br.com.psoft.arena.models.submissao.StatusSubmissao;

/**
 * Situação de um estudante em uma atividade da turma (US16).
 *
 * <p>Quando o estudante não possui submissões, os campos da última submissão e
 * a nota ficam nulos. A nota só é preenchida quando a última submissão está
 * concluída e possui avaliação persistida.
 *
 * @param atividadeId             identificador da atividade.
 * @param titulo                  título da atividade.
 * @param statusAtividade         status atual da atividade.
 * @param quantidadeSubmissoes    total de submissões do estudante na atividade.
 * @param ultimaSubmissaoId       identificador da última submissão, se existir.
 * @param ultimaSubmissaoVersao   versão da última submissão, se existir.
 * @param ultimaSubmissaoStatus   status da última submissão, se existir.
 * @param nota                    nota da última submissão, quando disponível.
 */
public record DesempenhoAtividadeEstudanteDto(
        Long atividadeId,
        String titulo,
        StatusAtividade statusAtividade,
        int quantidadeSubmissoes,
        Long ultimaSubmissaoId,
        Integer ultimaSubmissaoVersao,
        StatusSubmissao ultimaSubmissaoStatus,
        BigDecimal nota) {
}
