package br.com.psoft.arena.dtos.llm;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ModeloLlmUpdateDto {
    @NotBlank @Size(max = 255)
    private String nomeModelo;
    @NotBlank @Size(max = 2048)
    private String urlApi;
    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY, description = "Obrigatória e diferente da anterior quando o destino muda")
    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.WRITE_ONLY)
    private String chaveApi;
}
