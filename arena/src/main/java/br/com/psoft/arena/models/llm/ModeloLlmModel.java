package br.com.psoft.arena.models.llm;

import br.com.psoft.arena.models.professor.ProfessorModel;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "tb_modelo_llm")
@Getter
@NoArgsConstructor
public class ModeloLlmModel {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private ProfessorModel professor;
    @Column(nullable = false)
    private String nomeModelo;
    @Column(nullable = false, length = 2048)
    private String urlApi;
    @Column(nullable = false, length = 2048)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private String chaveApiCriptografada;

    public ModeloLlmModel(ProfessorModel professor, String nome, String url, String chaveCriptografada) {
        this.professor = java.util.Objects.requireNonNull(professor, "O professor é obrigatório");
        atualizar(nome, url, chaveCriptografada);
    }

    public void atualizar(String nome, String url, String novaChaveCriptografada) {
        if (nome == null || nome.isBlank() || nome.trim().length() > 255) {
            throw new IllegalArgumentException("Nome de modelo inválido");
        }
        String destino = UrlApiLlm.validar(url).toString();
        if (destino.length() > 2048 || (novaChaveCriptografada == null && chaveApiCriptografada == null)
                || (novaChaveCriptografada != null && (novaChaveCriptografada.isBlank() || novaChaveCriptografada.length() > 2048))) {
            throw new IllegalArgumentException("Configuração de modelo inválida");
        }
        if (urlApi != null && !UrlApiLlm.mesmoDestino(urlApi, destino)
                && (novaChaveCriptografada == null || novaChaveCriptografada.equals(chaveApiCriptografada))) {
            throw new IllegalArgumentException("Alterar o destino da API exige uma chave diferente");
        }
        this.nomeModelo = nome.trim();
        this.urlApi = destino;
        if (novaChaveCriptografada != null) {
            this.chaveApiCriptografada = novaChaveCriptografada;
        }
    }
}
