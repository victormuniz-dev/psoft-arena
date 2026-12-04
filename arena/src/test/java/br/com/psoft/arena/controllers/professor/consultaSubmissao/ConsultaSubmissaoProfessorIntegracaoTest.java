package br.com.psoft.arena.controllers.professor.consultaSubmissao;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
import br.com.psoft.arena.repositories.problema.ProblemaRepository;
import br.com.psoft.arena.repositories.professor.ProfessorRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;

@SpringBootTest
@AutoConfigureMockMvc
class ConsultaSubmissaoProfessorIntegracaoTest {

    @Autowired
    private MockMvc mockMvc;


    @Autowired
    private ProfessorRepository professorRepository;

    @Autowired
    private EstudanteRepository estudanteRepository;

    @Autowired
    private TurmaRepository turmaRepository;

    @Autowired
    private AtividadeRepository atividadeRepository;

    @Autowired
    private ProblemaRepository problemaRepository;

    @Autowired
    private EstrategiaAvaliacaoRepository estrategiaRepository;

    @Autowired
    private SubmissaoRepository submissaoRepository;

    @Autowired
    private AvaliacaoRepository avaliacaoRepository;

    private ProfessorModel responsavel;
    private ProfessorModel outroProfessor;
    private EstudanteModel carlos;
    private EstudanteModel maria;
    private String matriculaCarlos;
    private AtividadeModel atividade;
    private SubmissaoModel concluida;
    private SubmissaoModel processando;

    @BeforeEach
    void setUp() {
        limparDependenciasDaAtividade();
        responsavel = professorRepository.save(new ProfessorModel("Prof. Responsável"));
        outroProfessor = professorRepository.save(new ProfessorModel("Prof. Outro"));

        matriculaCarlos = "US14-" + System.nanoTime();
        carlos = estudanteRepository.save(
            new EstudanteModel("Estudante US14", matriculaCarlos, matriculaCarlos + "@arena.psoft.ufcg.edu.br")
        );
        maria = estudanteRepository.save(
            new EstudanteModel("Estudante US14 B", matriculaCarlos + "-B", matriculaCarlos + ".b@arena.psoft.ufcg.edu.br")
        );

        TurmaModel turma = turmaRepository.save(
            new TurmaModel("Projeto de Software", "PSOFT-US14", "2026.1", responsavel)
        );

        ProblemaModel problema = problemaRepository.save(new ProblemaModel(
            "Problema US14",
            "Descrição do problema",
            java.util.List.of("RF1"),
            java.util.List.of("RP1")
        ));

        EstrategiaAvaliacaoModel estrategia = estrategiaRepository.save(
            EstrategiaAvaliacaoModel.builder()
                .nome("Avaliação por LLM")
                .tipo(TipoEstrategia.CODE_SMELL)
                .descricao("Descrição da estratégia")
                .promptAvaliacao("Prompt de avaliação")
                .build()
        );

        atividade = new AtividadeModel(
            "Refatoração de módulo",
            "Descrição da atividade",
            LocalDateTime.now().plusDays(7)
        );
        atividade.setTurma(turma);
        atividade.definirProblema(problema);
        atividade.definirEstrategia(estrategia);
        atividade = atividadeRepository.save(atividade);

        concluida = submissaoRepository.save(
            submissao(carlos, 1, StatusSubmissao.CONCLUIDA)
        );
        processando = submissaoRepository.save(
            submissao(maria, 1, StatusSubmissao.PROCESSANDO)
        );

        avaliacaoRepository.save(
            new AvaliacaoModel(concluida, new NotaFinal(new BigDecimal("8.5"), "Boa estrutura", "Código coeso"))
        );
    }

    @AfterEach
    void tearDown() {
        limparDependenciasDaAtividade();
        problemaRepository.deleteAll();
        estrategiaRepository.deleteAll();
        estudanteRepository.deleteAll();
        professorRepository.deleteAll();
    }

    @Test
    @DisplayName("Deve listar as submissões da atividade com nota apenas das concluídas")
    void deveListarSubmissoesNoFluxoCompleto() throws Exception {
        mockMvc.perform(get(rota()).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[?(@.status=='CONCLUIDA')].nota").value(8.5))
            .andExpect(jsonPath("$[?(@.status=='PROCESSANDO')].nota").doesNotExist());
    }

    @Test
    @DisplayName("Deve filtrar por status no fluxo completo")
    void deveFiltrarPorStatusNoFluxoCompleto() throws Exception {
        mockMvc.perform(get(rota()).param("status", "CONCLUIDA").accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(concluida.getId()))
            .andExpect(jsonPath("$[0].estudanteMatricula").value(matriculaCarlos))
            .andExpect(jsonPath("$[0].nota").value(8.5));
    }

    @Test
    @DisplayName("Deve retornar 400 para status inválido no fluxo completo")
    void deveRetornar400ParaStatusInvalidoNoFluxoCompleto() throws Exception {
        mockMvc.perform(get(rota()).param("status", "INVALIDO"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Deve retornar 403 com corpo para professor que não é responsável")
    void deveRetornar403ComCorpoParaProfessorNaoResponsavel() throws Exception {
        mockMvc.perform(get("/professores/{id}/atividades/{ativ}/submissoes",
                outroProfessor.getId(), atividade.getId()))
            .andExpect(status().isForbidden())
            .andExpect(content().string(
                "O professor " + outroProfessor.getId()
                    + " não é responsável pela turma da atividade " + atividade.getId() + "."
            ));
    }

    @Test
    @DisplayName("Deve retornar 404 para atividade inexistente no fluxo completo")
    void deveRetornar404ParaAtividadeInexistenteNoFluxoCompleto() throws Exception {
        mockMvc.perform(get("/professores/{id}/atividades/{ativ}/submissoes",
                responsavel.getId(), 999999L))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Deve detalhar a submissão concluída com histórico e resultado no fluxo completo")
    void deveDetalharSubmissaoConcluidaNoFluxoCompleto() throws Exception {
        mockMvc.perform(get("/professores/{id}/atividades/{ativ}/submissoes/{sub}",
                responsavel.getId(), atividade.getId(), concluida.getId())
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.codigoFonte").value("public class Solucao { }"))
            .andExpect(jsonPath("$.versao").value(1))
            .andExpect(jsonPath("$.status").value("CONCLUIDA"))
            .andExpect(jsonPath("$.historico.length()").value(4))
            .andExpect(jsonPath("$.resultado.disponivel").value(true))
            .andExpect(jsonPath("$.resultado.nota").value(8.5))
            .andExpect(jsonPath("$.resultado.justificativa").value("Código coeso"));
    }

    @Test
    @DisplayName("Deve omitir o resultado da submissão não concluída no fluxo completo")
    void deveOmitirResultadoDeSubmissaoNaoConcluidaNoFluxoCompleto() throws Exception {
        mockMvc.perform(get("/professores/{id}/atividades/{ativ}/submissoes/{sub}",
                responsavel.getId(), atividade.getId(), processando.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PROCESSANDO"))
            .andExpect(jsonPath("$.resultado").doesNotExist());
    }

    @Test
    @DisplayName("Deve detalhar submissão concluída sem avaliação como resultado indisponível")
    void deveDetalharConcluidaSemAvaliacaoComoIndisponivel() throws Exception {
        SubmissaoModel semAvaliacao = submissaoRepository.save(
            submissao(maria, 2, StatusSubmissao.CONCLUIDA)
        );

        mockMvc.perform(get("/professores/{id}/atividades/{ativ}/submissoes/{sub}",
                responsavel.getId(), atividade.getId(), semAvaliacao.getId())
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CONCLUIDA"))
            .andExpect(jsonPath("$.resultado").exists())
            .andExpect(jsonPath("$.resultado.disponivel").value(false))
            .andExpect(jsonPath("$.resultado.situacao").value("CONCLUIDA"))
            .andExpect(jsonPath("$.resultado.nota").doesNotExist())
            .andExpect(jsonPath("$.resultado.justificativa").doesNotExist())
            .andExpect(jsonPath("$.resultado.mensagem").value(
                org.hamcrest.Matchers.containsString("não foi encontrada")
            ));
    }

    @Test
    @DisplayName("Não deve expor avaliação persistida de submissão que terminou em falha")
    void naoDeveExporAvaliacaoDeSubmissaoComFalha() throws Exception {
        SubmissaoModel falha = new SubmissaoModel(
            carlos,
            atividade.getId(),
            "public class Solucao { }",
            2
        );
        falha.encaminharParaFila();
        falha.iniciarProcessamento();
        falha.falhar("Falha depois da avaliação");
        falha = submissaoRepository.save(falha);

        // Avaliação persistida antes da falha na conclusão: não pode vazar.
        avaliacaoRepository.save(new AvaliacaoModel(
            falha,
            new NotaFinal(new BigDecimal("5.0"), "Evidências", "Justificativa")
        ));

        mockMvc.perform(get("/professores/{id}/atividades/{ativ}/submissoes/{sub}",
                responsavel.getId(), atividade.getId(), falha.getId())
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("FALHA"))
            .andExpect(jsonPath("$.resultado").doesNotExist());

        mockMvc.perform(get(rota())
                .param("status", "FALHA")
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(falha.getId()))
            .andExpect(jsonPath("$[0].nota").doesNotExist());
    }

    @Test
    @DisplayName("Deve retornar 404 para submissão de outra atividade no fluxo completo")
    void deveRetornar404ParaSubmissaoDeOutraAtividadeNoFluxoCompleto() throws Exception {
        AtividadeModel outraAtividade = new AtividadeModel(
            "Outra atividade",
            "Descrição",
            LocalDateTime.now().plusDays(7)
        );
        outraAtividade.setTurma(atividade.getTurma());
        outraAtividade.definirProblema(atividade.getProblema());
        outraAtividade.definirEstrategia(atividade.getEstrategia());
        outraAtividade = atividadeRepository.save(outraAtividade);

        mockMvc.perform(get("/professores/{id}/atividades/{ativ}/submissoes/{sub}",
                responsavel.getId(), outraAtividade.getId(), concluida.getId()))
            .andExpect(status().isNotFound());
    }

    private void limparDependenciasDaAtividade() {
        avaliacaoRepository.deleteAll();
        submissaoRepository.deleteAll();
        atividadeRepository.deleteAll();
        turmaRepository.deleteAll();
    }

    private String rota() {
        return "/professores/" + responsavel.getId() + "/atividades/" + atividade.getId() + "/submissoes";
    }

    private SubmissaoModel submissao(
        EstudanteModel estudante,
        int versao,
        StatusSubmissao status
    ) {
        SubmissaoModel submissao = new SubmissaoModel(
            estudante,
            atividade.getId(),
            "public class Solucao { }",
            versao
        );
        submissao.encaminharParaFila();
        submissao.iniciarProcessamento();
        if (status == StatusSubmissao.CONCLUIDA) {
            submissao.concluir();
        }

        return submissao;
    }
}
