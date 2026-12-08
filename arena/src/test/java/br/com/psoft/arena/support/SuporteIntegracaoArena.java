package br.com.psoft.arena.support;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.assertj.core.api.Assertions;
import org.awaitility.Awaitility;
import org.springframework.boot.test.context.TestComponent;

import br.com.psoft.arena.dtos.atividade.AtividadeResponseDto;
import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.dtos.estrategia.EstrategiaAvaliacaoDto;
import br.com.psoft.arena.dtos.estrategia.EstrategiaAvaliacaoResponseDto;
import br.com.psoft.arena.dtos.estudante.EstudanteRequestDTO;
import br.com.psoft.arena.dtos.llm.ConfiguracaoLlmRequestDto;
import br.com.psoft.arena.dtos.turma.TurmaRequestDto;
import br.com.psoft.arena.dtos.turma.TurmaResponseDto;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.estrategia.TipoEstrategia;
import br.com.psoft.arena.models.problema.ProblemaModel;
import br.com.psoft.arena.models.professor.ProfessorModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.estudante.EstudanteRepository;
import br.com.psoft.arena.repositories.professor.ProfessorRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;
import br.com.psoft.arena.services.atividade.AtividadeService;
import br.com.psoft.arena.services.estudante.EstudanteService;
import br.com.psoft.arena.services.estrategia.EstrategiaAvaliacaoService;
import br.com.psoft.arena.services.problema.ProblemaService;
import br.com.psoft.arena.services.professor.ProfessorService;
import br.com.psoft.arena.services.submissao.FilaSubmissao;
import br.com.psoft.arena.services.submissao.SubmissaoService;
import br.com.psoft.arena.services.submissao.reprocessamentoSubmissao.ReprocessamentoSubmissaoService;
import br.com.psoft.arena.services.turma.TurmaService;
import lombok.RequiredArgsConstructor;

/**
 * Suporte aos testes de integração da US19.
 *
 * <p>Monta o cenário completo usando os componentes reais das US1 a US6
 * (professor, turma, estudante, problema, estratégia e atividade) e das US8 a
 * US12 (submissão, fila, avaliação e reprocessamento), sem alterar o código
 * dessas US: todas as dependências são services já expostos por elas.
 *
 * <p>A avaliação não chama o LLM real: o {@link AvaliadorControlavel}, já
 * existente na infraestrutura de testes do projeto, substitui o avaliador
 * padrão no contexto de teste e persiste uma avaliação determinística (nota
 * 8.5). Para simular a falha da avaliação (US10), o código submetido contém o
 * marcador reconhecido por esse avaliador.
 */
@TestComponent
@RequiredArgsConstructor
public class SuporteIntegracaoArena {

    /**
     * Chave mestra AES-256 fictícia, apenas para os testes que criam atividades
     * pelo fluxo real da US6. Não é usada em nenhum ambiente real.
     */
    public static final String CHAVE_MESTRA_PROPRIEDADE =
        "app.criptografia.chave-mestra-base64=Y2hhdmUtZGUtdGVzdGUtMzItYnl0ZXMtYXJlbmEtMDE=";

    /** Marcador reconhecido pelo {@link AvaliadorControlavel} para simular falha na avaliação. */
    public static final String MARCADOR_FALHA = "AVALIACAO_FALHA";

    public static final String CODIGO_VALIDO =
        "public class Solucao { public int somar(int a, int b) { return a + b; } }";

    private static final Duration TEMPO_MAXIMO = Duration.ofSeconds(20);
    private static final String CHAVE_API_FICTICIA = "chave-de-teste-nao-real";

    private final ProfessorService professorService;
    private final TurmaService turmaService;
    private final EstudanteService estudanteService;
    private final ProblemaService problemaService;
    private final EstrategiaAvaliacaoService estrategiaService;
    private final AtividadeService atividadeService;
    private final SubmissaoService submissaoService;
    private final ReprocessamentoSubmissaoService reprocessamentoSubmissaoService;
    private final FilaSubmissao filaSubmissao;
    private final AvaliadorControlavel avaliadorControlavel;

    private final TurmaRepository turmaRepository;
    private final EstudanteRepository estudanteRepository;
    private final ProfessorRepository professorRepository;
    private final AtividadeRepository atividadeRepository;
    private final SubmissaoRepository submissaoRepository;

    /**
     * Identificadores do cenário criado.
     *
     * @param professor        professor responsável pela turma principal.
     * @param outroProfessor   professor responsável pela outra turma.
     * @param turma            turma principal, com o estudante "Carlos".
     * @param outraTurma       turma do outro professor, com a estudante "Maria".
     * @param carlos           estudante da turma principal.
     * @param maria            estudante da outra turma.
     * @param atividade        atividade da turma principal.
     * @param outraAtividade   atividade da outra turma.
     */
    public record Cenario(
        Long professor,
        Long outroProfessor,
        Long turma,
        Long outraTurma,
        Long carlos,
        Long maria,
        Long atividade,
        Long outraAtividade
    ) {
    }

    /**
     * Cria professor, outro professor, duas turmas, três estudantes (Carlos na
     * turma principal, Maria na outra), problema, estratégia e uma atividade em
     * cada turma — tudo pelos services das US1 a US6.
     */
    public Cenario criarCenario() {
        avaliadorControlavel.reiniciar();

        ProfessorModel professor = professorService.criar("Prof. Responsável");
        ProfessorModel outroProfessor = professorService.criar("Prof. Outro");

        TurmaResponseDto turma = turmaService.criar(
            turmaRequest("Turma US19", "US19-T1", professor.getId())
        );
        TurmaResponseDto outraTurma = turmaService.criar(
            turmaRequest("Turma US19 B", "US19-T2", outroProfessor.getId())
        );

        EstudanteModel carlos = estudanteService.criar(
            new EstudanteRequestDTO("Carlos", "2026001", "carlos@arena.psoft.ufcg.edu.br")
        );
        EstudanteModel maria = estudanteService.criar(
            new EstudanteRequestDTO("Maria", "2026002", "maria@arena.psoft.ufcg.edu.br")
        );

        turmaService.adicionarEstudante(turma.getId(), carlos.getMatricula());
        turmaService.adicionarEstudante(outraTurma.getId(), maria.getMatricula());

        ProblemaModel problema = problemaService.criar(
            "Refatoração de módulo",
            "Refatorar um módulo aplicando princípios de projeto.",
            List.of("Calcular a soma de dois números.", "Validar os parâmetros."),
            List.of("Programar para uma interface.", "Evitar acoplamento entre camadas.")
        );

        EstrategiaAvaliacaoResponseDto estrategia = estrategiaService.cadastrar(
            EstrategiaAvaliacaoDto.builder()
                .nome("Análise de acoplamento")
                .tipo(TipoEstrategia.ACOMPLAMENTO_COESAO_PRINCIPIOS)
                .descricao("Avalia acoplamento e coesão.")
                .promptAvaliacao("Avalie o código quanto a acoplamento e coesão.")
                .build()
        );

        return new Cenario(
            professor.getId(),
            outroProfessor.getId(),
            turma.getId(),
            outraTurma.getId(),
            carlos.getId(),
            maria.getId(),
            criarAtividade(turma.getId(), problema.getId(), estrategia.getId(), "Atividade US19"),
            criarAtividade(outraTurma.getId(), problema.getId(), estrategia.getId(), "Atividade US19 B")
        );
    }

    /**
     * Registra uma submissão pelo fluxo real da US8 (registro + enfileiramento +
     * processamento assíncrono) e aguarda o estado final esperado.
     *
     * @param cenario     cenário do teste.
     * @param estudanteId estudante autor.
     * @param codigoFonte código submetido; pode conter {@value #MARCADOR_FALHA}
     *                    para simular falha da avaliação (US10).
     * @param estadoFinal estado final aguardado (CONCLUIDA ou FALHA).
     * @return identificador da submissão.
     */
    public Long submeter(
        Cenario cenario,
        Long estudanteId,
        String codigoFonte,
        StatusSubmissao estadoFinal
    ) {
        return submeter(cenario, estudanteId, cenario.atividade(), codigoFonte, estadoFinal);
    }

    /**
     * Registra uma submissão em uma atividade específica do cenário, pelo fluxo
     * real da US8, e aguarda o estado final.
     */
    public Long submeter(
        Cenario cenario,
        Long estudanteId,
        Long atividadeId,
        String codigoFonte,
        StatusSubmissao estadoFinal
    ) {
        SubmissaoModel submissao = submissaoService.registrar(
            estudanteId,
            atividadeId,
            codigoFonte
        );
        submissaoService.encaminharParaProcessamento(submissao.getId());
        aguardarEstado(submissao.getId(), estadoFinal);

        return submissao.getId();
    }

    /**
     * Submete uma solução e a deixa em {@code FALHA} por uma falha transitória
     * da avaliação, pelo fluxo real da US8/US9/US10: o {@link AvaliadorControlavel}
     * é instruído a falhar apenas na próxima avaliação.
     *
     * <p>Diferente de {@link #submeterNoEstado} com {@code FALHA}, o código
     * enviado continua sendo o código válido do estudante, de modo que o
     * reprocessamento (US12) pode concluir a avaliação com sucesso.
     */
    public Long submeterComFalhaTransitoria(Cenario cenario, Long estudanteId) {
        avaliadorControlavel.falharProximaAvaliacaoCom(
            "Falha transitória simulada na comunicação com o serviço de LLM."
        );

        Long submissaoId = submeter(cenario, estudanteId, CODIGO_VALIDO, StatusSubmissao.FALHA);
        avaliadorControlavel.reiniciar();

        return submissaoId;
    }

    /**
     * Cria uma submissão já concluída, com avaliação persistida pela fila real.
     */
    public Long submeterConcluida(Cenario cenario, Long estudanteId) {
        return submeter(cenario, estudanteId, CODIGO_VALIDO, StatusSubmissao.CONCLUIDA);
    }

    /**
     * Cria uma submissão concluída na atividade do outro professor (turma da Maria).
     */
    public Long submeterConcluidaNaOutraAtividade(Cenario cenario) {
        return submeter(
            cenario,
            cenario.maria(),
            cenario.outraAtividade(),
            CODIGO_VALIDO,
            StatusSubmissao.CONCLUIDA
        );
    }

    /**
     * Cria uma submissão em qualquer estado para a atividade do cenário.
     *
     * <p>Os estados {@code CONCLUIDA} e {@code FALHA} são produzidos pelo fluxo
     * real (fila e avaliação). Os estados intermediários são produzidos pelas
     * próprias transições do modelo (US9), sem enfileirar, para que permaneçam
     * nesse estado durante o teste.
     */
    public Long submeterNoEstado(
        Cenario cenario,
        Long estudanteId,
        StatusSubmissao estado,
        int versao
    ) {
        return submeterNoEstado(cenario, estudanteId, cenario.atividade(), estado, versao);
    }

    /**
     * Cria uma submissão em qualquer estado para uma atividade específica.
     */
    public Long submeterNoEstado(
        Cenario cenario,
        Long estudanteId,
        Long atividadeId,
        StatusSubmissao estado,
        int versao
    ) {
        if (estado == StatusSubmissao.CONCLUIDA) {
            return submeter(cenario, estudanteId, atividadeId, CODIGO_VALIDO, StatusSubmissao.CONCLUIDA);
        }

        if (estado == StatusSubmissao.FALHA) {
            return submeter(
                cenario,
                estudanteId,
                atividadeId,
                CODIGO_VALIDO + " // " + MARCADOR_FALHA,
                StatusSubmissao.FALHA
            );
        }

        EstudanteModel estudante = estudanteRepository.findById(estudanteId).orElseThrow();
        SubmissaoModel submissao = new SubmissaoModel(
            estudante,
            atividadeId,
            CODIGO_VALIDO,
            versao
        );

        if (estado == StatusSubmissao.EM_FILA || estado == StatusSubmissao.PROCESSANDO) {
            submissao.encaminharParaFila();
        }
        if (estado == StatusSubmissao.PROCESSANDO) {
            submissao.iniciarProcessamento();
        }

        return submissaoRepository.save(submissao).getId();
    }

    /**
     * Mapa com uma submissão em cada estado da US9 para a atividade do cenário.
     */
    public Map<StatusSubmissao, Long> submissoesEmCadaEstado(Cenario cenario, Long estudanteId) {
        Map<StatusSubmissao, Long> submissoes = new EnumMap<>(StatusSubmissao.class);
        int versao = 1;

        for (StatusSubmissao estado : StatusSubmissao.values()) {
            submissoes.put(estado, submeterNoEstado(cenario, estudanteId, estado, versao++));
        }

        return submissoes;
    }

    /**
     * Reprocessa uma submissão em falha pelo serviço da US12 e aguarda o estado final.
     */
    public void reprocessar(Cenario cenario, Long submissaoId, StatusSubmissao estadoFinal) {
        reprocessamentoSubmissaoService.reprocessar(cenario.professor(), submissaoId);
        aguardarEstado(submissaoId, estadoFinal);
    }

    /**
     * Cria uma submissão concluída para um estudante, com o código informado,
     * avaliada pelo {@link AvaliadorControlavel} (nota determinística).
     */
    public Long submeterConcluidaComCodigo(Cenario cenario, Long estudanteId, String codigoFonte) {
        return submeter(cenario, estudanteId, codigoFonte, StatusSubmissao.CONCLUIDA);
    }

    /**
     * Cria uma segunda atividade na turma principal do cenário, reaproveitando o
     * problema e a estratégia já cadastrados.
     */
    public Long criarAtividadeNaTurmaPrincipal(Cenario cenario, String titulo) {
        Long problemaId = problemaService.listar().get(0).getId();
        Long estrategiaId = estrategiaService.liestarTodos().get(0).getId();

        return criarAtividade(cenario.turma(), problemaId, estrategiaId, titulo);
    }

    /**
     * Cadastra estudantes adicionais e os associa à turma informada, retornando
     * os ids na ordem das matrículas informadas.
     */
    public List<Long> criarEstudantesNaTurma(Long turmaId, String... matriculas) {
        return Arrays.stream(matriculas)
            .map(matricula -> {
                EstudanteModel estudante = estudanteService.criar(
                    new EstudanteRequestDTO("Estudante " + matricula, matricula,
                        matricula.toLowerCase() + "@arena.psoft.ufcg.edu.br")
                );
                try {
                    turmaService.adicionarEstudante(turmaId, estudante.getMatricula());
                } catch (BusinessRuleException turmaEncerrada) {
                    // Turma encerrada (US4): o estudante fica cadastrado sem vínculo com a turma.
                }

                return estudante.getId();
            })
            .toList();
    }

    /**
     * Cria um professor sem turmas, para exercitar a listagem vazia.
     */
    public Long criarProfessorSemTurmas() {
        return professorService.criar("Prof. Sem Turma").getId();
    }

    /** Remove um estudante da turma pelo fluxo da US5. */
    public void removerEstudanteDaTurma(Long turmaId, String matricula) {
        turmaService.removerEstudante(turmaId, matricula);
    }

    /** Encerra a turma pelo fluxo da US4. */
    public void encerrarTurma(Long turmaId) {
        turmaService.encerrar(turmaId);
    }

    public void aguardarEstado(Long submissaoId, StatusSubmissao estado) {
        Awaitility.await()
            .atMost(TEMPO_MAXIMO)
            .pollInterval(Duration.ofMillis(100))
            .untilAsserted(() -> Assertions.assertThat(
                submissaoRepository.findById(submissaoId).orElseThrow().getStatus()
            ).isEqualTo(estado));
    }

    /**
     * Remove os cadastros na ordem inversa das dependências, isolando os testes.
     * Submissões, avaliações, notificações e feedbacks devem ser removidos pelo
     * próprio teste antes desta chamada.
     */
    public void limparCadastros() {
        filaSubmissao.limpar();
        submissaoRepository.deleteAll();
        atividadeRepository.deleteAll();
        turmaRepository.deleteAll();
        estudanteRepository.deleteAll();
        professorRepository.deleteAll();
    }

    private Long criarAtividade(Long turmaId, Long problemaId, Long estrategiaId, String titulo) {
        AtividadeResponseDto atividade = atividadeService.criar(
            turmaId,
            titulo,
            "Atividade usada nos testes de feedback.",
            LocalDateTime.now().plusDays(7),
            problemaId,
            estrategiaId,
            configuracaoLlm()
        );

        return atividade.getId();
    }

    private TurmaRequestDto turmaRequest(String nome, String codigo, Long professorId) {
        TurmaRequestDto request = new TurmaRequestDto();
        request.setNome(nome);
        request.setCodigo(codigo);
        request.setPeriodoLetivo("2026.2");
        request.setProfessorId(professorId);

        return request;
    }

    private ConfiguracaoLlmRequestDto configuracaoLlm() {
        ConfiguracaoLlmRequestDto configuracao = new ConfiguracaoLlmRequestDto();
        configuracao.setNomeModelo("grok-simulado");
        configuracao.setUrlApi("https://api.grok.com/v1/chat");
        configuracao.setChaveApi(CHAVE_API_FICTICIA);

        return configuracao;
    }
}
