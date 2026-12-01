package br.com.psoft.arena.dtos.submissao.submissaoProfessor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;

import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import io.swagger.v3.oas.annotations.media.Schema;

@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "SubmissaoProfessorResponseDto", description = "Item da listagem de submissões de uma atividade, visão do professor responsável pela turma.")
public record SubmissaoProfessorResponseDto(
    @Schema(description = "Identificador da submissão.", example = "10")
    Long id,
    @Schema(description = "Identificador do estudante autor da submissão.", example = "1")
    Long estudanteId,
    @Schema(description = "Nome do estudante autor da submissão.", example = "Carlos")
    String estudanteNome,
    @Schema(description = "Matrícula do estudante autor da submissão.", example = "124567855")
    String estudanteMatricula,
    @Schema(description = "Identificador da atividade submetida.", example = "100")
    Long atividadeId,
    @Schema(description = "Data e hora em que a submissão foi registrada.", example = "2026-11-28T14:20:00")
    LocalDateTime dataHoraSubmissao,
    @Schema(description = "Versão da solução submetida para a atividade.", example = "2")
    Integer versao,
    @Schema(description = "Estado atual da submissão.", example = "CONCLUIDA")
    StatusSubmissao status,
    @Schema(description = "Descrição legível do estado atual da submissão.", example = "Concluída")
    String descricaoStatus,
    @Schema(description = "Nota da avaliação; omitida enquanto a submissão não estiver concluída.", example = "8.5", nullable = true)
    BigDecimal nota
) {

    public static SubmissaoProfessorResponseDto de(
        SubmissaoModel submissao,
        BigDecimal nota
    ) {
        return new SubmissaoProfessorResponseDto(
            submissao.getId(),
            submissao.getEstudante().getId(),
            submissao.getEstudante().getNome(),
            submissao.getEstudante().getMatricula(),
            submissao.getAtividadeId(),
            submissao.getDataHoraSubmissao(),
            submissao.getVersao(),
            submissao.getStatus(),
            submissao.getStatus().getDescricao(),
            submissao.getStatus() == StatusSubmissao.CONCLUIDA ? nota : null
        );
    }
}
