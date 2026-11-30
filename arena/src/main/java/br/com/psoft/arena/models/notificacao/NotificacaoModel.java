package br.com.psoft.arena.models.notificacao;

import java.time.LocalDateTime;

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

        this.estudante = estudante;
        this.submissao = submissao;
        this.status = status;
        this.mensagem = mensagem;
        this.dataHora = dataHora;
    }
}
