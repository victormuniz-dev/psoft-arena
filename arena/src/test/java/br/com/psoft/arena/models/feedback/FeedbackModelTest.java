package br.com.psoft.arena.models.feedback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.avaliacao.NotaFinal;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;

@DisplayName("FeedbackModel (US19)")
class FeedbackModelTest {

    private static final LocalDateTime ENVIO = LocalDateTime.of(2026, 12, 7, 10, 30);

    private final EstudanteModel estudante =
        new EstudanteModel("Carlos", "2026001", "carlos@arena.psoft.ufcg.edu.br");

    @Nested
    @DisplayName("construção")
    class Construcao {

        @Test
        @DisplayName("registra o feedback de uma avaliação concluída")
        void registraFeedbackDeAvaliacaoConcluida() {
            AvaliacaoModel avaliacao = avaliacaoDa(submissaoNoEstado(StatusSubmissao.CONCLUIDA));

            FeedbackModel feedback = new FeedbackModel(
                avaliacao,
                estudante,
                "  A nota parece justa.  ",
                PosicaoFeedback.CONCORDO,
                ENVIO
            );

            assertThat(feedback.getAvaliacao()).isSameAs(avaliacao);
            assertThat(feedback.getEstudante()).isSameAs(estudante);
            assertThat(feedback.getPosicao()).isEqualTo(PosicaoFeedback.CONCORDO);
            assertThat(feedback.getComentario()).isEqualTo("A nota parece justa.");
            assertThat(feedback.getDataHoraEnvio()).isEqualTo(ENVIO);
            assertThat(feedback.getId()).isNull();
        }

        @Test
        @DisplayName("rejeita feedback de avaliação não concluída")
        void rejeitaAvaliacaoNaoConcluida() {
            AvaliacaoModel avaliacao = avaliacaoDa(submissaoNoEstado(StatusSubmissao.FALHA));

            BusinessRuleException erro = assertThrows(
                BusinessRuleException.class,
                () -> new FeedbackModel(avaliacao, estudante, "Comentário", PosicaoFeedback.DISCORDO, ENVIO)
            );

            assertThat(erro.getMessage()).isEqualTo(FeedbackModel.MENSAGEM_AVALIACAO_NAO_CONCLUIDA);
        }

        @Test
        @DisplayName("rejeita avaliação ausente, estudante ausente e posição ausente")
        void rejeitaReferenciasAusentes() {
            AvaliacaoModel avaliacao = avaliacaoDa(submissaoNoEstado(StatusSubmissao.CONCLUIDA));

            IllegalArgumentException semAvaliacao = assertThrows(
                IllegalArgumentException.class,
                () -> new FeedbackModel(null, estudante, "Comentário", PosicaoFeedback.CONCORDO, ENVIO)
            );
            IllegalArgumentException semEstudante = assertThrows(
                IllegalArgumentException.class,
                () -> new FeedbackModel(avaliacao, null, "Comentário", PosicaoFeedback.CONCORDO, ENVIO)
            );
            IllegalArgumentException semPosicao = assertThrows(
                IllegalArgumentException.class,
                () -> new FeedbackModel(avaliacao, estudante, "Comentário", null, ENVIO)
            );

            assertThat(semAvaliacao.getMessage()).isEqualTo("A avaliação é obrigatória.");
            assertThat(semEstudante.getMessage()).isEqualTo("O estudante é obrigatório.");
            assertThat(semPosicao.getMessage()).isEqualTo("A indicação de concordância ou discordância é obrigatória.");
        }

        @Test
        @DisplayName("rejeita comentário ausente, nulo ou só com espaços")
        void rejeitaComentarioAusente() {
            AvaliacaoModel avaliacao = avaliacaoDa(submissaoNoEstado(StatusSubmissao.CONCLUIDA));

            IllegalArgumentException semComentario = assertThrows(IllegalArgumentException.class,
                () -> new FeedbackModel(avaliacao, estudante, null, PosicaoFeedback.DISCORDO, ENVIO));
            IllegalArgumentException vazio = assertThrows(IllegalArgumentException.class,
                () -> new FeedbackModel(avaliacao, estudante, "", PosicaoFeedback.DISCORDO, ENVIO));
            IllegalArgumentException emBranco = assertThrows(IllegalArgumentException.class,
                () -> new FeedbackModel(avaliacao, estudante, "   ", PosicaoFeedback.DISCORDO, ENVIO));

            assertThat(semComentario.getMessage()).isEqualTo("O comentário é obrigatório.");
            assertThat(vazio.getMessage()).isEqualTo("O comentário é obrigatório.");
            assertThat(emBranco.getMessage()).isEqualTo("O comentário é obrigatório.");
        }

        @Test
        @DisplayName("preserva comentário de exatamente o tamanho máximo")
        void preservaComentarioNoLimite() {
            AvaliacaoModel avaliacao = avaliacaoDa(submissaoNoEstado(StatusSubmissao.CONCLUIDA));
            String limite = "a".repeat(FeedbackModel.TAMANHO_MAXIMO_COMENTARIO);

            FeedbackModel feedback = new FeedbackModel(
                avaliacao, estudante, limite, PosicaoFeedback.CONCORDO, ENVIO
            );

            assertThat(FeedbackModel.TAMANHO_MAXIMO_COMENTARIO).isEqualTo(2000);
            assertThat(feedback.getComentario()).isEqualTo(limite).hasSize(2000);
        }

        @Test
        @DisplayName("remove espaços nas pontas do comentário, inclusive de tabulação e quebras de linha")
        void removeEspacosNasPontas() {
            AvaliacaoModel avaliacao = avaliacaoDa(submissaoNoEstado(StatusSubmissao.CONCLUIDA));

            FeedbackModel feedback = new FeedbackModel(
                avaliacao, estudante, "\t A nota é justa.\n", PosicaoFeedback.CONCORDO, ENVIO
            );

            assertThat(feedback.getComentario()).isEqualTo("A nota é justa.");
        }

        @Test
        @DisplayName("usa o instante atual, truncado a microssegundos, quando a data não é informada")
        void usaDataAtualQuandoAusente() {
            AvaliacaoModel avaliacao = avaliacaoDa(submissaoNoEstado(StatusSubmissao.CONCLUIDA));
            LocalDateTime antes = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

            FeedbackModel feedback = new FeedbackModel(
                avaliacao, estudante, "Comentário", PosicaoFeedback.CONCORDO, null
            );

            assertThat(feedback.getDataHoraEnvio())
                .isBetween(antes, LocalDateTime.now().truncatedTo(ChronoUnit.MICROS).plusSeconds(1))
                .isEqualTo(feedback.getDataHoraEnvio().truncatedTo(ChronoUnit.MICROS));
        }
    }

    @Nested
    @DisplayName("avaliacaoConcluida")
    class AvaliacaoConcluida {

        @Test
        @DisplayName("só considera concluída a submissão no estado CONCLUIDA")
        void somenteEstadoConcluida() {
            for (StatusSubmissao status : StatusSubmissao.values()) {
                AvaliacaoModel avaliacao = avaliacaoDa(submissaoNoEstado(status));

                assertThat(FeedbackModel.avaliacaoConcluida(avaliacao))
                    .as("estado %s", status)
                    .isEqualTo(status == StatusSubmissao.CONCLUIDA);
            }
        }

        @Test
        @DisplayName("considera não concluída a avaliação ausente")
        void avaliacaoAusente() {
            assertThat(FeedbackModel.avaliacaoConcluida(null)).isFalse();
        }
    }

    private SubmissaoModel submissaoNoEstado(StatusSubmissao status) {
        SubmissaoModel submissao = new SubmissaoModel(estudante, 100L, "public class Solucao { }", 1);
        submissao.encaminharParaFila();
        submissao.iniciarProcessamento();

        switch (status) {
            case CONCLUIDA -> submissao.concluir();
            case FALHA -> submissao.falhar("Erro no LLM");
            default -> {
                // SUBMETIDA, EM_FILA e PROCESSANDO: estado intermediário alcançado acima
            }
        }

        return submissao;
    }

    private AvaliacaoModel avaliacaoDa(SubmissaoModel submissao) {
        return new AvaliacaoModel(
            submissao,
            new NotaFinal(new BigDecimal("8.5"), "Evidências", "Justificativa")
        );
    }
}
