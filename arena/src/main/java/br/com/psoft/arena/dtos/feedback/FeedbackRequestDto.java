package br.com.psoft.arena.dtos.feedback;

import br.com.psoft.arena.models.feedback.FeedbackModel;
import br.com.psoft.arena.models.feedback.PosicaoFeedback;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * DTO de entrada do envio de feedback sobre uma avaliação (US19).
 *
 * <p>A identificação do estudante autor e da submissão avaliada fazem parte da
 * URL do recurso; o corpo traz apenas a manifestação do estudante.
 */
@Getter
@Setter
@NoArgsConstructor
@Schema(name = "FeedbackRequestDto", description = "Feedback enviado pelo estudante sobre o resultado de uma avaliação concluída.")
public class FeedbackRequestDto {

    @NotNull(message = "A indicação de concordância ou discordância é obrigatória.")
    @Schema(
        description = "Indicação do estudante sobre o resultado: CONCORDO ou DISCORDO.",
        example = "DISCORDO",
        requiredMode = Schema.RequiredMode.REQUIRED
    )
    private PosicaoFeedback posicao;

    @NotBlank(message = "O comentário é obrigatório.")
    @Size(
        max = FeedbackModel.TAMANHO_MAXIMO_COMENTARIO,
        message = "O comentário não pode ter mais de 2000 caracteres."
    )
    @Schema(
        description = "Comentário do estudante sobre a avaliação. Obrigatório: não pode ser ausente, "
            + "nulo, vazio, só com espaços nem ultrapassar 2000 caracteres.",
        example = "A nota não considerou o tratamento de exceções que implementei.",
        maxLength = 2000,
        requiredMode = Schema.RequiredMode.REQUIRED
    )
    private String comentario;
}
