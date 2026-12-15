package br.com.psoft.arena.services.exportacao;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import br.com.psoft.arena.dtos.exportacao.ResultadoExportacaoDto;
import br.com.psoft.arena.models.submissao.StatusSubmissao;

class GeradorCsvTest {

    private static final String CABECALHO =
            "Estudante;Matrícula;Atividade;Quantidade de submissões;Última submissão;Status;Nota\r\n";

    private static BigDecimal nota(String valor) {
        return new BigDecimal(valor);
    }

    private static ResultadoExportacaoDto linha(String estudante, String matricula, String atividade, BigDecimal nota) {
        return new ResultadoExportacaoDto(estudante, matricula, atividade, 2,
                LocalDateTime.of(2026, 12, 14, 9, 5, 7), StatusSubmissao.CONCLUIDA, nota);
    }

    @Test
    void listaVaziaGeraSomenteCabecalho() {
        assertThat(GeradorCsv.gerar(List.of())).isEqualTo(CABECALHO);
    }

    @Test
    void geraLinhaCompletaComDataStatusENota() {
        String csv = GeradorCsv.gerar(List.of(linha("Ana Lima", "2021001", "Lista 1", nota("8.5"))));

        assertThat(csv).isEqualTo(CABECALHO
                + "Ana Lima;2021001;Lista 1;2;2026-12-14 09:05:07;Concluída;8,5\r\n");
    }

    @Test
    void estudanteSemSubmissaoTemQuantidadeZeroEcamposVazios() {
        String csv = GeradorCsv.gerar(List.of(
                ResultadoExportacaoDto.semSubmissao("Bia Souza", "2021002", "Lista 1")));

        assertThat(csv).isEqualTo(CABECALHO + "Bia Souza;2021002;Lista 1;0;;Sem submissão;\r\n");
    }

    @Test
    void submissaoSemAvaliacaoTemNotaVazia() {
        var semNota = new ResultadoExportacaoDto("Caio", "2021003", "Lista 1", 1,
                LocalDateTime.of(2026, 12, 1, 8, 0, 0), StatusSubmissao.EM_FILA, null);

        assertThat(GeradorCsv.gerar(List.of(semNota)))
                .endsWith("Caio;2021003;Lista 1;1;2026-12-01 08:00:00;Em fila;\r\n");
    }

    @Test
    void formataNotaComVirgulaSemArredondarNemExibirZerosSobrando() {
        assertThat(GeradorCsv.gerar(List.of(linha("A", "1", "L", nota("10"))))).endsWith(";Concluída;10\r\n");
        assertThat(GeradorCsv.gerar(List.of(linha("A", "1", "L", nota("10.00"))))).endsWith(";Concluída;10\r\n");
        assertThat(GeradorCsv.gerar(List.of(linha("A", "1", "L", nota("7.25"))))).endsWith(";Concluída;7,25\r\n");
        assertThat(GeradorCsv.gerar(List.of(linha("A", "1", "L", nota("7.50"))))).endsWith(";Concluída;7,5\r\n");
        assertThat(GeradorCsv.gerar(List.of(linha("A", "1", "L", nota("0.00"))))).endsWith(";Concluída;0\r\n");
    }

    @Test
    void campoComSeparadorFicaEntreAspas() {
        String csv = GeradorCsv.gerar(List.of(linha("Silva; Ana", "1", "L", nota("5"))));

        assertThat(csv).contains("\"Silva; Ana\";1;L;");
    }

    @Test
    void aspasInternasSaoDuplicadas() {
        String csv = GeradorCsv.gerar(List.of(linha("Ana \"Nana\" Lima", "1", "L", nota("5"))));

        assertThat(csv).contains("\"Ana \"\"Nana\"\" Lima\";1;L;");
    }

    @Test
    void quebraDeLinhaNoCampoFicaEntreAspas() {
        String csv = GeradorCsv.gerar(List.of(linha("Ana", "1", "Parte 1\nParte 2", nota("5"))));

        assertThat(csv).contains("Ana;1;\"Parte 1\nParte 2\";2;");
    }

    @Test
    void mantemAcentosNoTexto() {
        String csv = GeradorCsv.gerar(List.of(linha("José Conceição", "1", "Atividade de Programação", nota("9"))));

        assertThat(csv).contains("José Conceição;1;Atividade de Programação;");
    }

    @Test
    void neutralizaTextosQueComecamComoFormula() {
        for (String perigoso : List.of("=1+1", "+1", "-1", "@SOMA(A1)", "\t=x")) {
            String csv = GeradorCsv.gerar(List.of(linha(perigoso, "1", "L", nota("5"))));

            assertThat(csv).contains("'" + perigoso + ";1;L;");
        }
    }

    @Test
    void neutralizaFormulaNaMatriculaENaAtividade() {
        String csv = GeradorCsv.gerar(List.of(linha("Ana", "=2+2", "@cmd", nota("5"))));

        assertThat(csv).contains("Ana;'=2+2;'@cmd;");
    }

    @Test
    void naoPrefixaTextoQueApenasContemSinalNoMeio() {
        String csv = GeradorCsv.gerar(List.of(linha("Ana-Maria", "1", "L", nota("5"))));

        assertThat(csv).contains("Ana-Maria;1;L;");
    }

    @Test
    void campoVazioNaoQuebraANeutralizacao() {
        String csv = GeradorCsv.gerar(List.of(linha("", "1", "L", nota("5"))));

        assertThat(csv).contains("\r\n;1;L;");
    }

    @Test
    void gerarBytesComecaComBomEUsaUtf8() {
        byte[] bytes = GeradorCsv.gerarBytes(List.of(linha("José", "1", "L", nota("5"))));

        assertThat(bytes).startsWith((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);
        String texto = new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
        assertThat(texto).startsWith("Estudante;Matrícula;").contains("José;1;L;");
    }
}