package br.com.psoft.arena.models.llm;

import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.exception.BusinessRuleException;
import java.util.Objects;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Entidade que representa a configuração de um LLM associada a uma atividade.
 * A chave da API é armazenada apenas em formato criptografado.
 */
@Entity
@org.hibernate.annotations.Check(constraints = """
    (not padrao or (not removida and modelo_id is null)) and
    ((removida and modelo_id is null) or
     (not removida and ((modelo_id is not null and nome_modelo is null and url_api is null and chave_api_criptografada is null) or
       (modelo_id is null and nome_modelo is not null and trim(nome_modelo) <> '' and url_api is not null and
        chave_api_criptografada is not null and trim(chave_api_criptografada) <> ''))))
    """)
@Table(name = "tb_configuracao_llm", uniqueConstraints =
        @jakarta.persistence.UniqueConstraint(columnNames = {"atividade_id", "modelo_id"}))
@Getter
@NoArgsConstructor
public class ConfiguracaoLlmModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nomeModelo;

    @Column(length = 2048)
    private String urlApi;

    @Column(length = 2048)
    private String chaveApiCriptografada;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "modelo_id")
    private ModeloLlmModel modelo;

    // Valor histórico, sem FK: o cadastro pode ser excluído após a desvinculação.
    private Long modeloCadastroId;

    public Long getModeloCadastroId() {
        return modeloCadastroId == null && modelo != null ? modelo.getId() : modeloCadastroId;
    }

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean removida;

    public ConfiguracaoLlmModel(ModeloLlmModel modelo) {
        this.modelo = Objects.requireNonNull(modelo);
        this.modeloCadastroId = Objects.requireNonNull(modelo.getId(), "O modelo precisa estar cadastrado");
    }

    public String getNomeModelo() {
        return modelo == null ? nomeModelo : modelo.getNomeModelo();
    }

    public String getUrlApi() {
        return modelo == null ? urlApi : modelo.getUrlApi();
    }

    @com.fasterxml.jackson.annotation.JsonIgnore
    public String getChaveApiCriptografada() {
        return modelo == null ? chaveApiCriptografada : modelo.getChaveApiCriptografada();
    }

    public void desvincular() {
        if (padrao) {
            throw new BusinessRuleException("O modelo padrão não pode ser removido");
        }
        nomeModelo = getNomeModelo();
        modeloCadastroId = getModeloCadastroId();
        modelo = null;
        removida = true;
    }

    @Column(nullable = false)
    private boolean padrao;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "atividade_id", nullable = false)
    private AtividadeModel atividade;

    /**
     * Constrói uma configuração de LLM já criptografada.
     *
     * @param nomeModelo Nome do modelo.
     * @param urlApi URL da API do modelo.
     * @param chaveApiCriptografada Chave da API já criptografada.
     * @param padrao Indica se esta é a configuração padrão da atividade.
     */
    public ConfiguracaoLlmModel(String nomeModelo, String urlApi,
                                String chaveApiCriptografada, boolean padrao) {
        this.nomeModelo = nomeModelo;
        this.urlApi = urlApi;
        this.chaveApiCriptografada = chaveApiCriptografada;
        this.padrao = padrao;
    }

    /**
     * Associa a configuração à atividade que a possui.
     *
     * @param atividade Atividade à qual a configuração pertence.
     */
    public void associarAtividade(AtividadeModel atividade) {
        Objects.requireNonNull(atividade, "A atividade é obrigatória");
        if (this.atividade != null && this.atividade != atividade) {
            throw new BusinessRuleException("Não é permitido transferir uma configuração entre atividades");
        }
        this.atividade = atividade;
    }
}
