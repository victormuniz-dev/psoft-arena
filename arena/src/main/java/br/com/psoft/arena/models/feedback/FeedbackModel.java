package br.com.psoft.arena.models.feedback;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Feedback enviado pelo estudante sobre o resultado da avaliação de sua
 * submissão (US19).
 *
 * <p>O feedback está associado à <b>avaliação</b> (e não apenas à submissão),
 * porque é sobre o resultado produzido por ela que o estudante se manifesta.
 * A submissão e a atividade são acessadas pela própria avaliação, evitando
 * duplicar o vínculo.
 *
 * <p>Feedbacks são <b>registros imutáveis</b>: não há setters nem métodos de
 * edição. Um novo envio para a mesma avaliação cria um novo registro, de modo
 * que o histórico nunca é sobrescrito nem apagado. A invariante "a avaliação
 * está concluída" é verificada no momento da criação e não pode mudar depois
 * para um registro já gravado.
 */
@Entity
@Table(name = "tb_feedback")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FeedbackModel {

    public static final int TAMANHO_MAXIMO_COMENTARIO = 2000;
    public static final String MENSAGEM_AVALIACAO_NAO_CONCLUIDA =
        "O feedback só pode ser enviado após a conclusão da avaliação da submissão.";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "avaliacao_id", nullable = false)
    private AvaliacaoModel avaliacao;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "estudante_id", nullable = false)
    private EstudanteModel estudante;

    @Column(length = TAMANHO_MAXIMO_COMENTARIO, nullable = false)
    private String comentario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PosicaoFeedback posicao;

    @Column(name = "data_hora_envio", nullable = false)
    private LocalDateTime dataHoraEnvio;

    /**
     * Cria um novo feedback, validando a regra central da US19: somente
     * avaliações concluídas recebem feedback.
     *
     * @param avaliacao  avaliação avaliada pelo estudante.
     * @param estudante  estudante autor do feedback.
     * @param comentario comentário enviado pelo estudante (obrigatório).
     * @param posicao    indicação de concordância ou discordância.
     * @param dataHoraEnvio instante do envio.
     * @throws BusinessRuleException se a avaliação ainda não estiver concluída.
     */
    public FeedbackModel(
        AvaliacaoModel avaliacao,
        EstudanteModel estudante,
        String comentario,
        PosicaoFeedback posicao,
        LocalDateTime dataHoraEnvio
    ) {
        if (avaliacao == null) {
            throw new IllegalArgumentException("A avaliação é obrigatória.");
        }
        if (estudante == null) {
            throw new IllegalArgumentException("O estudante é obrigatório.");
        }
        if (posicao == null) {
            throw new IllegalArgumentException("A indicação de concordância ou discordância é obrigatória.");
        }
        garantirAvaliacaoConcluida(avaliacao);

        this.avaliacao = avaliacao;
        this.estudante = estudante;
        this.comentario = normalizarComentario(comentario);
        this.posicao = posicao;
        this.dataHoraEnvio = (dataHoraEnvio == null ? LocalDateTime.now() : dataHoraEnvio)
            .truncatedTo(ChronoUnit.MICROS);
    }

    /**
     * Indica se a avaliação informada já foi concluída, ou seja, se a submissão
     * avaliada está no estado {@link StatusSubmissao#CONCLUIDA}. Os demais
     * estados (Submetida, Em fila, Processando e Falha) não permitem feedback.
     *
     * @param avaliacao avaliação verificada.
     * @return {@code true} se a avaliação estiver concluída.
     */
    public static boolean avaliacaoConcluida(AvaliacaoModel avaliacao) {
        return avaliacao != null
            && avaliacao.getSubmissao() != null
            && avaliacao.getSubmissao().getStatus() == StatusSubmissao.CONCLUIDA;
    }

    /**
     * O comentário é obrigatório na US19: o feedback deve conter, no mínimo, o
     * comentário e a indicação de concordância ou discordância. Um comentário
     * nulo, vazio ou só com espaços é rejeitado aqui, na criação do registro.
     *
     * @throws IllegalArgumentException se o comentário for nulo ou em branco.
     */
    private static String normalizarComentario(String comentario) {
        if (comentario == null || comentario.isBlank()) {
            throw new IllegalArgumentException("O comentário é obrigatório.");
        }

        return comentario.strip();
    }

    private static void garantirAvaliacaoConcluida(AvaliacaoModel avaliacao) {
        if (!avaliacaoConcluida(avaliacao)) {
            throw new BusinessRuleException(MENSAGEM_AVALIACAO_NAO_CONCLUIDA);
        }
    }
}
