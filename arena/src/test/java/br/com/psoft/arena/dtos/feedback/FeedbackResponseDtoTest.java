package br.com.psoft.arena.dtos.feedback;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;

import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.avaliacao.NotaFinal;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.feedback.FeedbackModel;
import br.com.psoft.arena.models.feedback.PosicaoFeedback;
import br.com.psoft.arena.models.submissao.SubmissaoModel;

@DisplayName("FeedbackResponseDto (US19)")
class FeedbackResponseDtoTest {

    /** Campos documentados na US19; nenhum outro pode ser exposto. */
    private static final Set<String> CAMPOS_DOCUMENTADOS = Set.of(
        "id",
        "avaliacaoId",
        "submissaoId",
        "atividadeId",
        "estudanteId",
        "estudanteNome",
        "estudanteMatricula",
        "posicao",
        "descricaoPosicao",
        "comentario",
        "dataHoraEnvio",
        "maisRecente"
    );

    /**
     * Trechos que não podem aparecer no JSON: configuração de LLM, chave de API,
     * dados da avaliação (nota, justificativa, evidências) e dados pessoais do
     * estudante que não estão documentados (e-mail).
     */
    private static final Set<String> CAMPOS_PROIBIDOS = Set.of(
        "chaveApi",
        "chaveApiCriptografada",
        "chaveConfigurada",
        "urlApi",
        "nomeModelo",
        "configuracao",
        "configuracaoLlm",
        "llm",
        "prompt",
        "promptAvaliacao",
        "nota",
        "notaFinal",
        "justificativa",
        "evidencias",
        "resultados",
        "email",
        "estudanteEmail"
    );

    private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules().build();

    private FeedbackModel feedback;

    @BeforeEach
    void setUp() {
        EstudanteModel carlos = new EstudanteModel("Carlos", "2026001", "c@arena.psoft.ufcg.edu.br");
        ReflectionTestUtils.setField(carlos, "id", 1L);

        SubmissaoModel submissao = new SubmissaoModel(carlos, 100L, "public class Solucao { }", 1);
        submissao.encaminharParaFila();
        submissao.iniciarProcessamento();
        submissao.concluir();
        ReflectionTestUtils.setField(submissao, "id", 10L);

        AvaliacaoModel avaliacao = new AvaliacaoModel(
            submissao,
            new NotaFinal(new BigDecimal("8.5"), "Código limpo.", "Atende aos requisitos.")
        );
        ReflectionTestUtils.setField(avaliacao, "id", 7L);

        feedback = new FeedbackModel(
            avaliacao,
            carlos,
            "A justificativa ignorou o tratamento de exceções.",
            PosicaoFeedback.DISCORDO,
            LocalDateTime.of(2026, 12, 7, 14, 20)
        );
        ReflectionTestUtils.setField(feedback, "id", 15L);
    }

    @Test
    @DisplayName("monta o DTO a partir do modelo com todos os campos documentados")
    void montaDtoComTodosOsCampos() {
        FeedbackResponseDto dto = FeedbackResponseDto.de(feedback, true);

        assertThat(dto.id()).isEqualTo(15L);
        assertThat(dto.avaliacaoId()).isEqualTo(7L);
        assertThat(dto.submissaoId()).isEqualTo(10L);
        assertThat(dto.atividadeId()).isEqualTo(100L);
        assertThat(dto.estudanteId()).isEqualTo(1L);
        assertThat(dto.estudanteNome()).isEqualTo("Carlos");
        assertThat(dto.estudanteMatricula()).isEqualTo("2026001");
        assertThat(dto.posicao()).isEqualTo(PosicaoFeedback.DISCORDO);
        assertThat(dto.descricaoPosicao()).isEqualTo("Discordo");
        assertThat(dto.comentario()).isEqualTo("A justificativa ignorou o tratamento de exceções.");
        assertThat(dto.dataHoraEnvio()).isEqualTo(LocalDateTime.of(2026, 12, 7, 14, 20));
        assertThat(dto.maisRecente()).isTrue();
    }

    @Test
    @DisplayName("preserva o indicador de mais recente informado e o comentário nulo")
    void respeitaIndicadorMaisRecenteEComentarioNulo() {
        ReflectionTestUtils.setField(feedback, "comentario", null);

        FeedbackResponseDto dto = FeedbackResponseDto.de(feedback, false);

        assertThat(dto.maisRecente()).isFalse();
        assertThat(dto.comentario()).isNull();
        assertThat(dto.descricaoPosicao()).isEqualTo(PosicaoFeedback.DISCORDO.getDescricao());
    }

    @Test
    @DisplayName("o JSON expõe exatamente os campos documentados, sem campos proibidos")
    void jsonExpoeApenasCamposDocumentados() throws Exception {
        JsonNode json = objectMapper.readTree(
            objectMapper.writeValueAsString(FeedbackResponseDto.de(feedback, true))
        );

        Set<String> camposJson = new java.util.TreeSet<>();
        json.fieldNames().forEachRemaining(camposJson::add);

        assertThat(camposJson).containsExactlyInAnyOrderElementsOf(CAMPOS_DOCUMENTADOS);
        assertThat(camposJson).doesNotContainAnyElementsOf(CAMPOS_PROIBIDOS);
        assertThat(json.toString())
            .doesNotContain("chave-de-teste")
            .doesNotContain("https://")
            .doesNotContain("grok")
            .doesNotContain("8.5");
    }

    @Test
    @DisplayName("o JSON serializa a indicação e o mais recente exatamente como enviados")
    void jsonSerializaEnumEIndicador() throws Exception {
        JsonNode json = objectMapper.readTree(
            objectMapper.writeValueAsString(FeedbackResponseDto.de(feedback, true))
        );

        assertThat(json.get("posicao").asText()).isEqualTo("DISCORDO");
        assertThat(json.get("descricaoPosicao").asText()).isEqualTo("Discordo");
        assertThat(json.get("maisRecente").asBoolean()).isTrue();
        assertThat(json.get("estudanteNome").asText()).isEqualTo("Carlos");

        JsonNode semComentario = objectMapper.readTree(
            objectMapper.writeValueAsString(FeedbackResponseDto.de(feedback, false))
        );

        assertThat(semComentario.get("maisRecente").asBoolean()).isFalse();
    }
}
