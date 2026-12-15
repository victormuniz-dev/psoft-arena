package br.com.psoft.arena.controllers.feedback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import br.com.psoft.arena.models.feedback.FeedbackModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.repositories.estudante.EstudanteRepository;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.feedback.FeedbackRepository;
import br.com.psoft.arena.repositories.notificacao.NotificacaoRepository;
import br.com.psoft.arena.repositories.submissao.HistoricoStatusSubmissaoRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.services.submissao.FilaSubmissao;
import br.com.psoft.arena.support.SuporteIntegracaoArena;

/**
 * US19 isolada, sobre o contexto Spring real e o banco em memória: envio,
 * consulta pelo estudante e pelo professor, histórico, restrições de acesso,
 * validação de campos e recursos inexistentes, exercitando os endpoints REST.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(SuporteIntegracaoArena.class)
@TestPropertySource(properties = SuporteIntegracaoArena.CHAVE_MESTRA_PROPRIEDADE)
@DisplayName("US19 - Feedback sobre a avaliação (funcional)")
class FeedbackIntegracaoTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SuporteIntegracaoArena suporte;

    @Autowired
    private FeedbackRepository feedbackRepository;

    @Autowired
    private AvaliacaoRepository avaliacaoRepository;

    @Autowired
    private NotificacaoRepository notificacaoRepository;

    @Autowired
    private HistoricoStatusSubmissaoRepository historicoRepository;

    @Autowired
    private SubmissaoRepository submissaoRepository;

    @Autowired
    private FilaSubmissao filaSubmissao;

    @Autowired
    private EstudanteRepository estudanteRepository;

    private SuporteIntegracaoArena.Cenario cenario;

    @BeforeEach
    void setUp() {
        limpar();
        cenario = suporte.criarCenario();
    }

    @AfterEach
    void tearDown() {
        filaSubmissao.liberarDrenagem();
        limpar();
    }

    @Test
    @DisplayName("estudante envia feedback de concordância e de discordância para a avaliação concluída")
    void deveEnviarFeedbackConcordandoEDiscordando() throws Exception {
        Long submissaoId = suporte.submeterConcluida(cenario, cenario.carlos());

        enviarFeedback(cenario.carlos(), submissaoId, "CONCORDO", "A nota refletiu a solução.")
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", startsWith(
                "/estudantes/" + cenario.carlos() + "/feedbacks/"
            )))
            .andExpect(jsonPath("$.posicao").value("CONCORDO"))
            .andExpect(jsonPath("$.descricaoPosicao").value("Concordo"))
            .andExpect(jsonPath("$.comentario").value("A nota refletiu a solução."))
            .andExpect(jsonPath("$.estudanteId").value(cenario.carlos()))
            .andExpect(jsonPath("$.estudanteNome").value("Carlos"))
            .andExpect(jsonPath("$.submissaoId").value(submissaoId))
            .andExpect(jsonPath("$.atividadeId").value(cenario.atividade()))
            .andExpect(jsonPath("$.avaliacaoId").isNumber())
            .andExpect(jsonPath("$.dataHoraEnvio").isNotEmpty())
            .andExpect(jsonPath("$.maisRecente").value(true))
            .andExpect(jsonPath("$.chaveApi").doesNotExist())
            .andExpect(jsonPath("$.chaveApiCriptografada").doesNotExist());

        enviarFeedback(cenario.carlos(), submissaoId, "DISCORDO", "A justificativa foi genérica.")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.posicao").value("DISCORDO"))
            .andExpect(jsonPath("$.descricaoPosicao").value("Discordo"))
            .andExpect(jsonPath("$.maisRecente").value(true));

        assertThat(feedbackRepository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("rejeita feedback quando a avaliação ainda não foi concluída em cada estado")
    void deveRejeitarFeedbackDeAvaliacaoNaoConcluida() throws Exception {
        Long estudanteId = cenario.carlos();
        Map<StatusSubmissao, Long> submissoes = suporte.submissoesEmCadaEstado(cenario, estudanteId);
        for (StatusSubmissao estado : List.of(
            StatusSubmissao.SUBMETIDA,
            StatusSubmissao.EM_FILA,
            StatusSubmissao.PROCESSANDO,
            StatusSubmissao.FALHA
        )) {
            enviarFeedback(estudanteId, submissoes.get(estado), "CONCORDO", "Comentário")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().string(
                    "O feedback só pode ser enviado após a conclusão da avaliação da submissão."
                ));
        }

        assertThat(feedbackRepository.count()).isZero();

        // O estado Concluída, no mesmo cenário, aceita o feedback.
        enviarFeedback(estudanteId, submissoes.get(StatusSubmissao.CONCLUIDA), "CONCORDO", "Comentário")
            .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("rejeita feedback sem indicação, com posição inválida ou com comentário longo demais")
    void deveRejeitarCamposInvalidos() throws Exception {
        Long estudanteId = cenario.carlos();
        Long submissaoId = suporte.submeterConcluida(cenario, estudanteId);

        mockMvc.perform(post(rotaEnvio(estudanteId, submissaoId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "comentario": "Sem indicação" }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().string(
                "A indicação de concordância ou discordância é obrigatória."
            ));

        enviarFeedback(estudanteId, submissaoId, "TALVEZ", "Comentário")
            .andExpect(status().isBadRequest());

        enviarFeedback(estudanteId, submissaoId, "CONCORDO", "a".repeat(2001))
            .andExpect(status().isBadRequest())
            .andExpect(content().string("O comentário não pode ter mais de 2000 caracteres."));

        assertThat(feedbackRepository.count()).isZero();
    }

    @Test
    @DisplayName("rejeita feedback sem comentário, pois o comentário é obrigatório")
    void deveRejeitarFeedbackSemComentario() throws Exception {
        Long estudanteId = cenario.carlos();
        Long submissaoId = suporte.submeterConcluida(cenario, estudanteId);

        mockMvc.perform(post(rotaEnvio(estudanteId, submissaoId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "DISCORDO" }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().string("O comentário é obrigatório."));

        assertThat(feedbackRepository.count()).isZero();
    }

    @Test
    @DisplayName("estudante não envia nem consulta feedback de submissão de outro estudante")
    void naoDeveAcessarSubmissaoDeOutroEstudante() throws Exception {
        Long submissaoDoCarlos = suporte.submeterConcluida(cenario, cenario.carlos());

        enviarFeedback(cenario.maria(), submissaoDoCarlos, "CONCORDO", "Comentário")
            .andExpect(status().isForbidden())
            .andExpect(content().string(
                "O estudante " + cenario.maria() + " não é autor da submissão "
                    + submissaoDoCarlos + "."
            ));

        mockMvc.perform(get("/estudantes/{id}/feedbacks/submissoes/{sub}",
                cenario.maria(), submissaoDoCarlos))
            .andExpect(status().isForbidden());

        enviarFeedback(cenario.carlos(), submissaoDoCarlos, "CONCORDO", "Comentário")
            .andExpect(status().isCreated());

        // A consulta geral da Maria não expõe o feedback do Carlos.
        mockMvc.perform(get("/estudantes/{id}/feedbacks", cenario.maria()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("estudante consulta os feedbacks que enviou, com filtros por atividade e submissão")
    void deveConsultarFeedbacksDoEstudante() throws Exception {
        Long estudanteId = cenario.carlos();
        Long submissaoA = suporte.submeterConcluida(cenario, estudanteId);
        Long submissaoB = suporte.submeterConcluida(cenario, estudanteId);

        Long primeiro = idDoFeedback(enviarFeedback(estudanteId, submissaoA, "CONCORDO", "Primeiro"));
        Long segundo = idDoFeedback(enviarFeedback(estudanteId, submissaoB, "DISCORDO", "Segundo"));

        mockMvc.perform(get("/estudantes/{id}/feedbacks", estudanteId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].id").value(primeiro))
            .andExpect(jsonPath("$[0].comentario").value("Primeiro"))
            .andExpect(jsonPath("$[1].id").value(segundo));

        mockMvc.perform(get("/estudantes/{id}/feedbacks", estudanteId)
                .param("submissaoId", String.valueOf(submissaoB)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].submissaoId").value(submissaoB));

        mockMvc.perform(get("/estudantes/{id}/feedbacks", estudanteId)
                .param("atividadeId", String.valueOf(cenario.atividade())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/estudantes/{id}/feedbacks/submissoes/{sub}", estudanteId, submissaoA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(primeiro));

        mockMvc.perform(get("/estudantes/{id}/feedbacks/{feedbackId}", estudanteId, primeiro))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(primeiro))
            .andExpect(jsonPath("$.posicao").value("CONCORDO"));

        mockMvc.perform(get("/estudantes/{id}/feedbacks/{feedbackId}", cenario.maria(), primeiro))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("múltiplos feedbacks da mesma avaliação preservam o histórico, em ordem, com o mais recente indicado")
    void devePreservarHistoricoDosFeedbacks() throws Exception {
        Long estudanteId = cenario.carlos();
        Long submissaoId = suporte.submeterConcluida(cenario, estudanteId);

        Long primeiro = idDoFeedback(enviarFeedback(estudanteId, submissaoId, "DISCORDO", "Primeira impressão"));
        Long segundo = idDoFeedback(enviarFeedback(estudanteId, submissaoId, "CONCORDO", "Revisão: concordo"));
        Long terceiro = idDoFeedback(enviarFeedback(estudanteId, submissaoId, "DISCORDO", "Continua injusta"));

        mockMvc.perform(get("/estudantes/{id}/feedbacks/submissoes/{sub}", estudanteId, submissaoId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3))
            .andExpect(jsonPath("$[0].id").value(primeiro))
            .andExpect(jsonPath("$[0].comentario").value("Primeira impressão"))
            .andExpect(jsonPath("$[0].maisRecente").value(false))
            .andExpect(jsonPath("$[1].id").value(segundo))
            .andExpect(jsonPath("$[1].maisRecente").value(false))
            .andExpect(jsonPath("$[2].id").value(terceiro))
            .andExpect(jsonPath("$[2].maisRecente").value(true));

        assertThat(feedbackRepository.findAll())
            .extracting(feedback -> feedback.getComentario())
            .containsExactly("Primeira impressão", "Revisão: concordo", "Continua injusta");
    }

    @Test
    @DisplayName("professor consulta os feedbacks de suas turmas e não vê os de outro professor")
    void deveRestringirConsultaDoProfessorAsSuasTurmas() throws Exception {
        Long submissaoCarlos = suporte.submeterConcluida(cenario, cenario.carlos());
        Long submissaoMaria = suporte.submeterConcluidaNaOutraAtividade(cenario);
        enviarFeedback(cenario.carlos(), submissaoCarlos, "CONCORDO", "Do Carlos")
            .andExpect(status().isCreated());
        enviarFeedback(cenario.maria(), submissaoMaria, "DISCORDO", "Da Maria")
            .andExpect(status().isCreated());

        mockMvc.perform(get("/professores/{id}/feedbacks", cenario.professor()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].estudanteMatricula").value("2026001"))
            .andExpect(jsonPath("$[0].comentario").value("Do Carlos"));

        mockMvc.perform(get("/professores/{id}/feedbacks", cenario.outroProfessor()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].estudanteMatricula").value("2026002"))
            .andExpect(jsonPath("$[0].comentario").value("Da Maria"));

        mockMvc.perform(get("/professores/{id}/feedbacks", cenario.professor())
                .param("atividadeId", String.valueOf(cenario.atividade())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].comentario").value("Do Carlos"));

        mockMvc.perform(get("/professores/{id}/feedbacks", cenario.professor())
                .param("submissaoId", String.valueOf(submissaoCarlos)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].submissaoId").value(submissaoCarlos));

        // O professor não acessa a atividade nem a submissão da turma do outro.
        mockMvc.perform(get("/professores/{id}/feedbacks", cenario.outroProfessor())
                .param("atividadeId", String.valueOf(cenario.atividade())))
            .andExpect(status().isForbidden())
            .andExpect(content().string(
                "O professor " + cenario.outroProfessor()
                    + " não é responsável pela turma da atividade " + cenario.atividade() + "."
            ));

        mockMvc.perform(get("/professores/{id}/feedbacks", cenario.outroProfessor())
                .param("submissaoId", String.valueOf(submissaoCarlos)))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("recursos inexistentes retornam 404")
    void deveRetornar404ParaRecursosInexistentes() throws Exception {
        mockMvc.perform(post(rotaEnvio(999999L, 1L))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "CONCORDO", "comentario": "Comentário" }
                    """))
            .andExpect(status().isNotFound())
            .andExpect(content().string("Estudante não encontrado com id 999999"));

        Long submissaoId = suporte.submeterConcluida(cenario, cenario.carlos());

        enviarFeedback(cenario.carlos(), 999999L, "CONCORDO", "Comentário")
            .andExpect(status().isNotFound())
            .andExpect(content().string("Submissão não encontrado com id 999999"));

        mockMvc.perform(get("/estudantes/{id}/feedbacks", 999999L))
            .andExpect(status().isNotFound());

        mockMvc.perform(get("/professores/{id}/feedbacks", 999999L))
            .andExpect(status().isNotFound());

        mockMvc.perform(get("/professores/{id}/feedbacks", cenario.professor())
                .param("atividadeId", "999999"))
            .andExpect(status().isNotFound());

        mockMvc.perform(get("/professores/{id}/feedbacks", cenario.professor())
                .param("submissaoId", "999999"))
            .andExpect(status().isNotFound());

        mockMvc.perform(get("/estudantes/{id}/feedbacks/submissoes/{sub}", cenario.carlos(), submissaoId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("aceita comentário de exatamente 2000 caracteres e preserva o texto completo")
    void deveAceitarComentarioNoLimite() throws Exception {
        Long submissaoId = suporte.submeterConcluida(cenario, cenario.carlos());
        String limite = "a".repeat(2000);

        idDoFeedback(enviarFeedback(cenario.carlos(), submissaoId, "CONCORDO", limite)
            .andExpect(jsonPath("$.comentario").value(limite)));

        mockMvc.perform(get("/estudantes/{id}/feedbacks", cenario.carlos()))
            .andExpect(jsonPath("$[0].comentario").value(limite));
    }

    @Test
    @DisplayName("rejeita comentário de 2001 caracteres sem registrar nada")
    void deveRejeitarComentarioAcimaDoLimite() throws Exception {
        Long submissaoId = suporte.submeterConcluida(cenario, cenario.carlos());

        enviarFeedback(cenario.carlos(), submissaoId, "CONCORDO", "a".repeat(2001))
            .andExpect(status().isBadRequest())
            .andExpect(content().string("O comentário não pode ter mais de 2000 caracteres."));

        assertThat(feedbackRepository.count()).isZero();
    }

    @Test
    @DisplayName("grava o comentário já sem espaços nas pontas, sem alterar o conteúdo interno")
    void deveNormalizarComentarioComEspacos() throws Exception {
        Long submissaoId = suporte.submeterConcluida(cenario, cenario.carlos());

        idDoFeedback(mockMvc.perform(post(rotaEnvio(cenario.carlos(), submissaoId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "DISCORDO", "comentario": "   A nota  ignorou os testes.   " }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.comentario").value("A nota  ignorou os testes.")));

        assertThat(feedbackRepository.findAll()).singleElement()
            .satisfies(feedback -> assertThat(feedback.getComentario()).isEqualTo("A nota  ignorou os testes."));
    }

    @Test
    @DisplayName("rejeita comentário só com espaços com 400 e a mensagem documentada")
    void deveRejeitarComentarioSomenteEspacos() throws Exception {
        Long submissaoId = suporte.submeterConcluida(cenario, cenario.carlos());

        enviarFeedback(cenario.carlos(), submissaoId, "CONCORDO", "   ")
            .andExpect(status().isBadRequest())
            .andExpect(content().string("O comentário é obrigatório."));

        assertThat(feedbackRepository.count()).isZero();
    }

    @Test
    @DisplayName("rejeita comentário nulo com 400 sem gravar, pois o comentário é obrigatório")
    void deveRejeitarComentarioNulo() throws Exception {
        Long submissaoId = suporte.submeterConcluida(cenario, cenario.carlos());

        mockMvc.perform(post(rotaEnvio(cenario.carlos(), submissaoId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "CONCORDO", "comentario": null }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().string("O comentário é obrigatório."));

        assertThat(feedbackRepository.count()).isZero();
    }

    @Test
    @DisplayName("posicao ausente e posicao nula retornam 400 com a mensagem esperada")
    void deveRejeitarPosicaoAusenteENula() throws Exception {
        Long submissaoId = suporte.submeterConcluida(cenario, cenario.carlos());

        mockMvc.perform(post(rotaEnvio(cenario.carlos(), submissaoId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "comentario": "Sem indicação" }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().string("A indicação de concordância ou discordância é obrigatória."));

        mockMvc.perform(post(rotaEnvio(cenario.carlos(), submissaoId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": null, "comentario": "Sem indicação" }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().string("A indicação de concordância ou discordância é obrigatória."));

        assertThat(feedbackRepository.count()).isZero();
    }

    // Valores textuais ("TALVEZ", "concordo") e numéricos representados como texto ("2", "-1")
    // não existem no enum e são rejeitados; ver posicaoNumericaEhRejeitada para os números puros.
    @ParameterizedTest
    @ValueSource(strings = {"TALVEZ", "concordo", "2", "-1"})
    @DisplayName("posicao com valor fora do enum retorna 400 sem gravar feedback")
    void deveRejeitarPosicaoForaDoEnum(String posicao) throws Exception {
        Long submissaoId = suporte.submeterConcluida(cenario, cenario.carlos());

        mockMvc.perform(post(rotaEnvio(cenario.carlos(), submissaoId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "%s", "comentario": "Comentário" }
                    """.formatted(posicao)))
            .andExpect(status().isBadRequest());

        assertThat(feedbackRepository.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"1\"", "1", "\"0\"", "0"})
    @DisplayName("posicao numérica no JSON segue o comportamento padrão do Jackson (sem restrição global)")
    void posicaoNumericaSegueComportamentoPadraoDoJackson(String posicao) throws Exception {
        Long submissaoId = suporte.submeterConcluida(cenario, cenario.carlos());

        // Sem FAIL_ON_NUMBERS_FOR_ENUMS=true (configuração global removida para preservar o
        // comportamento padrão do Jackson), a desserialização numérica segue o padrão do Jackson.
        mockMvc.perform(post(rotaEnvio(cenario.carlos(), submissaoId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": %s, "comentario": "Comentário" }
                    """.formatted(posicao)))
            .andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{ \"posicao\": \"CONCORDO\"", "{posicao: CONCORDO}", "isto não é json"})
    @DisplayName("JSON malformado retorna 400")
    void deveRejeitarJsonMalformado(String corpo) throws Exception {
        Long submissaoId = suporte.submeterConcluida(cenario, cenario.carlos());

        mockMvc.perform(post(rotaEnvio(cenario.carlos(), submissaoId))
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo))
            .andExpect(status().isBadRequest());

        assertThat(feedbackRepository.count()).isZero();
    }

    @Test
    @DisplayName("corpo da requisição ausente retorna 400")
    void deveRejeitarCorpoAusente() throws Exception {
        Long submissaoId = suporte.submeterConcluida(cenario, cenario.carlos());

        mockMvc.perform(post(rotaEnvio(cenario.carlos(), submissaoId))
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isBadRequest());

        assertThat(feedbackRepository.count()).isZero();
    }

    @Test
    @DisplayName("estudante removido da turma (US5) pode enviar e consultar seus próprios feedbacks históricos")
    void estudanteRemovidoDaTurmaPodeEnviarEConsultarFeedbacksProprios() throws Exception {
        Long carlosId = cenario.carlos();
        Long submissaoId = suporte.submeterConcluida(cenario, carlosId);

        suporte.removerEstudanteDaTurma(cenario.turma(), "2026001");

        // A autorização é por autoria da submissão (não por matrícula atual).
        enviarFeedback(carlosId, submissaoId, "DISCORDO", "Feedback após remoção da turma.")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.estudanteId").value(carlosId))
            .andExpect(jsonPath("$.submissaoId").value(submissaoId))
            .andExpect(jsonPath("$.maisRecente").value(true));

        // O estudante removido continua consultando o próprio histórico.
        mockMvc.perform(get("/estudantes/{id}/feedbacks", carlosId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].submissaoId").value(submissaoId))
            .andExpect(jsonPath("$[0].comentario").value("Feedback após remoção da turma."));

        mockMvc.perform(get("/estudantes/{id}/feedbacks/submissoes/{sub}", carlosId, submissaoId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].maisRecente").value(true));

        // O professor responsável pela turma continua vendo o feedback histórico.
        mockMvc.perform(get("/professores/{id}/feedbacks", cenario.professor())
                .param("submissaoId", String.valueOf(submissaoId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].estudanteId").value(carlosId));
    }

    @Test
    @DisplayName("CENÁRIO DOCUMENTADO: estudante de turma encerrada (US4) ainda envia feedback de sua avaliação concluída")
    void estudanteDeTurmaEncerradaAindaEnviaFeedback() throws Exception {
        Long carlosId = cenario.carlos();
        Long submissaoId = suporte.submeterConcluida(cenario, carlosId);

        suporte.encerrarTurma(cenario.turma());

        // A US19 não verifica o status da turma: já havia avaliação concluída, então o feedback é aceito.
        enviarFeedback(carlosId, submissaoId, "CONCORDO", "Enviado após o encerramento.")
            .andExpect(status().isCreated());

    }

    @Test
    @DisplayName("submissão concluída sem avaliação persistida é rejeitada com 422 e a mesma mensagem")
    void submissaoConcluidaSemAvaliacaoEhRejeitada() throws Exception {
        Long carlosId = cenario.carlos();
        Long submissaoId = suporte.submeterConcluida(cenario, carlosId);

        avaliacaoRepository.deleteAll();

        enviarFeedback(carlosId, submissaoId, "CONCORDO", "Sem avaliação.")
            .andExpect(status().isUnprocessableEntity())
            .andExpect(content().string(FeedbackModel.MENSAGEM_AVALIACAO_NAO_CONCLUIDA));

        assertThat(feedbackRepository.count()).isZero();
    }

    @Test
    @DisplayName("vários feedbacks: ordem cronológica estável, desempate pelo id e maisRecente só no último de cada avaliação")
    void deveOrdenarHistoricoComDesempateEMaisRecentePorAvaliacao() throws Exception {
        Long submissao1 = suporte.submeterConcluida(cenario, cenario.carlos());
        Long submissao2 = suporte.submeterConcluida(cenario, cenario.carlos());

        Long a1 = idDoFeedback(enviarFeedback(cenario.carlos(), submissao1, "DISCORDO", "A1"));
        Long a2 = idDoFeedback(enviarFeedback(cenario.carlos(), submissao1, "CONCORDO", "A2"));
        Long b1 = idDoFeedback(enviarFeedback(cenario.carlos(), submissao2, "CONCORDO", "B1"));

        mockMvc.perform(get("/estudantes/{id}/feedbacks", cenario.carlos()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3))
            .andExpect(jsonPath("$[0].id").value(a1))
            .andExpect(jsonPath("$[0].maisRecente").value(false))
            .andExpect(jsonPath("$[1].id").value(a2))
            .andExpect(jsonPath("$[1].submissaoId").value(submissao1))
            .andExpect(jsonPath("$[1].maisRecente").value(true))
            .andExpect(jsonPath("$[2].id").value(b1))
            .andExpect(jsonPath("$[2].submissaoId").value(submissao2))
            .andExpect(jsonPath("$[2].maisRecente").value(true));

        // Filtro por avaliação: o mais recente é recalculado dentro da avaliação.
        mockMvc.perform(get("/estudantes/{id}/feedbacks/submissoes/{sub}", cenario.carlos(), submissao1))
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].id").value(a1))
            .andExpect(jsonPath("$[0].maisRecente").value(false))
            .andExpect(jsonPath("$[1].id").value(a2))
            .andExpect(jsonPath("$[1].maisRecente").value(true));
    }

    @Test
    @DisplayName("feedbacks cujo envio acontece no mesmo instante são ordenados pelo id e o último é o mais recente")
    void deveDesempatarFeedbacksDoMesmoInstantePeloId() throws Exception {
        Long carlosId = cenario.carlos();
        Long submissaoId = suporte.submeterConcluida(cenario, carlosId);

        idDoFeedback(enviarFeedback(carlosId, submissaoId, "DISCORDO", "Primeiro"));
        idDoFeedback(enviarFeedback(carlosId, submissaoId, "CONCORDO", "Segundo"));
        idDoFeedback(enviarFeedback(carlosId, submissaoId, "DISCORDO", "Terceiro"));

        // Independentemente do relógio, a ordem exposta é estável (cronológica e, no empate, por id)
        // e somente o último da avaliação tem maisRecente = true.
        MvcResult resultado = mockMvc.perform(get("/estudantes/{id}/feedbacks/submissoes/{sub}",
                carlosId, submissaoId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3))
            .andReturn();

        com.fasterxml.jackson.databind.JsonNode historico = new com.fasterxml.jackson.databind.ObjectMapper()
            .readTree(resultado.getResponse().getContentAsString());

        long anterior = Long.MIN_VALUE;
        for (int i = 0; i < historico.size(); i++) {
            long id = historico.get(i).get("id").asLong();
            boolean maisRecente = historico.get(i).get("maisRecente").asBoolean();

            assertThat(id).isGreaterThan(anterior);
            assertThat(maisRecente).isEqualTo(i == historico.size() - 1);
            anterior = id;
        }
    }

    @Test
    @DisplayName("professor sem turmas recebe lista vazia com 200")
    void professorSemTurmasRecebeListaVazia() throws Exception {
        Long semTurmas = suporte.criarProfessorSemTurmas();

        mockMvc.perform(get("/professores/{id}/feedbacks", semTurmas))
            .andExpect(status().isOk())
            .andExpect(content().json("[]"));
    }

    @Test
    @DisplayName("a resposta JSON não expõe chave de API, URL de API, configuração de LLM nem dados da avaliação")
    void jsonNaoExpoeDadosSensiveis() throws Exception {
        Long submissaoId = suporte.submeterConcluida(cenario, cenario.carlos());
        MvcResult envio = enviarFeedback(cenario.carlos(), submissaoId, "DISCORDO", "A nota foi baixa.")
            .andExpect(status().isCreated())
            .andReturn();

        MvcResult estudante = mockMvc.perform(get("/estudantes/{id}/feedbacks", cenario.carlos()))
            .andReturn();
        MvcResult professor = mockMvc.perform(get("/professores/{id}/feedbacks", cenario.professor()))
            .andReturn();

        Set<String> camposProibidos = Set.of("chaveApi", "chaveApiCriptografada", "chaveConfigurada",
            "urlApi", "nomeModelo", "configuracao", "llm", "prompt", "promptAvaliacao", "nota",
            "notaFinal", "justificativa", "evidencias", "resultados", "email", "estudanteEmail");

        for (MvcResult resultado : List.of(envio, estudante, professor)) {
            com.fasterxml.jackson.databind.JsonNode json = MAPPER.readTree(
                resultado.getResponse().getContentAsString()
            );
            List<com.fasterxml.jackson.databind.JsonNode> itens = json.isArray()
                ? iterar(json)
                : List.of(json);

            for (com.fasterxml.jackson.databind.JsonNode item : itens) {
                Set<String> campos = new java.util.TreeSet<>();
                item.fieldNames().forEachRemaining(campos::add);

                assertThat(campos)
                    .as("campos do JSON %s", resultado.getResponse().getContentAsString())
                    .doesNotContainAnyElementsOf(camposProibidos)
                    .allMatch(campo -> CAMPO_DOCUMENTADO.matcher(campo).matches());
            }

            assertThat(resultado.getResponse().getContentAsString())
                .doesNotContain("chave-de-teste-nao-real")
                .doesNotContain("https://api.grok.com")
                .doesNotContain("@arena.psoft")
                .doesNotContain("8.5")
                .doesNotContain("Atende");
        }
    }

    @Test
    @DisplayName("o feedback do estudante mantém o estado e o histórico da submissão, sem alterar a avaliação (US9/US11)")
    void feedbackNaoAlteraSubmissaoNemAvaliacao() throws Exception {
        Long estudanteId = cenario.carlos();
        Long submissaoId = suporte.submeterConcluida(cenario, estudanteId);

        StatusSubmissao statusAntes = submissaoRepository.findById(submissaoId).orElseThrow().getStatus();
        List<String> historicoAntes = historicoDoEmails(submissaoId);
        String resultadoAntes = resultadoDaSubmissao(estudanteId, submissaoId);

        idDoFeedback(enviarFeedback(estudanteId, submissaoId, "DISCORDO", "Primeiro"));
        idDoFeedback(enviarFeedback(estudanteId, submissaoId, "CONCORDO", "Segundo"));

        assertThat(submissaoRepository.findById(submissaoId).orElseThrow().getStatus()).isEqualTo(statusAntes);
        assertThat(historicoDoEmails(submissaoId)).isEqualTo(historicoAntes);
        assertThat(resultadoDaSubmissao(estudanteId, submissaoId)).isEqualTo(resultadoAntes);
        assertThat(avaliacaoRepository.findBySubmissaoId(submissaoId)).isPresent();
    }

    @ParameterizedTest
    @ValueSource(strings = {"PUT", "PATCH", "DELETE"})
    @DisplayName("não existem endpoints de edição ou remoção de feedback: 405 no detalhe e na listagem")
    void naoExistemEndpointsDeEdicaoOuRemocao(String metodo) throws Exception {
        Long submissaoId = suporte.submeterConcluida(cenario, cenario.carlos());
        Long feedbackId = idDoFeedback(enviarFeedback(cenario.carlos(), submissaoId, "CONCORDO", "Original"));

        for (String rota : List.of(
            "/estudantes/" + cenario.carlos() + "/feedbacks/" + feedbackId,
            "/estudantes/" + cenario.carlos() + "/feedbacks"
        )) {
            var requisicao = switch (metodo) {
                case "PUT" -> put(rota).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"posicao\": \"DISCORDO\"}");
                case "PATCH" -> patch(rota).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"posicao\": \"DISCORDO\"}");
                default -> delete(rota);
            };

            mockMvc.perform(requisicao).andExpect(status().isMethodNotAllowed());
        }

        // O registro continua intacto e o histórico tem exatamente um item.
        assertThat(feedbackRepository.findAll()).singleElement()
            .satisfies(feedback -> assertThat(feedback.getComentario()).isEqualTo("Original"));
        mockMvc.perform(get("/estudantes/{id}/feedbacks/{f}", cenario.carlos(), feedbackId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.comentario").value("Original"));
    }

    @Test
    @DisplayName("IDs com formato inválido retornam o erro padrão do projeto")
    void idsInvalidosRetornam400() throws Exception {
        mockMvc.perform(get("/estudantes/abc/feedbacks")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/estudantes/{id}/feedbacks/submissoes/x", cenario.carlos()))
            .andExpect(status().isBadRequest());
        mockMvc.perform(get("/estudantes/{id}/feedbacks/y", cenario.carlos()))
            .andExpect(status().isBadRequest());
        mockMvc.perform(get("/professores/1.5/feedbacks")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/estudantes/{id}/feedbacks", cenario.carlos())
                .param("atividadeId", "abc"))
            .andExpect(status().isBadRequest());
    }

    private static final com.fasterxml.jackson.databind.ObjectMapper MAPPER =
        new com.fasterxml.jackson.databind.ObjectMapper();

    /** Nomes permitidos no JSON de feedback (exatamente os documentados na US19). */
    private static final java.util.regex.Pattern CAMPO_DOCUMENTADO = java.util.regex.Pattern.compile(
        "id|avaliacaoId|submissaoId|atividadeId|estudanteId|estudanteNome|estudanteMatricula"
            + "|posicao|descricaoPosicao|comentario|dataHoraEnvio|maisRecente"
    );

    private static List<com.fasterxml.jackson.databind.JsonNode> iterar(
        com.fasterxml.jackson.databind.JsonNode array
    ) {
        return java.util.stream.StreamSupport
            .stream(array.spliterator(), false)
            .toList();
    }

    private List<String> historicoDoEmails(Long submissaoId) {
        return historicoRepository.findAll().stream()
            .filter(historico -> historico.getSubmissao().getId().equals(submissaoId))
            .map(historico -> historico.getStatus() + "|" + historico.getDataHora() + "|"
                + historico.getObservacao())
            .toList();
    }

    private String resultadoDaSubmissao(Long estudanteId, Long submissaoId) throws Exception {
        return mockMvc.perform(get("/submissoes/estudante/{estudanteId}/{submissaoId}/resultado",
                estudanteId, submissaoId))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    }

    private ResultActions enviarFeedback(
        Long estudanteId,
        Long submissaoId,
        String posicao,
        String comentario
    ) throws Exception {
        return mockMvc.perform(post(rotaEnvio(estudanteId, submissaoId))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                { "posicao": "%s", "comentario": "%s" }
                """.formatted(posicao, comentario)));
    }

    private Long idDoFeedback(ResultActions resultado) throws Exception {
        MvcResult mvcResult = resultado.andExpect(status().isCreated()).andReturn();
        String location = mvcResult.getResponse().getHeader("Location");

        return Long.valueOf(location.substring(location.lastIndexOf('/') + 1));
    }

    private String rotaEnvio(Long estudanteId, Long submissaoId) {
        return "/estudantes/" + estudanteId + "/feedbacks/submissoes/" + submissaoId;
    }

    private void limpar() {
        feedbackRepository.deleteAll();
        notificacaoRepository.deleteAll();
        avaliacaoRepository.deleteAll();
        historicoRepository.deleteAll();
        suporte.limparCadastros();
    }
}
