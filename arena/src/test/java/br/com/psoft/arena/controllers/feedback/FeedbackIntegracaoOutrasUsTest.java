package br.com.psoft.arena.controllers.feedback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.feedback.FeedbackRepository;
import br.com.psoft.arena.repositories.notificacao.NotificacaoRepository;
import br.com.psoft.arena.repositories.submissao.HistoricoStatusSubmissaoRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.services.submissao.FilaSubmissao;
import br.com.psoft.arena.support.SuporteIntegracaoArena;

/**
 * A US19 convive com as consultas já existentes sem alterá-las: as respostas da
 * US13 (histórico do estudante), da US14 (submissões da atividade), da US15
 * (atividades do estudante) e da US16 (desempenho) precisam ser
 * <b>exatamente as mesmas</b> antes e depois de existirem feedbacks.
 *
 * <p>A comparação é feita sobre o corpo JSON bruto, como nos testes de
 * integração das próprias US, e antes ocorre também a comparação entre duas
 * leituras consecutivas, garantindo que o teste é sensível a mudanças
 * pequenas e não trivially verdadeiro.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(SuporteIntegracaoArena.class)
@TestPropertySource(properties = SuporteIntegracaoArena.CHAVE_MESTRA_PROPRIEDADE)
@DisplayName("US19 - feedback não altera as consultas das US13 a US16")
class FeedbackIntegracaoOutrasUsTest {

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
    private AtividadeRepository atividadeRepository;

    @Autowired
    private FilaSubmissao filaSubmissao;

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
    @DisplayName("US13, US14, US15 e US16 respondem exatamente o mesmo antes e depois dos feedbacks")
    void consultasDeOutrasUsNaoMudamComFeedback() throws Exception {
        Long estudante = cenario.carlos();
        Long segundaAtividade = suporte.criarAtividadeNaTurmaPrincipal(cenario, "Atividade US19 Extra");
        Long submissaoPrincipal = suporte.submeterConcluida(cenario, estudante);
        Long submissaoNaSegunda = suporte.submeter(cenario, estudante, segundaAtividade,
            SuporteIntegracaoArena.CODIGO_VALIDO, br.com.psoft.arena.models.submissao.StatusSubmissao.CONCLUIDA);

        // US15/US16 só respondem sobre atividade encerrada; encerramos depois de submeter.
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(
                "/atividades/{a}/encerrar", cenario.atividade()))
            .andExpect(status().isOk());

        Map<String, MockHttpServletRequestBuilder> consultas = consultasDeOutrasUs(
            estudante, submissaoPrincipal, segundaAtividade
        );
        Map<String, String> antes = responder(consultas);

        // Garantia de sensibilidade: o mesmo conjunto consultado duas vezes tem de ser idêntico.
        assertThat(responder(consultas)).isEqualTo(antes);

        enviarFeedback(estudante, submissaoPrincipal, "DISCORDO", "Primeiro");
        enviarFeedback(estudante, submissaoPrincipal, "CONCORDO", "Segundo");
        enviarFeedback(estudante, submissaoNaSegunda, "DISCORDO", "Da segunda atividade");
        assertThat(feedbackRepository.count()).isEqualTo(3);

        Map<String, String> depois = responder(consultas);

        assertThat(depois).isEqualTo(antes);
        // Sanidade: as consultas testadas produzem conteúdo real (não tudo vazio igual).
        assertThat(antes.values()).allSatisfy(corpo -> assertThat(corpo).isNotBlank());
        assertThat(antes.values()).anySatisfy(corpo -> assertThat(corpo.length()).isGreaterThan(50));
    }

    @Test
    @DisplayName("o feedback aparece nas consultas da US19 e não aparece em nenhuma resposta das US13 a US16")
    void feedbackNaoVazaParaOutrasUs() throws Exception {
        Long estudante = cenario.carlos();
        Long submissao = suporte.submeterConcluida(cenario, estudante);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(
                "/atividades/{a}/encerrar", cenario.atividade()))
            .andExpect(status().isOk());

        enviarFeedback(estudante, submissao, "DISCORDO", "Comentário exclusivo da US19");

        for (String corpo : responder(consultasDeOutrasUs(estudante, submissao, cenario.atividade())).values()) {
            assertThat(corpo).doesNotContain("Comentário exclusivo da US19");
            assertThat(corpo).doesNotContain("\"feedbacks\"");
            assertThat(corpo).doesNotContain("\"posicao\"");
        }

        mockMvc.perform(get("/estudantes/{id}/feedbacks", estudante))
            .andExpect(status().isOk())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.length()")
                .value(1))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$[0].comentario")
                .value("Comentário exclusivo da US19"));
    }

    @Test
    @DisplayName("o histórico de estados (US9) e a avaliação persistida (US10) não mudam com feedback")
    void estadoEHistoricoDaSubmissaoFicamIntactos() throws Exception {
        Long estudante = cenario.carlos();
        Long submissao = suporte.submeterConcluida(cenario, estudante);

        SubmissaoModel antes = submissaoRepository.findById(submissao).orElseThrow();
        String statusAntes = antes.getStatus().name();
        String codigoAntes = antes.getCodigoFonte();
        int versaoAntes = antes.getVersao();
        int eventosAntes = historicoRepository.findAll().size();
        AvaliacaoModel avaliacaoAntes = avaliacaoRepository.findBySubmissaoId(submissao).orElseThrow();
        String notaAntes = resumoDaNota(avaliacaoAntes);
        String dataAvaliacaoAntes = avaliacaoAntes.getDataAvaliacao().toString();
        int notificacoesAntes = notificacaoRepository.findAll().size();

        enviarFeedback(estudante, submissao, "DISCORDO", "Primeiro");
        enviarFeedback(estudante, submissao, "CONCORDO", "Segundo");

        SubmissaoModel depois = submissaoRepository.findById(submissao).orElseThrow();
        AvaliacaoModel avaliacaoDepois = avaliacaoRepository.findBySubmissaoId(submissao).orElseThrow();

        assertThat(depois.getStatus().name()).isEqualTo(statusAntes);
        assertThat(depois.getCodigoFonte()).isEqualTo(codigoAntes);
        assertThat(depois.getVersao()).isEqualTo(versaoAntes);
        assertThat(historicoRepository.findAll()).hasSize(eventosAntes);
        assertThat(avaliacaoDepois.getId()).isEqualTo(avaliacaoAntes.getId());
        assertThat(resumoDaNota(avaliacaoDepois)).isEqualTo(notaAntes);
        assertThat(avaliacaoDepois.getDataAvaliacao().toString()).isEqualTo(dataAvaliacaoAntes);
        assertThat(notificacaoRepository.findAll()).hasSize(notificacoesAntes);
    }

    private Map<String, MockHttpServletRequestBuilder> consultasDeOutrasUs(
        Long estudante,
        Long submissao,
        Long atividade
    ) {
        Map<String, MockHttpServletRequestBuilder> consultas = new LinkedHashMap<>();
        consultas.put("US13-histórico", get("/estudantes/{id}/historico-submissoes", estudante));
        consultas.put("US13-detalhe", get("/estudantes/{id}/historico-submissoes/{sub}", estudante, submissao));
        consultas.put("US14-listagem", get("/professores/{p}/atividades/{a}/submissoes",
            cenario.professor(), cenario.atividade()));
        consultas.put("US14-detalhe", get("/professores/{p}/atividades/{a}/submissoes/{s}",
            cenario.professor(), cenario.atividade(), submissao));
        consultas.put("US14-filtroStatus", get("/professores/{p}/atividades/{a}/submissoes",
            cenario.professor(), cenario.atividade()).param("status", "CONCLUIDA"));
        consultas.put("US15-atividades", get("/api/estudante/{id}/atividades", estudante));
        consultas.put("US15-atividade", get("/api/estudante/{id}/atividades/{a}", estudante, atividade));
        consultas.put("US16-desempenho", get("/api/estudante/{id}/turma/{t}/desempenho",
            estudante, cenario.turma()));
        consultas.put("US15/16-desempenhoAtividade", get("/atividades/{a}/desempenho", cenario.atividade())
            .param("professorId", String.valueOf(cenario.professor())));
        consultas.put("US15/16-desempenhoEstudantes", get("/atividades/{a}/desempenho/estudantes",
            cenario.atividade()).param("professorId", String.valueOf(cenario.professor())));
        consultas.put("US15/16-desempenhoEstudante", get("/atividades/{a}/desempenho/estudantes/{e}",
            cenario.atividade(), estudante).param("professorId", String.valueOf(cenario.professor())));

        return consultas;
    }

    private Map<String, String> responder(Map<String, MockHttpServletRequestBuilder> consultas)
        throws Exception {
        Map<String, String> respostas = new LinkedHashMap<>();

        for (Map.Entry<String, MockHttpServletRequestBuilder> consulta : consultas.entrySet()) {
            var resultado = mockMvc.perform(consulta.getValue()).andReturn();

            assertThat(resultado.getResponse().getStatus())
                .as("consulta %s", consulta.getKey())
                .isEqualTo(200);
            respostas.put(consulta.getKey(), resultado.getResponse().getContentAsString());
        }

        return respostas;
    }

    private String resumoDaNota(AvaliacaoModel avaliacao) {
        return avaliacao.getNotaFinal().getNota().toPlainString()
            + "|" + avaliacao.getNotaFinal().getEvidencias()
            + "|" + avaliacao.getNotaFinal().getJustificativa()
            + "|" + avaliacao.getResultados().size();
    }

    private void enviarFeedback(Long estudanteId, Long submissaoId, String posicao, String comentario)
        throws Exception {
        mockMvc.perform(post("/estudantes/{id}/feedbacks/submissoes/{sub}", estudanteId, submissaoId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "posicao": "%s", "comentario": "%s" }
                    """.formatted(posicao, comentario)))
            .andExpect(status().isCreated());
    }

    private void limpar() {
        feedbackRepository.deleteAll();
        notificacaoRepository.deleteAll();
        avaliacaoRepository.deleteAll();
        historicoRepository.deleteAll();
        suporte.limparCadastros();
        atividadeRepository.deleteAll();
    }
}
