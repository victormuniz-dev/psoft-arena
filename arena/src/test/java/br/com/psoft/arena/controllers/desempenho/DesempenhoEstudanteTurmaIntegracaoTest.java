package br.com.psoft.arena.controllers.desempenho;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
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

/**
 * Testes de integração da US16 com H2 em memória e o contexto HTTP completo.
 *
 * <p>Cobrem o fluxo de leitura do endpoint, a agregação por atividade, a
 * atualização pela maior versão, a regra de nota somente para submissão
 * concluída e avaliada, os indicadores gerais e o isolamento por estudante.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Desempenho do estudante na turma (US16) - integração")
class DesempenhoEstudanteTurmaIntegracaoTest {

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

    private EstudanteModel ana;
    private EstudanteModel bruno;
    private EstudanteModel foraDaTurma;
    private TurmaModel turma;
    private TurmaModel turmaVazia;

    private AtividadeModel avaliadaOito;
    private AtividadeModel emFila;
    private AtividadeModel avaliadaSeis;
    private AtividadeModel semSubmissoes;
    private AtividadeModel concluidaSemAvaliacao;
    private AtividadeModel falhaComAvaliacao;
    private AtividadeModel processandoComAvaliacao;
    private ProblemaModel problema;
    private EstrategiaAvaliacaoModel estrategia;

    @BeforeEach
    void setUp() {
        limparDados();

        ProfessorModel professor = professorRepository.save(new ProfessorModel("Prof. US16"));
        ana = estudanteRepository.save(
                new EstudanteModel("Ana US16", "US16-A-" + System.nanoTime(), "ana.us16@arena.psoft.ufcg.edu.br"));
        bruno = estudanteRepository.save(
                new EstudanteModel("Bruno US16", "US16-B-" + System.nanoTime(), "bruno.us16@arena.psoft.ufcg.edu.br"));
        foraDaTurma = estudanteRepository.save(
                new EstudanteModel("Fora US16", "US16-C-" + System.nanoTime(), "fora.us16@arena.psoft.ufcg.edu.br"));

        turma = new TurmaModel("Turma US16", "PSOFT-US16-" + System.nanoTime(), "2026.1", professor);
        turma.adicionarEstudante(ana);
        turma.adicionarEstudante(bruno);
        turma = turmaRepository.save(turma);

        turmaVazia = new TurmaModel("Turma vazia US16", "PSOFT-US16-VAZIA-" + System.nanoTime(), "2026.1", professor);
        turmaVazia.adicionarEstudante(ana);
        turmaVazia = turmaRepository.save(turmaVazia);

        problema = problemaRepository.save(new ProblemaModel(
                "Problema US16", "Descrição do problema",
                java.util.List.of("RF1"), java.util.List.of("RP1")));
        estrategia = estrategiaRepository.save(
                EstrategiaAvaliacaoModel.builder()
                        .nome("Avaliação US16")
                        .tipo(TipoEstrategia.CODE_SMELL)
                        .descricao("Descrição da estratégia")
                        .promptAvaliacao("Prompt de avaliação")
                        .build());

        avaliadaOito = novaAtividade("Avaliada com 8", problema, estrategia, true);
        emFila = novaAtividade("Em fila", problema, estrategia, false);
        avaliadaSeis = novaAtividade("Avaliada com 6", problema, estrategia, true);
        semSubmissoes = novaAtividade("Sem submissões", problema, estrategia, false);
        concluidaSemAvaliacao = novaAtividade("Concluída sem avaliação", problema, estrategia, true);
        falhaComAvaliacao = novaAtividade("Falha com avaliação", problema, estrategia, false);
        processandoComAvaliacao = novaAtividade("Processando com avaliação", problema, estrategia, false);

        SubmissaoModel anaFalhaV1 = novaSubmissao(ana, avaliadaOito, 1, StatusSubmissao.FALHA);
        SubmissaoModel anaConcluidaV2 = novaSubmissao(ana, avaliadaOito, 2, StatusSubmissao.CONCLUIDA);
        novaSubmissao(ana, emFila, 1, StatusSubmissao.EM_FILA);
        SubmissaoModel anaConcluidaSeis = novaSubmissao(ana, avaliadaSeis, 1, StatusSubmissao.CONCLUIDA);
        novaSubmissao(ana, concluidaSemAvaliacao, 1, StatusSubmissao.CONCLUIDA);
        SubmissaoModel anaFalha = novaSubmissao(ana, falhaComAvaliacao, 1, StatusSubmissao.FALHA);
        SubmissaoModel anaProcessando = novaSubmissao(ana, processandoComAvaliacao, 1, StatusSubmissao.PROCESSANDO);

        // Bruno compartilha a turma e a atividade avaliadaOito, mas não pode
        // interferir nos números da Ana.
        SubmissaoModel brunoConcluida = novaSubmissao(bruno, avaliadaOito, 1, StatusSubmissao.CONCLUIDA);

        avaliacaoRepository.save(new AvaliacaoModel(
                anaFalhaV1, new NotaFinal(new BigDecimal("4.0"), "Evidências", "Justificativa")));
        avaliacaoRepository.save(new AvaliacaoModel(
                anaConcluidaV2, new NotaFinal(new BigDecimal("8.0"), "Evidências", "Justificativa")));
        avaliacaoRepository.save(new AvaliacaoModel(
                anaConcluidaSeis, new NotaFinal(new BigDecimal("6.0"), "Evidências", "Justificativa")));
        // Avaliações persistidas para estados que não devem expor nota.
        avaliacaoRepository.save(new AvaliacaoModel(
                anaFalha, new NotaFinal(new BigDecimal("9.0"), "Evidências", "Justificativa")));
        avaliacaoRepository.save(new AvaliacaoModel(
                anaProcessando, new NotaFinal(new BigDecimal("9.5"), "Evidências", "Justificativa")));
        avaliacaoRepository.save(new AvaliacaoModel(
                brunoConcluida, new NotaFinal(new BigDecimal("10.0"), "Evidências", "Justificativa")));
    }

    @AfterEach
    void tearDown() {
        limparDados();
    }

    @Test
    @DisplayName("retorna identificação, situação por atividade e indicadores gerais")
    void retornaDesempenhoCompleto() throws Exception {
        mockMvc.perform(get(rota(ana, turma)).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.turmaId").value(turma.getId()))
                .andExpect(jsonPath("$.nomeTurma").value("Turma US16"))
                .andExpect(jsonPath("$.estudanteId").value(ana.getId()))
                .andExpect(jsonPath("$.nomeEstudante").value("Ana US16"))
                .andExpect(jsonPath("$.atividades.length()").value(7))
                .andExpect(jsonPath("$.atividades[0].atividadeId").value(avaliadaOito.getId()))
                .andExpect(jsonPath("$.atividades[0].titulo").value("Avaliada com 8"))
                .andExpect(jsonPath("$.atividades[0].statusAtividade").value("CONCLUIDA"))
                .andExpect(jsonPath("$.atividades[0].quantidadeSubmissoes").value(2))
                .andExpect(jsonPath("$.atividades[0].ultimaSubmissaoVersao").value(2))
                .andExpect(jsonPath("$.atividades[0].ultimaSubmissaoStatus").value("CONCLUIDA"))
                .andExpect(jsonPath("$.atividades[0].nota").value(8.0))
                .andExpect(jsonPath("$.indicadores.mediaNotas").value(7.0))
                .andExpect(jsonPath("$.indicadores.maiorNota").value(8.0))
                .andExpect(jsonPath("$.indicadores.menorNota").value(6.0))
                .andExpect(jsonPath("$.indicadores.atividadesAvaliadas").value(2));
    }

    @Test
    @DisplayName("não expõe nota de submissões em fila, processando ou em falha")
    void naoExpoeNotaDeSubmissoesNaoConcluidas() throws Exception {
        mockMvc.perform(get(rota(ana, turma)).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atividades[1].ultimaSubmissaoStatus").value("EM_FILA"))
                .andExpect(jsonPath("$.atividades[1].nota").value(nullValue()))
                .andExpect(jsonPath("$.atividades[5].ultimaSubmissaoStatus").value("FALHA"))
                .andExpect(jsonPath("$.atividades[5].nota").value(nullValue()))
                .andExpect(jsonPath("$.atividades[6].ultimaSubmissaoStatus").value("PROCESSANDO"))
                .andExpect(jsonPath("$.atividades[6].nota").value(nullValue()));
    }

    @Test
    @DisplayName("não transforma submissão concluída sem avaliação em nota zero")
    void naoTransformaAvaliacaoAusenteEmZero() throws Exception {
        mockMvc.perform(get(rota(ana, turma)).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atividades[4].ultimaSubmissaoStatus").value("CONCLUIDA"))
                .andExpect(jsonPath("$.atividades[4].nota").value(nullValue()))
                .andExpect(jsonPath("$.indicadores.atividadesAvaliadas").value(2));
    }

    @Test
    @DisplayName("atividade sem submissões aparece com contagem zero e campos nulos")
    void atividadeSemSubmissoes() throws Exception {
        mockMvc.perform(get(rota(ana, turma)).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atividades[3].atividadeId").value(semSubmissoes.getId()))
                .andExpect(jsonPath("$.atividades[3].quantidadeSubmissoes").value(0))
                .andExpect(jsonPath("$.atividades[3].ultimaSubmissaoId").value(nullValue()))
                .andExpect(jsonPath("$.atividades[3].nota").value(nullValue()));
    }

    @Test
    @DisplayName("isola os dados: cada estudante vê apenas as próprias submissões e notas")
    void isolaDadosEntreEstudantes() throws Exception {
        mockMvc.perform(get(rota(bruno, turma)).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estudanteId").value(bruno.getId()))
                .andExpect(jsonPath("$.atividades[0].atividadeId").value(avaliadaOito.getId()))
                .andExpect(jsonPath("$.atividades[0].quantidadeSubmissoes").value(1))
                .andExpect(jsonPath("$.atividades[0].nota").value(10.0))
                .andExpect(jsonPath("$.atividades[1].quantidadeSubmissoes").value(0))
                .andExpect(jsonPath("$.indicadores.mediaNotas").value(10.0))
                .andExpect(jsonPath("$.indicadores.atividadesAvaliadas").value(1));
    }

    @Test
    @DisplayName("turma sem atividades retorna lista vazia e indicadores nulos")
    void turmaSemAtividades() throws Exception {
        mockMvc.perform(get(rota(ana, turmaVazia)).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atividades.length()").value(0))
                .andExpect(jsonPath("$.indicadores.mediaNotas").value(nullValue()))
                .andExpect(jsonPath("$.indicadores.maiorNota").value(nullValue()))
                .andExpect(jsonPath("$.indicadores.menorNota").value(nullValue()))
                .andExpect(jsonPath("$.indicadores.atividadesAvaliadas").value(0));
    }

    @Test
    @DisplayName("estudante inexistente retorna 404")
    void estudanteInexistenteRetorna404() throws Exception {
        mockMvc.perform(get("/api/estudante/{estudanteId}/turma/{turmaId}/desempenho", 999_999L, turma.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("turma inexistente retorna 404")
    void turmaInexistenteRetorna404() throws Exception {
        mockMvc.perform(get("/api/estudante/{estudanteId}/turma/{turmaId}/desempenho", ana.getId(), 999_999L))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("estudante que não pertence à turma retorna 422")
    void estudanteForaDaTurmaRetorna422() throws Exception {
        mockMvc.perform(get(rota(foraDaTurma, turma)))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("versão 2 não concluída suprime a nota 9,0 da versão 1 concluída")
    void versaoNaoConcluidaSuprimeNotaDaVersaoAnterior() throws Exception {
        List<AtividadeModel> atividades = new ArrayList<>();
        StatusSubmissao[] statusNovos = {
                StatusSubmissao.FALHA,
                StatusSubmissao.EM_FILA,
                StatusSubmissao.PROCESSANDO
        };

        for (StatusSubmissao statusNovo : statusNovos) {
            AtividadeModel atividade = novaAtividade(
                    turmaVazia, "Supressão " + statusNovo, problema, estrategia, true);
            SubmissaoModel versao1 = novaSubmissao(ana, atividade, 1, StatusSubmissao.CONCLUIDA);
            avaliacaoRepository.save(new AvaliacaoModel(
                    versao1, new NotaFinal(new BigDecimal("9.0"), "Evidências", "Justificativa")));
            novaSubmissao(ana, atividade, 2, statusNovo);
            atividades.add(atividade);
        }

        mockMvc.perform(get(rota(ana, turmaVazia)).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atividades.length()").value(3))
                .andExpect(jsonPath("$.atividades[0].atividadeId").value(atividades.get(0).getId()))
                .andExpect(jsonPath("$.atividades[0].quantidadeSubmissoes").value(2))
                .andExpect(jsonPath("$.atividades[0].ultimaSubmissaoVersao").value(2))
                .andExpect(jsonPath("$.atividades[0].ultimaSubmissaoStatus").value("FALHA"))
                .andExpect(jsonPath("$.atividades[0].nota").value(nullValue()))
                .andExpect(jsonPath("$.atividades[1].atividadeId").value(atividades.get(1).getId()))
                .andExpect(jsonPath("$.atividades[1].quantidadeSubmissoes").value(2))
                .andExpect(jsonPath("$.atividades[1].ultimaSubmissaoVersao").value(2))
                .andExpect(jsonPath("$.atividades[1].ultimaSubmissaoStatus").value("EM_FILA"))
                .andExpect(jsonPath("$.atividades[1].nota").value(nullValue()))
                .andExpect(jsonPath("$.atividades[2].atividadeId").value(atividades.get(2).getId()))
                .andExpect(jsonPath("$.atividades[2].quantidadeSubmissoes").value(2))
                .andExpect(jsonPath("$.atividades[2].ultimaSubmissaoVersao").value(2))
                .andExpect(jsonPath("$.atividades[2].ultimaSubmissaoStatus").value("PROCESSANDO"))
                .andExpect(jsonPath("$.atividades[2].nota").value(nullValue()))
                .andExpect(jsonPath("$.indicadores.mediaNotas").value(nullValue()))
                .andExpect(jsonPath("$.indicadores.maiorNota").value(nullValue()))
                .andExpect(jsonPath("$.indicadores.menorNota").value(nullValue()))
                .andExpect(jsonPath("$.indicadores.atividadesAvaliadas").value(0));
    }

    @Test
    @DisplayName("nota zero é válida e aparece como 0,00 nos indicadores")
    void notaZeroEhValida() throws Exception {
        AtividadeModel atividade = novaAtividade(
                turmaVazia, "Avaliada com zero", problema, estrategia, true);
        SubmissaoModel submissao = novaSubmissao(ana, atividade, 1, StatusSubmissao.CONCLUIDA);
        avaliacaoRepository.save(new AvaliacaoModel(
                submissao, new NotaFinal(new BigDecimal("0.0"), "Evidências", "Justificativa")));

        mockMvc.perform(get(rota(ana, turmaVazia)).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atividades[0].nota").value(0.0))
                .andExpect(jsonPath("$.indicadores.mediaNotas").value(0.0))
                .andExpect(jsonPath("$.indicadores.maiorNota").value(0.0))
                .andExpect(jsonPath("$.indicadores.menorNota").value(0.0))
                .andExpect(jsonPath("$.indicadores.atividadesAvaliadas").value(1))
                .andExpect(content().string(containsString("\"nota\":0.00")));
    }

    @Test
    @DisplayName("nota individual é serializada com duas casas decimais (8.50)")
    void notaIndividualComDuasCasasNoJson() throws Exception {
        AtividadeModel atividade = novaAtividade(
                turmaVazia, "Avaliada com 8,5", problema, estrategia, true);
        SubmissaoModel submissao = novaSubmissao(ana, atividade, 1, StatusSubmissao.CONCLUIDA);
        avaliacaoRepository.save(new AvaliacaoModel(
                submissao, new NotaFinal(new BigDecimal("8.5"), "Evidências", "Justificativa")));

        mockMvc.perform(get(rota(ana, turmaVazia)).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atividades[0].nota").value(8.5))
                .andExpect(jsonPath("$.indicadores.mediaNotas").value(8.5))
                .andExpect(content().string(containsString("\"nota\":8.50")));
    }

    private String rota(EstudanteModel estudante, TurmaModel turma) {
        return "/api/estudante/" + estudante.getId() + "/turma/" + turma.getId() + "/desempenho";
    }

    private AtividadeModel novaAtividade(
            String titulo, ProblemaModel problema, EstrategiaAvaliacaoModel estrategia, boolean concluida) {
        return novaAtividade(turma, titulo, problema, estrategia, concluida);
    }

    private AtividadeModel novaAtividade(
            TurmaModel turmaDestino,
            String titulo,
            ProblemaModel problema,
            EstrategiaAvaliacaoModel estrategia,
            boolean concluida) {
        AtividadeModel atividade = new AtividadeModel(
                titulo, "Descrição da atividade", LocalDateTime.now().plusDays(7));
        atividade.setTurma(turmaDestino);
        atividade.definirProblema(problema);
        atividade.definirEstrategia(estrategia);
        if (concluida) {
            atividade.encerrar();
        }
        return atividadeRepository.save(atividade);
    }

    private SubmissaoModel novaSubmissao(
            EstudanteModel estudante, AtividadeModel atividade, int versao, StatusSubmissao statusFinal) {
        SubmissaoModel submissao = new SubmissaoModel(
                estudante, atividade.getId(), "public class Solucao { }", versao);
        submissao.encaminharParaFila();
        if (statusFinal == StatusSubmissao.EM_FILA) {
            return submissaoRepository.save(submissao);
        }

        submissao.iniciarProcessamento();
        if (statusFinal == StatusSubmissao.CONCLUIDA) {
            submissao.concluir();
        } else if (statusFinal == StatusSubmissao.FALHA) {
            submissao.falhar("Falha simulada da US16");
        }

        return submissaoRepository.save(submissao);
    }

    private void limparDados() {
        notificacaoRepository.deleteAll();
        avaliacaoRepository.deleteAll();
        historicoRepository.deleteAll();
        submissaoRepository.deleteAll();
        atividadeRepository.deleteAll();
        turmaRepository.deleteAll();
        problemaRepository.deleteAll();
        estrategiaRepository.deleteAll();
        estudanteRepository.deleteAll();
        professorRepository.deleteAll();
    }
}
