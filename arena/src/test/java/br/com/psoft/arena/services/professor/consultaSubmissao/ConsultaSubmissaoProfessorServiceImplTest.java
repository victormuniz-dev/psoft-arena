package br.com.psoft.arena.services.professor.consultaSubmissao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import br.com.psoft.arena.dtos.avaliacao.ResultadoAvaliacaoResponseDto;
import br.com.psoft.arena.dtos.submissao.HistoricoStatusResponseDto;
import br.com.psoft.arena.dtos.submissao.submissaoProfessor.SubmissaoDetalheProfessorResponseDto;
import br.com.psoft.arena.dtos.submissao.submissaoProfessor.SubmissaoProfessorResponseDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.avaliacao.NotaFinal;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.professor.ProfessorModel;
import br.com.psoft.arena.models.submissao.HistoricoStatusSubmissaoModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.professor.ProfessorRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.services.avaliacao.NotasSubmissaoConsulta;
import java.util.Map;

@ExtendWith(MockitoExtension.class)
class ConsultaSubmissaoProfessorServiceImplTest {

    private static final long PROFESSOR_RESPONSAVEL = 1L;
    private static final long PROFESSOR_NAO_RESPONSAVEL = 2L;
    private static final long ATIVIDADE_ID = 100L;
    private static final long OUTRA_ATIVIDADE_ID = 200L;

    @Mock
    private AtividadeRepository atividadeRepository;

    @Mock
    private SubmissaoRepository submissaoRepository;

    @Mock
    private AvaliacaoRepository avaliacaoRepository;

    @Mock
    private ProfessorRepository professorRepository;

    @Mock
    private NotasSubmissaoConsulta notasSubmissaoConsulta;

    @InjectMocks
    private ConsultaSubmissaoProfessorServiceImpl consultaService;

    private AtividadeModel atividade;
    private EstudanteModel carlos;
    private EstudanteModel maria;

    @BeforeEach
    void setUp() {
        ProfessorModel professor = new ProfessorModel("Prof. Giovanni");
        ReflectionTestUtils.setField(professor, "id", PROFESSOR_RESPONSAVEL);

        TurmaModel turma = new TurmaModel("Projeto de Software", "PSOFT", "2026.1", professor);
        ReflectionTestUtils.setField(turma, "id", 50L);

        carlos = new EstudanteModel("Carlos", "124567855", "carlos@exemplo.com");
        ReflectionTestUtils.setField(carlos, "id", 10L);

        maria = new EstudanteModel("Maria", "124256546", "maria@exemplo.com");
        ReflectionTestUtils.setField(maria, "id", 11L);

        atividade = new AtividadeModel(
            "Refatoração de módulo",
            "Descrição da atividade",
            LocalDateTime.now().plusDays(7)
        );
        ReflectionTestUtils.setField(atividade, "id", ATIVIDADE_ID);
        atividade.setTurma(turma);
    }

    @Test
    @DisplayName("Deve listar as submissões da atividade quando o professor é responsável pela turma")
    void deveListarSubmissoesDoProfessorResponsavel() {
        SubmissaoModel primeira = submissaoConcluida(carlos, 10L, 2);
        SubmissaoModel segunda = submissaoEmAndamento(maria, 9L, 1);

        prepararConsulta(PROFESSOR_RESPONSAVEL);
        when(submissaoRepository.findByAtividadeIdOrderByDataHoraSubmissaoDescVersaoDescIdDesc(ATIVIDADE_ID))
            .thenReturn(List.of(primeira, segunda));
        when(notasSubmissaoConsulta.notasDasConcluidas(List.of(10L)))
            .thenReturn(Map.of(10L, new BigDecimal("8.5")));

        List<SubmissaoProfessorResponseDto> resultado =
            consultaService.listarSubmissoes(PROFESSOR_RESPONSAVEL, ATIVIDADE_ID, null);

        assertEquals(2, resultado.size());
        assertEquals(10L, resultado.get(0).id());
        assertEquals(10L, resultado.get(0).estudanteId());
        assertEquals("Carlos", resultado.get(0).estudanteNome());
        assertEquals("124567855", resultado.get(0).estudanteMatricula());
        assertEquals(ATIVIDADE_ID, resultado.get(0).atividadeId());
        assertEquals(2, resultado.get(0).versao());
        assertEquals(StatusSubmissao.CONCLUIDA, resultado.get(0).status());
        assertEquals("Concluída", resultado.get(0).descricaoStatus());
        assertEquals(new BigDecimal("8.5"), resultado.get(0).nota());
    }

    @Test
    @DisplayName("Deve manter a ordem cronológica decrescente devolvida pelo repositório")
    void deveManterOrdenacaoDaMaisRecenteParaAMaisAntiga() {
        SubmissaoModel recente = submissaoEmAndamento(carlos, 20L, 2);
        SubmissaoModel antiga = submissaoEmAndamento(carlos, 19L, 1);

        prepararConsulta(PROFESSOR_RESPONSAVEL);
        when(submissaoRepository.findByAtividadeIdOrderByDataHoraSubmissaoDescVersaoDescIdDesc(ATIVIDADE_ID))
            .thenReturn(List.of(recente, antiga));

        List<SubmissaoProfessorResponseDto> resultado =
            consultaService.listarSubmissoes(PROFESSOR_RESPONSAVEL, ATIVIDADE_ID, null);

        assertEquals(List.of(20L, 19L), resultado.stream().map(SubmissaoProfessorResponseDto::id).toList());
        assertEquals(2, resultado.get(0).versao());
        assertEquals(1, resultado.get(1).versao());
        verify(notasSubmissaoConsulta).notasDasConcluidas(List.of());
    }

    @Test
    @DisplayName("Deve filtrar as submissões pelo status informado")
    void deveFiltrarSubmissoesPorStatus() {
        SubmissaoModel concluida = submissaoConcluida(carlos, 10L, 1);

        prepararConsulta(PROFESSOR_RESPONSAVEL);
        when(submissaoRepository
            .findByAtividadeIdAndStatusOrderByDataHoraSubmissaoDescVersaoDescIdDesc(
                ATIVIDADE_ID,
                StatusSubmissao.CONCLUIDA
            ))
            .thenReturn(List.of(concluida));
        when(notasSubmissaoConsulta.notasDasConcluidas(List.of(10L)))
            .thenReturn(Map.of(10L, new BigDecimal("9.0")));

        List<SubmissaoProfessorResponseDto> resultado = consultaService.listarSubmissoes(
            PROFESSOR_RESPONSAVEL,
            ATIVIDADE_ID,
            StatusSubmissao.CONCLUIDA
        );

        assertEquals(1, resultado.size());
        assertEquals(new BigDecimal("9.0"), resultado.get(0).nota());
        verify(submissaoRepository, never())
            .findByAtividadeIdOrderByDataHoraSubmissaoDescVersaoDescIdDesc(any());
    }

    @Test
    @DisplayName("Deve devolver a nota nula quando a submissão não está concluída")
    void deveDevolverNotaNulaQuandoSubmissaoNaoConcluida() {
        SubmissaoModel emAndamento = submissaoEmAndamento(carlos, 9L, 1);

        prepararConsulta(PROFESSOR_RESPONSAVEL);
        when(submissaoRepository.findByAtividadeIdOrderByDataHoraSubmissaoDescVersaoDescIdDesc(ATIVIDADE_ID))
            .thenReturn(List.of(emAndamento));

        List<SubmissaoProfessorResponseDto> resultado =
            consultaService.listarSubmissoes(PROFESSOR_RESPONSAVEL, ATIVIDADE_ID, null);

        assertEquals(1, resultado.size());
        assertNull(resultado.get(0).nota());
        assertEquals(StatusSubmissao.PROCESSANDO, resultado.get(0).status());
        verify(notasSubmissaoConsulta).notasDasConcluidas(List.of());
    }

    @Test
    @DisplayName("Deve buscar notas apenas das submissões concluídas na listagem mista")
    void deveBuscarNotasApenasDasSubmissoesConcluidas() {
        SubmissaoModel concluida = submissaoConcluida(carlos, 10L, 2);
        SubmissaoModel emFila = submissaoEmFila(maria, 9L, 1);
        SubmissaoModel processando = submissaoEmAndamento(carlos, 8L, 1);

        prepararConsulta(PROFESSOR_RESPONSAVEL);
        when(submissaoRepository.findByAtividadeIdOrderByDataHoraSubmissaoDescVersaoDescIdDesc(ATIVIDADE_ID))
            .thenReturn(List.of(concluida, emFila, processando));
        when(notasSubmissaoConsulta.notasDasConcluidas(List.of(10L)))
            .thenReturn(Map.of(10L, new BigDecimal("7.5")));

        List<SubmissaoProfessorResponseDto> resultado =
            consultaService.listarSubmissoes(PROFESSOR_RESPONSAVEL, ATIVIDADE_ID, null);

        assertEquals(3, resultado.size());
        assertEquals(new BigDecimal("7.5"), resultado.get(0).nota());
        assertNull(resultado.get(1).nota());
        assertNull(resultado.get(2).nota());
        verify(notasSubmissaoConsulta).notasDasConcluidas(List.of(10L));
    }

    @Test
    @DisplayName("Deve devolver lista vazia quando a atividade não possui submissões")
    void deveDevolverListaVaziaSemSubmissoes() {
        prepararConsulta(PROFESSOR_RESPONSAVEL);
        when(submissaoRepository.findByAtividadeIdOrderByDataHoraSubmissaoDescVersaoDescIdDesc(ATIVIDADE_ID))
            .thenReturn(List.of());

        List<SubmissaoProfessorResponseDto> resultado =
            consultaService.listarSubmissoes(PROFESSOR_RESPONSAVEL, ATIVIDADE_ID, null);

        assertTrue(resultado.isEmpty());
        verify(notasSubmissaoConsulta).notasDasConcluidas(List.of());
    }

    @Test
    @DisplayName("Deve recusar a listagem quando o professor não é responsável pela turma")
    void deveRecusarListagemDeProfessorNaoResponsavel() {
        prepararConsulta(PROFESSOR_NAO_RESPONSAVEL);

        assertThrows(
            AcessoNegadoException.class,
            () -> consultaService.listarSubmissoes(PROFESSOR_NAO_RESPONSAVEL, ATIVIDADE_ID, null)
        );
        verify(submissaoRepository, never())
            .findByAtividadeIdOrderByDataHoraSubmissaoDescVersaoDescIdDesc(any());
    }

    @Test
    @DisplayName("Deve recusar o detalhe quando o professor não é responsável pela turma")
    void deveRecusarDetalheDeProfessorNaoResponsavel() {
        prepararConsulta(PROFESSOR_NAO_RESPONSAVEL);

        assertThrows(
            AcessoNegadoException.class,
            () -> consultaService.detalharSubmissao(PROFESSOR_NAO_RESPONSAVEL, ATIVIDADE_ID, 10L)
        );
        verify(submissaoRepository, never()).findById(any());
    }

    @Test
    @DisplayName("Deve retornar 404 quando o professor não existe")
    void deveFalharQuandoProfessorNaoExiste() {
        when(professorRepository.existsById(999L)).thenReturn(false);

        assertThrows(
            ResourceNotFoundException.class,
            () -> consultaService.listarSubmissoes(999L, ATIVIDADE_ID, null)
        );
        verify(atividadeRepository, never()).findById(any());
    }

    @Test
    @DisplayName("Deve retornar 404 quando a atividade não existe")
    void deveFalharQuandoAtividadeNaoExiste() {
        when(professorRepository.existsById(PROFESSOR_RESPONSAVEL)).thenReturn(true);
        when(atividadeRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(
            ResourceNotFoundException.class,
            () -> consultaService.listarSubmissoes(PROFESSOR_RESPONSAVEL, 999L, null)
        );
    }

    @Test
    @DisplayName("Deve detalhar a submissão concluída com o histórico e o resultado disponível")
    void deveDetalharSubmissaoConcluidaComResultado() {
        SubmissaoModel concluida = submissaoConcluida(carlos, 10L, 2);
        AvaliacaoModel avaliacao = avaliacao(concluida, new BigDecimal("8.5"));

        prepararConsulta(PROFESSOR_RESPONSAVEL);
        when(submissaoRepository.findComHistoricoById(10L)).thenReturn(Optional.of(concluida));
        when(avaliacaoRepository.findBySubmissaoId(10L)).thenReturn(Optional.of(avaliacao));

        SubmissaoDetalheProfessorResponseDto detalhe =
            consultaService.detalharSubmissao(PROFESSOR_RESPONSAVEL, ATIVIDADE_ID, 10L);

        assertNotNull(detalhe);
        assertEquals(10L, detalhe.id());
        assertEquals("Carlos", detalhe.estudanteNome());
        assertEquals("124567855", detalhe.estudanteMatricula());
        assertEquals("Refatoração de módulo", detalhe.atividadeTitulo());
        assertEquals(2, detalhe.versao());
        assertEquals(StatusSubmissao.CONCLUIDA, detalhe.status());
        assertEquals("public class Solucao { }", detalhe.codigoFonte());
        assertEquals(
            List.of(
                StatusSubmissao.SUBMETIDA,
                StatusSubmissao.EM_FILA,
                StatusSubmissao.PROCESSANDO,
                StatusSubmissao.CONCLUIDA
            ),
            detalhe.historico().stream().map(HistoricoStatusResponseDto::getStatus).toList()
        );

        ResultadoAvaliacaoResponseDto resultado = detalhe.resultado();
        assertNotNull(resultado);
        assertTrue(resultado.disponivel());
        assertEquals(StatusSubmissao.CONCLUIDA, resultado.situacao());
        assertEquals(new BigDecimal("8.5"), resultado.nota());
        assertEquals("Código coeso", resultado.justificativa());
        assertEquals("Boa estrutura", resultado.evidencias());
    }

    @Test
    @DisplayName("Deve detalhar a submissão sem resultado quando ela não está concluída")
    void deveDetalharSubmissaoSemResultadoQuandoNaoConcluida() {
        SubmissaoModel emAndamento = submissaoEmAndamento(carlos, 9L, 1);

        prepararConsulta(PROFESSOR_RESPONSAVEL);
        when(submissaoRepository.findComHistoricoById(9L)).thenReturn(Optional.of(emAndamento));

        SubmissaoDetalheProfessorResponseDto detalhe =
            consultaService.detalharSubmissao(PROFESSOR_RESPONSAVEL, ATIVIDADE_ID, 9L);

        assertNull(detalhe.resultado());
        assertEquals(StatusSubmissao.PROCESSANDO, detalhe.status());
        verify(avaliacaoRepository, never()).findBySubmissaoId(any());
    }

    @Test
    @DisplayName("Deve expor resultado indisponível quando a submissão concluída não possui avaliação")
    void deveExporResultadoIndisponivelQuandoConcluidaSemAvaliacao() {
        SubmissaoModel concluida = submissaoConcluida(carlos, 10L, 1);

        prepararConsulta(PROFESSOR_RESPONSAVEL);
        when(submissaoRepository.findComHistoricoById(10L)).thenReturn(Optional.of(concluida));
        when(avaliacaoRepository.findBySubmissaoId(10L)).thenReturn(Optional.empty());

        SubmissaoDetalheProfessorResponseDto detalhe =
            consultaService.detalharSubmissao(PROFESSOR_RESPONSAVEL, ATIVIDADE_ID, 10L);

        assertNotNull(detalhe.resultado());
        assertTrue(!detalhe.resultado().disponivel());
        assertEquals(StatusSubmissao.CONCLUIDA, detalhe.resultado().situacao());
        assertNull(detalhe.resultado().nota());
        assertTrue(detalhe.resultado().mensagem().contains("não foi encontrada"));
    }

    @Test
    @DisplayName("Não deve expor avaliação persistida de submissão que terminou em falha")
    void naoDeveExporAvaliacaoDeSubmissaoComFalha() {
        SubmissaoModel falha = new SubmissaoModel(
            carlos,
            ATIVIDADE_ID,
            "public class Solucao { }",
            2
        );
        ReflectionTestUtils.setField(falha, "id", 12L);
        falha.encaminharParaFila();
        falha.iniciarProcessamento();
        falha.falhar("Falha depois da avaliação");

        prepararConsulta(PROFESSOR_RESPONSAVEL);
        when(submissaoRepository.findComHistoricoById(12L)).thenReturn(Optional.of(falha));

        SubmissaoDetalheProfessorResponseDto detalhe =
            consultaService.detalharSubmissao(PROFESSOR_RESPONSAVEL, ATIVIDADE_ID, 12L);

        assertNull(detalhe.resultado());
        assertEquals(StatusSubmissao.FALHA, detalhe.status());
        verify(avaliacaoRepository, never()).findBySubmissaoId(any());
    }

    @Test
    @DisplayName("Deve retornar 404 quando a submissão pertence a outra atividade")
    void deveFalharQuandoSubmissaoPertenceAOutraAtividade() {
        SubmissaoModel deOutraAtividade = submissaoConcluida(carlos, 30L, 1);
        ReflectionTestUtils.setField(deOutraAtividade, "atividadeId", OUTRA_ATIVIDADE_ID);

        prepararConsulta(PROFESSOR_RESPONSAVEL);
        when(submissaoRepository.findComHistoricoById(30L)).thenReturn(Optional.of(deOutraAtividade));

        assertThrows(
            ResourceNotFoundException.class,
            () -> consultaService.detalharSubmissao(PROFESSOR_RESPONSAVEL, ATIVIDADE_ID, 30L)
        );
    }

    @Test
    @DisplayName("Deve retornar 404 quando a submissão não existe")
    void deveFalharQuandoSubmissaoNaoExiste() {
        prepararConsulta(PROFESSOR_RESPONSAVEL);
        when(submissaoRepository.findComHistoricoById(999L)).thenReturn(Optional.empty());

        assertThrows(
            ResourceNotFoundException.class,
            () -> consultaService.detalharSubmissao(PROFESSOR_RESPONSAVEL, ATIVIDADE_ID, 999L)
        );
    }

    private void prepararConsulta(Long professorId) {
        when(professorRepository.existsById(professorId)).thenReturn(true);
        when(atividadeRepository.findById(ATIVIDADE_ID)).thenReturn(Optional.of(atividade));
    }

    private SubmissaoModel submissaoConcluida(
        EstudanteModel estudante,
        Long submissaoId,
        int versao
    ) {
        SubmissaoModel submissao = new SubmissaoModel(
            estudante,
            ATIVIDADE_ID,
            "public class Solucao { }",
            versao
        );
        ReflectionTestUtils.setField(submissao, "id", submissaoId);
        submissao.encaminharParaFila();
        submissao.iniciarProcessamento();
        submissao.concluir();

        return submissao;
    }

    private SubmissaoModel submissaoEmFila(
        EstudanteModel estudante,
        Long submissaoId,
        int versao
    ) {
        SubmissaoModel submissao = new SubmissaoModel(
            estudante,
            ATIVIDADE_ID,
            "public class Solucao { }",
            versao
        );
        ReflectionTestUtils.setField(submissao, "id", submissaoId);
        submissao.encaminharParaFila();

        return submissao;
    }

    private SubmissaoModel submissaoEmAndamento(
        EstudanteModel estudante,
        Long submissaoId,
        int versao
    ) {
        SubmissaoModel submissao = new SubmissaoModel(
            estudante,
            ATIVIDADE_ID,
            "public class Solucao { }",
            versao
        );
        ReflectionTestUtils.setField(submissao, "id", submissaoId);
        submissao.encaminharParaFila();
        submissao.iniciarProcessamento();

        return submissao;
    }

    private AvaliacaoModel avaliacao(SubmissaoModel submissao, BigDecimal nota) {
        AvaliacaoModel avaliacao = new AvaliacaoModel(
            submissao,
            new NotaFinal(nota, "Boa estrutura", "Código coeso")
        );
        ReflectionTestUtils.setField(avaliacao, "id", 500L);

        return avaliacao;
    }
}
