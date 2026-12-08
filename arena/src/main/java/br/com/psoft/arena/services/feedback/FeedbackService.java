package br.com.psoft.arena.services.feedback;

import java.util.List;

import br.com.psoft.arena.dtos.feedback.FeedbackRequestDto;
import br.com.psoft.arena.dtos.feedback.FeedbackResponseDto;

/**
 * Contrato dos casos de uso da US19 (Feedback sobre a Avaliação).
 *
 * <p>O estudante envia e consulta o feedback sobre a avaliação de suas próprias
 * submissões; o professor consulta os feedbacks dos estudantes das turmas pelas
 * quais é responsável.
 */
public interface FeedbackService {

    /**
     * Registra um novo feedback do estudante sobre a avaliação de uma de suas
     * submissões. Cada envio cria um novo registro: o histórico anterior é
     * preservado.
     *
     * @param estudanteId identificador do estudante autor.
     * @param submissaoId identificador da submissão avaliada.
     * @param request     indicação de concordância/discordância e comentário.
     * @return o feedback registrado, marcado como o mais recente da avaliação.
     */
    FeedbackResponseDto enviar(Long estudanteId, Long submissaoId, FeedbackRequestDto request);

    /**
     * Consulta o histórico de feedbacks enviados por um estudante.
     *
     * @param estudanteId identificador do estudante.
     * @param atividadeId filtro opcional por atividade.
     * @param submissaoId filtro opcional por submissão.
     * @return feedbacks em ordem cronológica, com o mais recente por último.
     */
    List<FeedbackResponseDto> consultarDoEstudante(
        Long estudanteId,
        Long atividadeId,
        Long submissaoId
    );

    /**
     * Consulta o histórico de feedbacks de uma submissão, restrito ao estudante
     * autor. Usado quando o estudante consulta o feedback de uma submissão
     * específica.
     *
     * @param estudanteId identificador do estudante autor.
     * @param submissaoId identificador da submissão.
     * @return feedbacks da avaliação da submissão em ordem cronológica.
     */
    List<FeedbackResponseDto> consultarDoEstudantePorSubmissao(Long estudanteId, Long submissaoId);

    /**
     * Consulta um feedback específico enviado por um estudante. Feedbacks de
     * outros estudantes não são expostos.
     *
     * @param estudanteId identificador do estudante autor.
     * @param feedbackId  identificador do feedback.
     * @return o feedback encontrado.
     */
    FeedbackResponseDto consultarDoEstudantePorId(Long estudanteId, Long feedbackId);

    /**
     * Consulta os feedbacks dos estudantes das turmas pelas quais o professor é
     * responsável.
     *
     * @param professorId identificador do professor responsável.
     * @param atividadeId filtro opcional por atividade.
     * @param submissaoId filtro opcional por submissão.
     * @return feedbacks em ordem cronológica, com o mais recente por último.
     */
    List<FeedbackResponseDto> consultarDoProfessor(
        Long professorId,
        Long atividadeId,
        Long submissaoId
    );
}
