package br.com.psoft.arena.controllers.ranking;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.avaliacao.NotaFinal;
import br.com.psoft.arena.models.estrategia.EstrategiaAvaliacaoModel;
import br.com.psoft.arena.models.estrategia.TipoEstrategia;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.problema.ProblemaModel;
import br.com.psoft.arena.models.professor.ProfessorModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.estrategia.EstrategiaAvaliacaoRepository;
import br.com.psoft.arena.repositories.estudante.EstudanteRepository;
import br.com.psoft.arena.repositories.notificacao.NotificacaoRepository;
import br.com.psoft.arena.repositories.problema.ProblemaRepository;
import br.com.psoft.arena.repositories.professor.ProfessorRepository;
import br.com.psoft.arena.repositories.submissao.HistoricoStatusSubmissaoRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Ranking (US17) - integração")
class RankingIntegracaoTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ProfessorRepository professorRepository;
    @Autowired private EstudanteRepository estudanteRepository;
    @Autowired private TurmaRepository turmaRepository;
    @Autowired private AtividadeRepository atividadeRepository;
    @Autowired private ProblemaRepository problemaRepository;
    @Autowired private EstrategiaAvaliacaoRepository estrategiaRepository;
    @Autowired private SubmissaoRepository submissaoRepository;
    @Autowired private HistoricoStatusSubmissaoRepository historicoRepository;
    @Autowired private AvaliacaoRepository avaliacaoRepository;
    @Autowired private NotificacaoRepository notificacaoRepository;

    private ProfessorModel professor;
    private EstudanteModel ana;
    private EstudanteModel bruno;
    private EstudanteModel carla;
    private EstudanteModel fora;
    private TurmaModel turma;
    private AtividadeModel atividade1;
    private AtividadeModel atividade2;
    private ProblemaModel problema;
    private EstrategiaAvaliacaoModel estrategia;

    @BeforeEach
    void setUp() {
        limparDados();
        professor = professorRepository.save(new ProfessorModel("Prof Ranking"));
        ana = estudanteRepository.save(new EstudanteModel("Ana", "R-A-" + System.nanoTime(), "ana.rank@arena.psoft.ufcg.edu.br"));
        bruno = estudanteRepository.save(new EstudanteModel("Bruno", "R-B-" + System.nanoTime(), "bruno.rank@arena.psoft.ufcg.edu.br"));
        carla = estudanteRepository.save(new EstudanteModel("Carla", "R-C-" + System.nanoTime(), "carla.rank@arena.psoft.ufcg.edu.br"));
        fora = estudanteRepository.save(new EstudanteModel("Fora", "R-F-" + System.nanoTime(), "fora.rank@arena.psoft.ufcg.edu.br"));

        turma = new TurmaModel("Turma Ranking", "PSOFT-R-" + System.nanoTime(), "2026.1", professor);
        turma.adicionarEstudante(ana);
        turma.adicionarEstudante(bruno);
        turma.adicionarEstudante(carla);
        turma = turmaRepository.save(turma);

        problema = problemaRepository.save(new ProblemaModel("Problema R", "Desc", List.of("RF1"), List.of("RP1")));
        estrategia = estrategiaRepository.save(EstrategiaAvaliacaoModel.builder()
            .nome("Estratégia R").tipo(TipoEstrategia.CODE_SMELL).descricao("d").promptAvaliacao("p").build());

        atividade1 = novaAtividade("Atividade 1");
        atividade2 = novaAtividade("Atividade 2");
    }

    @AfterEach
    void tearDown() {
        limparDados();
    }

    @Test
    @DisplayName("ranking de atividade inclui todos os participantes e usa apenas a última submissão concluída")
    void rankingAtividadeIncluiTodosEUltimaConcluida() throws Exception {
        SubmissaoModel anaV1 = novaSubmissao(ana, atividade1, 1, StatusSubmissao.CONCLUIDA);
        novaSubmissao(ana, atividade1, 2, StatusSubmissao.FALHA);
        avaliacaoRepository.save(new AvaliacaoModel(anaV1, new NotaFinal(new BigDecimal("4.0"), "E", "J")));

        SubmissaoModel brunoV1 = novaSubmissao(bruno, atividade1, 1, StatusSubmissao.CONCLUIDA);
        avaliacaoRepository.save(new AvaliacaoModel(brunoV1, new NotaFinal(new BigDecimal("8.0"), "E", "J")));

        mockMvc.perform(get("/atividades/{id}/ranking", atividade1.getId())
                .param("usuarioId", String.valueOf(professor.getId()))
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tipo").value("ATIVIDADE"))
            .andExpect(jsonPath("$.classificacao.length()").value(3))
            .andExpect(jsonPath("$.classificacao[0].estudanteNome").value("Bruno"))
            .andExpect(jsonPath("$.classificacao[0].posicao").value(1))
            .andExpect(jsonPath("$.classificacao[0].pontuacao").value(8.0))
            .andExpect(jsonPath("$.classificacao[1].estudanteNome").value("Ana"))
            .andExpect(jsonPath("$.classificacao[1].posicao").value(2))
            .andExpect(jsonPath("$.classificacao[1].pontuacao").value(0.0))
            .andExpect(jsonPath("$.classificacao[2].estudanteNome").value("Carla"))
            .andExpect(jsonPath("$.classificacao[2].posicao").value(2))
            .andExpect(jsonPath("$.classificacao[2].pontuacao").value(0.0));
    }

    @Test
    @DisplayName("ranking de turma soma notas das últimas submissões concluídas e inclui matriculados sem submissão")
    void rankingTurmaSomaUltimasConcluidas() throws Exception {
        SubmissaoModel anaA1 = novaSubmissao(ana, atividade1, 1, StatusSubmissao.CONCLUIDA);
        SubmissaoModel anaA2 = novaSubmissao(ana, atividade2, 1, StatusSubmissao.CONCLUIDA);
        avaliacaoRepository.save(new AvaliacaoModel(anaA1, new NotaFinal(new BigDecimal("7.0"), "E", "J")));
        avaliacaoRepository.save(new AvaliacaoModel(anaA2, new NotaFinal(new BigDecimal("8.0"), "E", "J")));

        SubmissaoModel brunoA1 = novaSubmissao(bruno, atividade1, 1, StatusSubmissao.CONCLUIDA);
        avaliacaoRepository.save(new AvaliacaoModel(brunoA1, new NotaFinal(new BigDecimal("9.5"), "E", "J")));

        mockMvc.perform(get("/turmas/{id}/ranking", turma.getId())
                .param("usuarioId", String.valueOf(ana.getId()))
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tipo").value("TURMA"))
            .andExpect(jsonPath("$.classificacao.length()").value(3))
            .andExpect(jsonPath("$.classificacao[0].estudanteNome").value("Ana"))
            .andExpect(jsonPath("$.classificacao[0].pontuacao").value(15.0))
            .andExpect(jsonPath("$.classificacao[1].estudanteNome").value("Bruno"))
            .andExpect(jsonPath("$.classificacao[1].pontuacao").value(9.5))
            .andExpect(jsonPath("$.classificacao[2].estudanteNome").value("Carla"))
            .andExpect(jsonPath("$.classificacao[2].pontuacao").value(0.0));
    }

    @Test
    @DisplayName("usuário sem vínculo recebe 403 e recurso inexistente recebe 404")
    void acessoNegadoENaoEncontrado() throws Exception {
        mockMvc.perform(get("/turmas/{id}/ranking", turma.getId())
                .param("usuarioId", String.valueOf(fora.getId()))
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/atividades/{id}/ranking", 999999L)
                .param("usuarioId", String.valueOf(professor.getId()))
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNotFound());
    }

    private AtividadeModel novaAtividade(String titulo) {
        AtividadeModel atividade = new AtividadeModel(titulo, "Descrição " + titulo, LocalDateTime.now().plusDays(7));
        atividade.setTurma(turma);
        atividade.definirProblema(problema);
        atividade.definirEstrategia(estrategia);
        return atividadeRepository.save(atividade);
    }

    private SubmissaoModel novaSubmissao(EstudanteModel estudante, AtividadeModel atividade, int versao, StatusSubmissao statusFinal) {
        SubmissaoModel submissao = new SubmissaoModel(estudante, atividade.getId(), "public class Solucao { }", versao);
        submissao.encaminharParaFila();
        if (statusFinal == StatusSubmissao.EM_FILA) {
            return submissaoRepository.save(submissao);
        }
        submissao.iniciarProcessamento();
        if (statusFinal == StatusSubmissao.CONCLUIDA) {
            submissao.concluir();
        } else if (statusFinal == StatusSubmissao.FALHA) {
            submissao.falhar("Falha simulada");
        } else if (statusFinal == StatusSubmissao.PROCESSANDO) {
            // already processing
        }
        return submissaoRepository.save(submissao);
    }

    private void limparDados() {
        notificacaoRepository.deleteAllInBatch();
        historicoRepository.deleteAllInBatch();
        avaliacaoRepository.deleteAllInBatch();
        submissaoRepository.deleteAllInBatch();
        atividadeRepository.deleteAllInBatch();
        turmaRepository.deleteAllInBatch();
        estrategiaRepository.deleteAllInBatch();
        problemaRepository.deleteAllInBatch();
        estudanteRepository.deleteAllInBatch();
        professorRepository.deleteAllInBatch();
    }
}
