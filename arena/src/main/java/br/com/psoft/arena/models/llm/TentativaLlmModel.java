package br.com.psoft.arena.models.llm;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import br.com.psoft.arena.models.resultado_llm.ResultadoLLMModel;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Uma execução na rodada. Nota preenchida indica sucesso; tipoFalha preenchido indica falha. */
@Entity
@org.hibernate.annotations.Check(constraints = """
    (tipo_falha is null and nota is not null and nota between 0 and 10 and
     evidencias is not null and justificativa is not null and trim(evidencias) <> '' and trim(justificativa) <> '')
    or (tipo_falha is not null and nota is null and evidencias is null and justificativa is null)
    """)
@Table(name = "tb_tentativa_llm", uniqueConstraints = @UniqueConstraint(columnNames = {"rodada", "configuracao_id"}))
@Getter
@NoArgsConstructor
public class TentativaLlmModel {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private UUID rodada;
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private SubmissaoModel submissao;
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "configuracao_id")
    private ConfiguracaoLlmModel configuracao;
    @Column(nullable = false)
    private String nomeModelo;
    @Column(length = 2048, updatable = false)
    private String urlApiUtilizada;
    @Column(nullable = false)
    private LocalDateTime dataHora;
    @Enumerated(EnumType.STRING)
    private TipoFalhaLlm tipoFalha;
    @Column(precision = 3, scale = 1)
    private BigDecimal nota;
    @Column(columnDefinition = "TEXT")
    private String evidencias;
    @Column(columnDefinition = "TEXT")
    private String justificativa;

    private TentativaLlmModel(UUID rodada, SubmissaoModel submissao, ConfiguracaoLlmModel configuracao) {
        this.rodada = java.util.Objects.requireNonNull(rodada);
        this.submissao = java.util.Objects.requireNonNull(submissao);
        this.configuracao = java.util.Objects.requireNonNull(configuracao);
        this.nomeModelo = configuracao.getNomeModelo();
        this.urlApiUtilizada = UrlApiLlm.paraConsulta(configuracao.getUrlApi());
        this.dataHora = LocalDateTime.now();
    }

    public static TentativaLlmModel sucesso(UUID rodada, SubmissaoModel submissao, ResultadoLLMModel resultado) {
        var tentativa = new TentativaLlmModel(rodada, submissao, resultado.getLlm());
        tentativa.nota = resultado.getNota();
        tentativa.evidencias = resultado.getEvidencias();
        tentativa.justificativa = resultado.getJustificativa();
        return tentativa;
    }

    public static TentativaLlmModel falha(UUID rodada, SubmissaoModel submissao, ConfiguracaoLlmModel configuracao,
                                         TipoFalhaLlm tipo) {
        var tentativa = new TentativaLlmModel(rodada, submissao, configuracao);
        tentativa.tipoFalha = java.util.Objects.requireNonNull(tipo);
        return tentativa;
    }
}
