package br.com.psoft.arena.dtos.feedback;

import java.time.LocalDateTime;

import br.com.psoft.arena.models.feedback.FeedbackModel;
import br.com.psoft.arena.models.feedback.PosicaoFeedback;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * DTO de saída de um feedback sobre a avaliação (US19).
 *
 * <p>Expõe a identificação do feedback, da avaliação e da submissão a que ele
 * se refere, o estudante autor e a manifestação enviada. Nenhum dado sensível
 * (por exemplo, a chave de API do LLM) é exposto.
 *
 * @param id                identificador do feedback.
 * @param avaliacaoId       identificador da avaliação comentada.
 * @param submissaoId       identificador da submissão avaliada.
 * @param atividadeId       identificador da atividade da submissão.
 * @param estudanteId       identificador do estudante autor.
 * @param estudanteNome     nome do estudante autor.
 * @param estudanteMatricula matrícula do estudante autor.
 * @param posicao           indicação de concordância ou discordância.
 * @param descricaoPosicao  descrição legível da indicação.
 * @param comentario        comentário enviado.
 * @param dataHoraEnvio     data e hora do envio.
 * @param maisRecente       indica se este é o feedback mais recente para a avaliação.
 */
@Schema(name = "FeedbackResponseDto", description = "Feedback registrado sobre uma avaliação concluída.")
public record FeedbackResponseDto(
    @Schema(description = "Identificador do feedback.", example = "15")
    Long id,
    @Schema(description = "Identificador da avaliação comentada.", example = "7")
    Long avaliacaoId,
    @Schema(description = "Identificador da submissão avaliada.", example = "10")
    Long submissaoId,
    @Schema(description = "Identificador da atividade da submissão.", example = "100")
    Long atividadeId,
    @Schema(description = "Identificador do estudante autor do feedback.", example = "1")
    Long estudanteId,
    @Schema(description = "Nome do estudante autor do feedback.", example = "Carlos")
    String estudanteNome,
    @Schema(description = "Matrícula do estudante autor do feedback.", example = "124567855")
    String estudanteMatricula,
    @Schema(description = "Indicação do estudante sobre o resultado.", example = "DISCORDO")
    PosicaoFeedback posicao,
    @Schema(description = "Descrição legível da indicação.", example = "Discordo")
    String descricaoPosicao,
    @Schema(description = "Comentário enviado pelo estudante.", example = "A nota não considerou o tratamento de exceções.")
    String comentario,
    @Schema(description = "Data e hora do envio do feedback.", example = "2026-12-07T14:20:00")
    LocalDateTime dataHoraEnvio,
    @Schema(description = "Indica se este é o feedback mais recente para a avaliação.", example = "true")
    boolean maisRecente
) {

    public static FeedbackResponseDto de(FeedbackModel feedback, boolean maisRecente) {
        return new FeedbackResponseDto(
            feedback.getId(),
            feedback.getAvaliacao().getId(),
            feedback.getAvaliacao().getSubmissao().getId(),
            feedback.getAvaliacao().getSubmissao().getAtividadeId(),
            feedback.getEstudante().getId(),
            feedback.getEstudante().getNome(),
            feedback.getEstudante().getMatricula(),
            feedback.getPosicao(),
            feedback.getPosicao().getDescricao(),
            feedback.getComentario(),
            feedback.getDataHoraEnvio(),
            maisRecente
        );
    }
}
