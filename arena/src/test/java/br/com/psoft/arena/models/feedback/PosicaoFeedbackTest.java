package br.com.psoft.arena.models.feedback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.json.JsonMapper;

@DisplayName("PosicaoFeedback (US19)")
class PosicaoFeedbackTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules().build();

    @Test
    @DisplayName("exatamente as duas indicações previstas na US19, com descrição legível")
    void possuiAsDuasIndicacoes() {
        assertThat(PosicaoFeedback.values())
            .extracting(Enum::name)
            .containsExactly("CONCORDO", "DISCORDO");
        assertThat(PosicaoFeedback.CONCORDO.getDescricao()).isEqualTo("Concordo");
        assertThat(PosicaoFeedback.DISCORDO.getDescricao()).isEqualTo("Discordo");
    }

    @Test
    @DisplayName("lê a indicação exatamente como enviada; variações de caixa e espaços são rejeitadas")
    void leituraEstritaDoEnum() throws Exception {
        assertThat(objectMapper.readValue("\"CONCORDO\"", PosicaoFeedback.class))
            .isEqualTo(PosicaoFeedback.CONCORDO);
        assertThat(objectMapper.readValue("\"DISCORDO\"", PosicaoFeedback.class))
            .isEqualTo(PosicaoFeedback.DISCORDO);

        assertThatThrownBy(() -> objectMapper.readValue("\"discordo\"", PosicaoFeedback.class))
            .isInstanceOf(InvalidFormatException.class);
        assertThatThrownBy(() -> objectMapper.readValue("\" Discordo \"", PosicaoFeedback.class))
            .isInstanceOf(InvalidFormatException.class);
    }

    @Test
    @DisplayName("rejeita indicação desconhecida no JSON")
    void rejeitaIndicacaoDesconhecida() {
        assertThatThrownBy(() -> objectMapper.readValue("\"TALVEZ\"", PosicaoFeedback.class))
            .isInstanceOf(InvalidFormatException.class);
    }

    @Test
    @DisplayName("cada indicação tem uma descrição própria, diferente entre si")
    void descricoesDistintas() {
        assertThat(PosicaoFeedback.CONCORDO.getDescricao())
            .isNotEqualTo(PosicaoFeedback.DISCORDO.getDescricao())
            .isNotEqualTo(PosicaoFeedback.CONCORDO.name());
        assertThat(PosicaoFeedback.DISCORDO.getDescricao())
            .isNotEqualTo(PosicaoFeedback.DISCORDO.name());
    }
}
