package br.com.psoft.arena.dtos.exportacao;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

import br.com.psoft.arena.models.submissao.StatusSubmissao;

/**
 * Uma linha do arquivo de exportação (US20): um estudante em uma atividade.
 *
 * @param estudante            nome do estudante
 * @param matricula            matrícula do estudante
 * @param atividade            título da atividade
 * @param quantidadeSubmissoes total de submissões do estudante na atividade (0 se não submeteu)
 * @param ultimaSubmissao      data e hora da última submissão; {@code null} se não submeteu
 * @param status               situação da última submissão; {@code null} se não submeteu
 * @param nota                 nota obtida; {@code null} enquanto não houver avaliação
 */
public record ResultadoExportacaoDto(
        String estudante,
        String matricula,
        String atividade,
        int quantidadeSubmissoes,
        LocalDateTime ultimaSubmissao,
        StatusSubmissao status,
        BigDecimal nota) {

    public ResultadoExportacaoDto {
        Objects.requireNonNull(estudante, "estudante é obrigatório");
        Objects.requireNonNull(matricula, "matricula é obrigatória");
        Objects.requireNonNull(atividade, "atividade é obrigatória");
        if (quantidadeSubmissoes < 0) {
            throw new IllegalArgumentException("quantidadeSubmissoes não pode ser negativa");
        }
    }

    /** Linha de um estudante que ainda não submeteu na atividade. */
    public static ResultadoExportacaoDto semSubmissao(String estudante, String matricula, String atividade) {
        return new ResultadoExportacaoDto(estudante, matricula, atividade, 0, null, null, null);
    }
}