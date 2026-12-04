package br.com.psoft.arena.models.notificacao;

import java.time.LocalDateTime;
import java.util.UUID;

import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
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
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "tb_notificacao")
@Getter
@NoArgsConstructor
public class NotificacaoModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "estudante_id", nullable = false)
    private EstudanteModel estudante;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "submissao_id", nullable = false)
    private SubmissaoModel submissao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusSubmissao status;

    @Column(nullable = false, length = 500)
    private String mensagem;

    @Column(name = "data_hora", nullable = false)
    private LocalDateTime dataHora;

    /**
     * Identificador do evento de transição que originou a notificação.
     * A restrição de unicidade garante que o mesmo evento nunca seja
     * notificado duas vezes.
     */
    @Column(name = "evento_id", nullable = false, unique = true, length = 36)
    private String eventoId;

    @Column(name = "versao_submissao", nullable = false)
    private Integer versaoSubmissao;

    public NotificacaoModel(
        EstudanteModel estudante,
        SubmissaoModel submissao,
        String mensagem
    ) {
        this(
            estudante,
            submissao,
            submissao == null ? null : submissao.getStatus(),
            mensagem,
            LocalDateTime.now()
        );
    }

    public NotificacaoModel(
        EstudanteModel estudante,
        SubmissaoModel submissao,
        StatusSubmissao status,
        String mensagem,
        LocalDateTime dataHora
    ) {
        this(
            estudante,
            submissao,
            status,
            mensagem,
            dataHora,
            UUID.randomUUID().toString(),
            submissao == null ? null : submissao.getVersao()
        );
    }

    public NotificacaoModel(
        EstudanteModel estudante,
        SubmissaoModel submissao,
        StatusSubmissao status,
        String mensagem,
        LocalDateTime dataHora,
        String eventoId,
        Integer versaoSubmissao
    ) {
        if (estudante == null || submissao == null) {
            throw new IllegalArgumentException(
                "Estudante e submissão são obrigatórios para a notificação."
            );
        }

        if (status == null) {
            throw new IllegalArgumentException(
                "O status da notificação é obrigatório."
            );
        }

        if (mensagem == null || mensagem.isBlank()) {
            throw new IllegalArgumentException(
                "A mensagem da notificação é obrigatória."
            );
        }

        if (dataHora == null) {
            throw new IllegalArgumentException(
                "A data e hora da notificação é obrigatória."
            );
        }

        if (eventoId == null || eventoId.isBlank()) {
            throw new IllegalArgumentException(
                "O identificador do evento da notificação é obrigatório."
            );
        }

        if (versaoSubmissao == null) {
            throw new IllegalArgumentException(
                "A versão da submissão da notificação é obrigatória."
            );
        }

        this.estudante = estudante;
        this.submissao = submissao;
        this.status = status;
        this.mensagem = mensagem;
        this.dataHora = dataHora;
        this.eventoId = eventoId;
        this.versaoSubmissao = versaoSubmissao;
    }
}
