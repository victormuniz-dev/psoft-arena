package br.com.psoft.arena.dtos.exportacao;

import java.util.Objects;

/**
 * Arquivo de exportação pronto para download.
 *
 * @param nomeArquivo nome sugerido ao navegador, por exemplo {@code resultados-atividade-12.csv}
 * @param conteudo    bytes do arquivo, já codificados em UTF-8
 */
public record ArquivoExportacaoDto(String nomeArquivo, byte[] conteudo) {

    public ArquivoExportacaoDto {
        Objects.requireNonNull(nomeArquivo, "nomeArquivo é obrigatório");
        Objects.requireNonNull(conteudo, "conteudo é obrigatório");
    }

    /**
     * O {@code toString} padrão de um record imprimiria o array de bytes. Como o conteúdo
     * tem dados pessoais dos estudantes, ele é omitido para não vazar em logs.
     */
    @Override
    public String toString() {
        return "ArquivoExportacaoDto[nomeArquivo=" + nomeArquivo
                + ", tamanho=" + conteudo.length + " bytes]";
    }
}