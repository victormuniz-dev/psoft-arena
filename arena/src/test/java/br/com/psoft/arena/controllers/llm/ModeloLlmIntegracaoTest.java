package br.com.psoft.arena.controllers.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

import br.com.psoft.arena.client.*;
import br.com.psoft.arena.dtos.llm.ConfiguracaoLlmRequestDto;
import br.com.psoft.arena.exception.LLMIndisponivelException;
import br.com.psoft.arena.models.estrategia.*;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.llm.*;
import br.com.psoft.arena.models.problema.ProblemaModel;
import br.com.psoft.arena.models.professor.ProfessorModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.estrategia.EstrategiaAvaliacaoRepository;
import br.com.psoft.arena.repositories.estudante.EstudanteRepository;
import br.com.psoft.arena.repositories.llm.*;
import br.com.psoft.arena.repositories.problema.ProblemaRepository;
import br.com.psoft.arena.repositories.professor.ProfessorRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;
import br.com.psoft.arena.services.atividade.AtividadeService;
import br.com.psoft.arena.services.criptografia.CriptografiaService;
import br.com.psoft.arena.services.turma.TurmaService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;

@SpringBootTest(properties = "app.criptografia.chave-mestra-base64=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@AutoConfigureMockMvc
class ModeloLlmIntegracaoTest {
    @TestConfiguration
    static class AvaliacaoRealConfig {
        // Nesta suíte a fila deve usar a US10 real; somente o cliente externo é simulado.
        @Bean
        static BeanFactoryPostProcessor selecionarAvaliadorDeProducao() {
            return fabrica -> {
                fabrica.getBeanDefinition("avaliadorControlavel").setPrimary(false);
                fabrica.getBeanDefinition("avaliadorSubmissaoPadrao").setPrimary(true);
            };
        }
    }

    private static final String CHAVE = "segredo-ficticio-us18";
    private static final String DADOS = """
            {"nomeModelo":"adicional","urlApi":"https://llm.example/v1","chaveApi":"segredo-ficticio-us18"}
            """;
    @Autowired MockMvc mvc;
    @Autowired ProfessorRepository professores;
    @Autowired TurmaRepository turmas;
    @Autowired ProblemaRepository problemas;
    @Autowired EstrategiaAvaliacaoRepository estrategias;
    @Autowired EstudanteRepository estudantes;
    @Autowired SubmissaoRepository submissoes;
    @Autowired AvaliacaoRepository avaliacoes;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired ModeloLlmRepository modelos;
    @Autowired TentativaLlmRepository tentativas;
    @Autowired AtividadeService atividades;
    @Autowired TurmaService turmaService;
    @Autowired CriptografiaService criptografia;
    @MockitoBean LLMClient llm;
    private final ObjectMapper json = new ObjectMapper();
    private Long professor;
    private String catalogo;

    @BeforeEach
    void preparar() {
        professor = professores.save(new ProfessorModel("Docente fictício")).getId();
        catalogo = "/professores/" + professor + "/modelos-llm";
    }

    @ParameterizedTest
    @ValueSource(strings = {"nomeModelo", "urlApi", "chaveApi"})
    void rejeitaCampoObrigatorioAusente(String campo) throws Exception {
        var dados = json.readTree(DADOS).deepCopy();
        ((com.fasterxml.jackson.databind.node.ObjectNode) dados).remove(campo);
        mvc.perform(post(catalogo).contentType("application/json").content(dados.toString()))
                .andExpect(status().isBadRequest()).andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString(CHAVE))));
    }

    @Test
    void validaUrlSemEcoarCredenciais() throws Exception {
        mvc.perform(post(catalogo).contentType("application/json").content(DADOS.replace("llm.example", CHAVE + "@llm.example")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(CHAVE))));
    }

    @Test
    void cadastroEdicaoRotacaoEPermissoes() throws Exception {
        long id = cadastrar();
        String item = catalogo + "/" + id;
        mvc.perform(get(catalogo)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].chaveApi").doesNotExist()).andExpect(jsonPath("$[0].chaveApiCriptografada").doesNotExist());
        String cifrada = modelos.findById(id).orElseThrow().getChaveApiCriptografada();
        assertThat(cifrada).isNotEqualTo(CHAVE);
        assertThat(criptografia.descriptografar(cifrada)).isEqualTo(CHAVE);
        mvc.perform(put(item).contentType("application/json").content("""
                {"nomeModelo":"novo","urlApi":"https://llm.example/v1"}
                """)).andExpect(status().isOk()).andExpect(jsonPath("$.nomeModelo").value("novo"));
        assertThat(modelos.findById(id).orElseThrow().getChaveApiCriptografada()).isEqualTo(cifrada);
        mvc.perform(put(item).contentType("application/json").content(DADOS.replace(CHAVE, "outra-chave-ficticia")))
                .andExpect(status().isOk());
        assertThat(criptografia.descriptografar(modelos.findById(id).orElseThrow().getChaveApiCriptografada()))
                .isEqualTo("outra-chave-ficticia");
        long outro = professores.save(new ProfessorModel("Outro")).getId();
        String catalogoOutro = "/professores/" + outro + "/modelos-llm";
        mvc.perform(get(catalogoOutro)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete(catalogoOutro + "/" + id)).andExpect(status().isForbidden());
        mvc.perform(get(item)).andExpect(status().isOk()).andExpect(jsonPath("$.chaveApi").doesNotExist());
        mvc.perform(delete(item)).andExpect(status().isNoContent());
        mvc.perform(get(item)).andExpect(status().isNotFound());
    }

    @Test
    void compartilhaModeloSemRemoverPadraoOuCadastro() throws Exception {
        var turma = turma();
        String a = configuracoes(atividade(turma));
        String b = configuracoes(atividade(turma));
        long id = cadastrar();
        long padrao = json.readTree(mvc.perform(get(a)).andReturn().getResponse().getContentAsString()).get(0).get("id").asLong();
        mvc.perform(delete(a + "/configuracoes/" + padrao)).andExpect(status().isUnprocessableEntity());
        long vinculo = adicionar(a, id);
        adicionar(b, id);
        mvc.perform(post(a + "/" + id)).andExpect(status().isUnprocessableEntity());
        mvc.perform(post(a + "/999999")).andExpect(status().isNotFound());
        mvc.perform(delete(catalogo + "/" + id)).andExpect(status().isUnprocessableEntity());
        long outro = professores.save(new ProfessorModel("Outro")).getId();
        mvc.perform(delete(a.replace("/professores/" + professor, "/professores/" + outro) + "/configuracoes/" + vinculo))
                .andExpect(status().isForbidden());
        mvc.perform(delete(a + "/configuracoes/" + vinculo)).andExpect(status().isNoContent());
        mvc.perform(get(a)).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].padrao").value(true));
        mvc.perform(get(b)).andExpect(jsonPath("$.length()").value(2)).andExpect(jsonPath("$[*].chaveApi").isEmpty());
        mvc.perform(get(catalogo + "/" + id)).andExpect(status().isOk());
        adicionar(a, id);
    }

    @Test
    void bancoImpedeRemocaoDiretaDoPadrao() {
        long atividadeId = atividade(turma());
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbc.update(
                "update tb_configuracao_llm set removida = true where atividade_id = ? and padrao", atividadeId))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    void diferenciaCadastrosHomonimosMesmoDepoisDaExclusao() throws Exception {
        String rota = configuracoes(atividade(turma()));
        long a = cadastrar();
        long b = cadastrar();
        long primeiro = adicionar(rota, a);
        long segundo = adicionar(rota, b);
        mvc.perform(delete(rota + "/configuracoes/" + primeiro)).andExpect(status().isNoContent());
        mvc.perform(delete(catalogo + "/" + a)).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select modelo_cadastro_id from tb_configuracao_llm where id = ?",
                Long.class, primeiro)).isEqualTo(a);
        assertThat(jdbc.queryForObject("select modelo_cadastro_id from tb_configuracao_llm where id = ?",
                Long.class, segundo)).isEqualTo(b);
        mvc.perform(get(rota)).andExpect(jsonPath("$[?(@.modeloId == %d)]".formatted(b)).isNotEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://outro.example/v1", "https://llm.example:8443/v1", "https://llm.example/outro"})
    void mudarDestinoExigeCredencialDiferente(String destino) throws Exception {
        long id = cadastrar();
        String item = catalogo + "/" + id;
        String original = modelos.findById(id).orElseThrow().getChaveApiCriptografada();
        String novo = DADOS.replace("https://llm.example/v1", destino);
        var semChave = (com.fasterxml.jackson.databind.node.ObjectNode) json.readTree(novo);
        semChave.remove("chaveApi");
        for (String invalido : List.of(semChave.toString(), novo)) {
            mvc.perform(put(item).contentType("application/json").content(invalido))
                    .andExpect(status().isUnprocessableEntity());
            var mantido = modelos.findById(id).orElseThrow();
            assertThat(mantido.getUrlApi()).isEqualTo("https://llm.example/v1");
            assertThat(mantido.getChaveApiCriptografada()).isEqualTo(original);
        }
        mvc.perform(put(item).contentType("application/json").content(novo.replace(CHAVE, "nova-ficticia")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.urlApi").value(destino));
        assertThat(criptografia.descriptografar(modelos.findById(id).orElseThrow().getChaveApiCriptografada()))
                .isEqualTo("nova-ficticia");
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://localhost/v1", "https://127.0.0.1/v1", "https://llm.example/v1#privado",
            "https://llm.example/segredo-ficticio-us18", "https://llm.example/v1?chave=segredo-ficticio-us18"})
    void catalogoRecusaUrlInsegura(String url) throws Exception {
        mvc.perform(post(catalogo).contentType("application/json").content(DADOS.replace("https://llm.example/v1", url)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(CHAVE))));
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void registraFalhaParcialReprocessaEPreservaHistoricoAposExcluirModelo(CapturedOutput saida) throws Exception {
        var turma = turma();
        var estudante = estudantes.save(new EstudanteModel("Aluno", "US18", "us18@example.org"));
        turmaService.adicionarEstudante(turma.getId(), estudante.getMatricula());
        long atividade = atividade(turma);
        String configuracoes = configuracoes(atividade);
        long modeloId = cadastrar();
        long vinculo = adicionar(configuracoes, modeloId);
        AtomicBoolean falhar = new AtomicBoolean(true);
        List<String> prompts = new CopyOnWriteArrayList<>();
        when(llm.avaliar(any(), any())).thenAnswer(inv -> {
            ConfiguracaoLlmModel config = inv.getArgument(0);
            prompts.add(inv.getArgument(1));
            if (config.isPadrao() && falhar.get()) {
                throw new LLMIndisponivelException(CHAVE, new RuntimeException(CHAVE), TipoFalhaLlm.ERRO_API);
            }
            // A média direta de 8,05 e 6,04 seria 7,045; a das notas registradas é 7,05.
            return new RespostaLLM(config.isPadrao() ? 8.05 : 6.04, "Evidência", "Justificativa");
        });
        var envio = mvc.perform(post("/submissoes").contentType("application/json").content("""
                {"estudanteId":%d,"atividadeId":%d,"codigoFonte":"public class Solucao {}"}
                """.formatted(estudante.getId(), atividade))).andExpect(status().isCreated()).andReturn();
        String location = envio.getResponse().getHeader("Location");
        long submissao = Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
        aguardar(submissao, StatusSubmissao.FALHA);
        var primeira = tentativas.findBySubmissaoIdOrderById(submissao);
        assertThat(primeira).hasSize(2).extracting(TentativaLlmModel::getTipoFalha)
                .containsExactlyInAnyOrder(null, TipoFalhaLlm.ERRO_API);
        var falha = primeira.stream().filter(t -> t.getTipoFalha() != null).findFirst().orElseThrow();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbc.update(
                "update tb_tentativa_llm set nota = 5 where id = ?", falha.getId()))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        assertThat(primeira).filteredOn(t -> t.getTipoFalha() == null).singleElement()
                .satisfies(t -> assertThat(t.getNota()).isEqualByComparingTo("6.0"));
        assertThat(avaliacoes.existsBySubmissaoId(submissao)).isFalse();
        assertThat(saida.getAll()).doesNotContain(CHAVE);
        mvc.perform(get("/submissoes/estudante/{e}/{s}/resultado", estudante.getId(), submissao))
                .andExpect(jsonPath("$.disponivel").value(false));
        falhar.set(false);
        mvc.perform(post("/api/professor/{p}/submissoes/{s}/reprocessar", professor, submissao)).andExpect(status().isAccepted());
        aguardar(submissao, StatusSubmissao.CONCLUIDA);
        assertThat(prompts).hasSize(4).containsOnly(prompts.get(0));
        var historico = tentativas.findBySubmissaoIdOrderById(submissao);
        assertThat(historico).hasSize(4);
        assertThat(historico.stream().map(TentativaLlmModel::getRodada).distinct()).hasSize(2);
        mvc.perform(put(catalogo + "/" + modeloId).contentType("application/json").content(DADOS.replace("adicional", "renomeado")))
                .andExpect(status().isOk());
        mvc.perform(delete(configuracoes + "/configuracoes/" + vinculo)).andExpect(status().isNoContent());
        mvc.perform(delete(catalogo + "/" + modeloId)).andExpect(status().isNoContent());
        var finalizada = avaliacoes.findBySubmissaoId(submissao).orElseThrow();
        assertThat(finalizada.getNotaFinal().getNota()).isEqualByComparingTo("7.1");
        assertThat(finalizada.getResultados()).extracting(r -> r.getNota().toPlainString())
                .containsExactlyInAnyOrder("8.1", "6.0");
        assertThat(historico).filteredOn(t -> t.getTipoFalha() == null)
                .extracting(t -> t.getNota().toPlainString()).containsExactlyInAnyOrder("6.0", "8.1", "6.0");
        var adicional = finalizada.getResultados().stream().filter(r -> !r.getLlm().isPadrao()).findFirst().orElseThrow();
        var dto = br.com.psoft.arena.dtos.resultado.ResultadoLLMResponseDto.de(adicional);
        assertThat(dto.configuracaoId()).isEqualTo(vinculo);
        assertThat(dto.modeloCadastroId()).isEqualTo(modeloId);
        assertThat(adicional.getUrlApiUtilizada()).isEqualTo("https://llm.example/v1");
        assertThat(finalizada.getResultados()).extracting(r -> r.getNomeModelo()).containsExactlyInAnyOrder("padrao", "adicional");
        assertThat(tentativas.findBySubmissaoIdOrderById(submissao)).hasSize(4);
    }

    private void aguardar(long submissao, StatusSubmissao estado) {
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                assertThat(submissoes.findById(submissao).orElseThrow().getStatus()).isEqualTo(estado));
    }

    private long cadastrar() throws Exception {
        var resposta = mvc.perform(post(catalogo).contentType("application/json").content(DADOS))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.chaveConfigurada").value(true))
                .andExpect(jsonPath("$.chaveApi").doesNotExist()).andReturn();
        return id(resposta);
    }

    @Test
    void swaggerDocumentaOperacoesSemChaveNoEsquemaDeResposta() throws Exception {
        var resultado = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn();
        var documento = json.readTree(resultado.getResponse().getContentAsByteArray());
        String base = "/professores/{professorId}";
        var caminhos = documento.get("paths");
        assertThat(caminhos.get(base + "/modelos-llm").has("post")).isTrue();
        assertThat(caminhos.get(base + "/modelos-llm").has("get")).isTrue();
        var item = caminhos.get(base + "/modelos-llm/{modeloId}");
        assertThat(item.has("put") && item.has("get") && item.has("delete")).isTrue();
        String configuracoes = base + "/atividades/{atividadeId}/modelos-llm";
        assertThat(caminhos.get(configuracoes).has("get")).isTrue();
        assertThat(caminhos.get(configuracoes + "/{modeloId}").has("post")).isTrue();
        assertThat(caminhos.get(configuracoes + "/configuracoes/{configuracaoId}").has("delete")).isTrue();
        var campos = documento.at("/components/schemas/ModeloLlmResponseDto/properties");
        assertThat(campos.has("nomeModelo")).isTrue();
        assertThat(campos.has("chaveApi") || campos.has("chaveApiCriptografada")).isFalse();
    }

    private long adicionar(String configuracoes, long id) throws Exception {
        return id(mvc.perform(post(configuracoes + "/" + id)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.padrao").value(false)).andExpect(jsonPath("$.modeloId").value(id)).andReturn());
    }

    private long id(MvcResult resultado) throws Exception {
        return json.readTree(resultado.getResponse().getContentAsByteArray()).get("id").longValue();
    }

    private String configuracoes(long atividade) {
        return "/professores/" + professor + "/atividades/" + atividade + "/modelos-llm";
    }

    private TurmaModel turma() {
        return turmas.save(new TurmaModel("Turma", UUID.randomUUID().toString(), "2026.2", professores.findById(professor).orElseThrow()));
    }

    private long atividade(TurmaModel turma) {
        var problema = problemas.save(new ProblemaModel("Exemplo", "Descrição", List.of("RF"), List.of("RP")));
        var estrategia = estrategias.save(EstrategiaAvaliacaoModel.builder().nome("Análise").tipo(TipoEstrategia.CODE_SMELL)
                .descricao("Estática").promptAvaliacao("Avalie a solução").build());
        var padrao = new ConfiguracaoLlmRequestDto();
        padrao.setNomeModelo("padrao");
        padrao.setUrlApi("https://padrao.example/v1");
        padrao.setChaveApi("chave-padrao-ficticia");
        return atividades.criar(turma.getId(), "Lista", "Descrição", LocalDateTime.now().plusDays(1),
                problema.getId(), estrategia.getId(), padrao).getId();
    }
}
