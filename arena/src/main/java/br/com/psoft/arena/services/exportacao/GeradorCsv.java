package br.com.psoft.arena.services.exportacao;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;

import br.com.psoft.arena.dtos.exportacao.ResultadoExportacaoDto;

/**
 * Gera o texto CSV da exportação de resultados (US20). Classe pura, sem acesso a banco.
 *
 * <p>Formato adotado:
 * <ul>
 *   <li>separador {@code ;} e quebra de linha {@code \r\n};</li>
 *   <li>nota com vírgula decimal, sem arredondar (ex.: {@code 8,5}; {@code 10});</li>
 *   <li>última submissão como {@code yyyy-MM-dd HH:mm:ss};</li>
 *   <li>campos de texto que começam com {@code = + - @}, tab ou CR recebem o prefixo {@code '},
 *       para o Excel não interpretá-los como fórmula;</li>
 *   <li>campos com {@code ;}, aspas ou quebra de linha vão entre aspas, com as aspas internas duplicadas.</li>
 * </ul>
 *
 * <p>A ordenação das linhas é responsabilidade de quem chama (o service).
 */
public final class GeradorCsv {

    static final char SEPARADOR = ';';
    static final String QUEBRA_DE_LINHA = "\r\n";
    static final String CABECALHO = String.join(String.valueOf(SEPARADOR),
            "Estudante", "Matrícula", "Atividade", "Quantidade de submissões",
            "Última submissão", "Status", "Nota");
    static final String STATUS_SEM_SUBMISSAO = "Sem submissão";
    static final byte[] BOM_UTF8 = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    private static final DateTimeFormatter FORMATO_DATA =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private GeradorCsv() {
    }

    /** Devolve o texto do CSV (cabeçalho + linhas), sem BOM. */
    public static String gerar(List<ResultadoExportacaoDto> linhas) {
        StringBuilder csv = new StringBuilder(CABECALHO).append(QUEBRA_DE_LINHA);
        for (ResultadoExportacaoDto linha : linhas) {
            csv.append(formatarLinha(linha)).append(QUEBRA_DE_LINHA);
        }
        return csv.toString();
    }

    /** Devolve o CSV em bytes UTF-8, precedido do BOM para o Excel abrir os acentos corretamente. */
    public static byte[] gerarBytes(List<ResultadoExportacaoDto> linhas) {
        byte[] texto = gerar(linhas).getBytes(StandardCharsets.UTF_8);
        byte[] saida = new byte[BOM_UTF8.length + texto.length];
        System.arraycopy(BOM_UTF8, 0, saida, 0, BOM_UTF8.length);
        System.arraycopy(texto, 0, saida, BOM_UTF8.length, texto.length);
        return saida;
    }

    private static String formatarLinha(ResultadoExportacaoDto l) {
        return String.join(String.valueOf(SEPARADOR),
                escapar(neutralizarFormula(l.estudante())),
                escapar(neutralizarFormula(l.matricula())),
                escapar(neutralizarFormula(l.atividade())),
                String.valueOf(l.quantidadeSubmissoes()),
                l.ultimaSubmissao() == null ? "" : FORMATO_DATA.format(l.ultimaSubmissao()),
                l.status() == null ? STATUS_SEM_SUBMISSAO : escapar(l.status().getDescricao()),
                formatarNota(l.nota()));
    }

        private static String formatarNota(BigDecimal nota) {
        if (nota == null) {
            return "";
        }
        return nota.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private static String neutralizarFormula(String texto) {
        if (texto.isEmpty()) {
            return texto;
        }
        return switch (texto.charAt(0)) {
            case '=', '+', '-', '@', '\t', '\r' -> "'" + texto;
            default -> texto;
        };
    }

    private static String escapar(String texto) {
        boolean precisaAspas = texto.indexOf(SEPARADOR) >= 0
                || texto.indexOf('"') >= 0
                || texto.indexOf('\n') >= 0
                || texto.indexOf('\r') >= 0;
        return precisaAspas ? "\"" + texto.replace("\"", "\"\"") + "\"" : texto;
    }
}