package br.com.psoft.arena.repositories.submissao;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;

@DataJpaTest
@DisplayName("SubmissaoRepository - exportação US20")
class SubmissaoRepositoryExportacaoTest {

    @Autowired
    private SubmissaoRepository submissaoRepository;

    @Autowired
    private TestEntityManager em;

    @Test
    @DisplayName("findResumosParaExportacao retorna submissões em lote ordenadas por atividade, estudante e versão desc sem carregar código-fonte")
    void findResumosParaExportacaoOrdenaEAgrupa() {
        EstudanteModel ana = em.persist(new EstudanteModel("Ana", "MAT-A-" + System.nanoTime(), "ana.export@arena.psoft.ufcg.edu.br"));
        EstudanteModel bruno = em.persist(new EstudanteModel("Bruno", "MAT-B-" + System.nanoTime(), "bruno.export@arena.psoft.ufcg.edu.br"));

        // atividade 100: ana v1,v2 ; bruno v1
        persistirSubmissao(ana, 100L, 1, StatusSubmissao.CONCLUIDA);
        persistirSubmissao(ana, 100L, 2, StatusSubmissao.FALHA);
        persistirSubmissao(bruno, 100L, 1, StatusSubmissao.EM_FILA);

        // atividade 200: ana v1
        persistirSubmissao(ana, 200L, 1, StatusSubmissao.PROCESSANDO);

        em.flush();
        em.clear();

        List<SubmissaoExportacaoProjection> resumos = submissaoRepository.findResumosParaExportacao(List.of(100L, 200L));

        assertThat(resumos).hasSize(4);
        // atividade 100 vem antes da 200
        assertThat(resumos).extracting(SubmissaoExportacaoProjection::getAtividadeId)
            .containsExactly(100L, 100L, 100L, 200L);
        // dentro da atividade 100: agrupado por estudante, versão desc
        assertThat(resumos.get(0).getEstudanteId()).isEqualTo(resumos.get(1).getEstudanteId());
        assertThat(resumos.get(0).getVersao()).isEqualTo(2);
        assertThat(resumos.get(0).getStatus()).isEqualTo(StatusSubmissao.FALHA);
        assertThat(resumos.get(1).getVersao()).isEqualTo(1);
        // terceiro é o outro estudante da atividade 100
        assertThat(resumos.get(2).getEstudanteId()).isNotEqualTo(resumos.get(0).getEstudanteId());
        assertThat(resumos.get(2).getVersao()).isEqualTo(1);
        // último é da atividade 200
        assertThat(resumos.get(3).getEstudanteId()).isEqualTo(ana.getId());
        assertThat(resumos.get(3).getVersao()).isEqualTo(1);
        // projeção não expõe codigoFonte (apenas campos do resumo)
        assertThat(resumos.get(0).getId()).isNotNull();
        assertThat(resumos.get(0).getDataHoraSubmissao()).isNotNull();
    }

    @Test
    @DisplayName("findResumosParaExportacao ignora atividades não solicitadas")
    void ignoraAtividadesNaoSolicitadas() {
        EstudanteModel ana = em.persist(new EstudanteModel("Ana2", "MAT-C-" + System.nanoTime(), "ana2.export@arena.psoft.ufcg.edu.br"));
        persistirSubmissao(ana, 300L, 1, StatusSubmissao.CONCLUIDA);
        persistirSubmissao(ana, 400L, 1, StatusSubmissao.CONCLUIDA);
        em.flush();
        em.clear();

        List<SubmissaoExportacaoProjection> resumos = submissaoRepository.findResumosParaExportacao(List.of(300L));

        assertThat(resumos).hasSize(1);
        assertThat(resumos.get(0).getAtividadeId()).isEqualTo(300L);
    }

    private SubmissaoModel persistirSubmissao(EstudanteModel estudante, Long atividadeId, int versao, StatusSubmissao statusFinal) {
        SubmissaoModel submissao = new SubmissaoModel(estudante, atividadeId, "public class S {}", versao);
        submissao.encaminharParaFila();
        if (statusFinal != StatusSubmissao.EM_FILA) {
            submissao.iniciarProcessamento();
            if (statusFinal == StatusSubmissao.CONCLUIDA) {
                submissao.concluir();
            } else if (statusFinal == StatusSubmissao.FALHA) {
                submissao.falhar("falha");
            }
            // PROCESSANDO: fica em processamento
        }
        return em.persist(submissao);
    }
}
