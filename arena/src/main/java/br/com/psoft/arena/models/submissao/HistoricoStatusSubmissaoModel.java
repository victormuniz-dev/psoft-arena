package br.com.psoft.arena.models.submissao;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "tb_historico_status_submissao")
@Getter
@NoArgsConstructor
public class HistoricoStatusSubmissaoModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submissao_id", nullable = false)
    private SubmissaoModel submissao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusSubmissao status;

    @Column(name = "data_hora", nullable = false)
    private LocalDateTime dataHora;

    @Column(length = 1000)
    private String observacao;

    /**
     * Identificador estável do evento de transição. É a chave de idempotência
     * usada pelas notificações, independentemente de data/hora ou do estado
     * atual da submissão.
     */
    @Column(name = "evento_id", nullable = false, unique = true, length = 36)
    private String eventoId;

    /**
     * Indica se a transição deve gerar uma notificação persistida para o
     * estudante. Transições internas (submissão, entrada na fila e início do
     * processamento) não são notificadas.
     */
    @Column(nullable = false)
    private boolean notificavel;

    public HistoricoStatusSubmissaoModel(
        SubmissaoModel submissao,
        StatusSubmissao status,
        LocalDateTime dataHora,
        String observacao
    ) {
        this(submissao, status, dataHora, observacao, false);
    }

    public HistoricoStatusSubmissaoModel(
        SubmissaoModel submissao,
        StatusSubmissao status,
        LocalDateTime dataHora,
        String observacao,
        boolean notificavel
    ) {
        this.submissao = submissao;
        this.status = status;
        this.dataHora = dataHora;
        this.observacao = observacao;
        this.eventoId = UUID.randomUUID().toString();
        this.notificavel = notificavel;
    }
}
