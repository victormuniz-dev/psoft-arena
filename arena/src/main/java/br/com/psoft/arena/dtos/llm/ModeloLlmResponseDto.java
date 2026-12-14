package br.com.psoft.arena.dtos.llm;

import br.com.psoft.arena.models.llm.ModeloLlmModel;

public record ModeloLlmResponseDto(Long id, String nomeModelo, String urlApi, boolean chaveConfigurada) {
    public static ModeloLlmResponseDto de(ModeloLlmModel modelo) {
        return new ModeloLlmResponseDto(modelo.getId(), modelo.getNomeModelo(),
                br.com.psoft.arena.models.llm.UrlApiLlm.paraConsulta(modelo.getUrlApi()), true);
    }
}
