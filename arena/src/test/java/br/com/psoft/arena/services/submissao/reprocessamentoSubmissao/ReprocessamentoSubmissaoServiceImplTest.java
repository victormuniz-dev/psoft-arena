package br.com.psoft.arena.services.submissao.reprocessamentoSubmissao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.test.util.ReflectionTestUtils;

import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.professor.ProfessorModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.services.notificacao.NotificacaoService;
import br.com.psoft.arena.services.submissao.FilaSubmissao;
import br.com.psoft.arena.services.submissao.SubmissaoProcessador;
import br.com.psoft.arena.services.submissao.SubmissaoTransicaoService;

@ExtendWith(MockitoExtension.class)
public class ReprocessamentoSubmissaoServiceImplTest {

    @Mock
    private SubmissaoRepository submissaoRepository;

    @Mock
    private AtividadeRepository atividadeRepository;

    @Mock
    private FilaSubmissao filaSubmissao;

    @Mock
    private SubmissaoProcessador submissaoProcessador;

    @Mock
    private NotificacaoService notificacaoService;

    @Mock
    private SubmissaoTransicaoService submissaoTransicaoService;

    @InjectMocks
    private ReprocessamentoSubmissaoServiceImpl service;

    private SubmissaoModel submissao;
    private AtividadeModel atividade;

    @BeforeEach
    void setUp() {
        ProfessorModel professor = mock(ProfessorModel.class);
        lenient().when(professor.getId()).thenReturn(1L);

        TurmaModel turma = mock(TurmaModel.class);
        lenient().when(turma.getProfessorResponsavel()).thenReturn(professor);

        atividade = mock(AtividadeModel.class);
        lenient().when(atividade.getTurma()).thenReturn(turma);

        EstudanteModel estudante = mock(EstudanteModel.class);
        lenient().when(estudante.getMatricula()).thenReturn("123456759");

        submissao = new SubmissaoModel(estudante, 10L, "print('hello')", 1);
        ReflectionTestUtils.setField(submissao, "id", 50L);
        submissao.encaminharParaFila();
        submissao.iniciarProcessamento();
        submissao.falhar("Erro interno na avaliação");
    }

    @Test
    @DisplayName("Deve reprocessar submissão com status FALHA, preservando código, versão e histórico")
    void deveReprocessarSubmissaoComFalha() {
        int historicoAntes = submissao.getHistorico().size();

        prepararReprocessamento();
        when(filaSubmissao.reservarDrenagem()).thenReturn(true);

        SubmissaoModel resultado = service.reprocessar(1L, 50L);

        assertEquals(50L, resultado.getId());
        assertEquals(1, resultado.getVersao());
        assertEquals("print('hello')", resultado.getCodigoFonte());
        assertEquals(StatusSubmissao.EM_FILA, resultado.getStatus());
        assertEquals(historicoAntes + 1, resultado.getHistorico().size());

        verify(filaSubmissao).enfileirar(50L);
        verify(submissaoProcessador).processarFila();
        verify(notificacaoService).notificarReprocessamento(submissao);
    }

    @Test
    @DisplayName("Não deve reprocessar submissão que não esteja com status FALHA")
    void naoDeveReprocessarSubmissaoQueNaoEstaEmFalha() {
        submissao.reprocessar();
        submissao.iniciarProcessamento();
        submissao.concluir();

        prepararReprocessamento();

        assertThrows(BusinessRuleException.class, () -> service.reprocessar(1L, 50L));

        verify(submissaoRepository, never()).save(any());
        verify(filaSubmissao, never()).enfileirar(any());
        verifyNoInteractions(notificacaoService);
        verifyNoInteractions(submissaoTransicaoService);
    }

    @Test
    @DisplayName("Não deve permitir reprocessamento por professor que não é dono da turma")
    void naoDevePermitirProfessorNaoResponsavel() {
        prepararReprocessamento();

        assertThrows(AcessoNegadoException.class, () -> service.reprocessar(999L, 50L));

        verify(submissaoRepository, never()).save(any());
        verify(filaSubmissao, never()).enfileirar(any());
        verifyNoInteractions(notificacaoService);
        verifyNoInteractions(submissaoTransicaoService);
    }

    @Test
    @DisplayName("Deve remover da fila, liberar a drenagem e marcar FALHA quando o executor rejeitar a tarefa")
    void deveRecuperarQuandoExecutorRejeitaATarefa() {
        prepararReprocessamento();
        when(filaSubmissao.reservarDrenagem()).thenReturn(true);
        doThrow(new TaskRejectedException("fila do executor cheia"))
            .when(submissaoProcessador).processarFila();

        service.reprocessar(1L, 50L);

        verify(filaSubmissao).enfileirar(50L);
        verify(filaSubmissao).remover(50L);
        verify(filaSubmissao).liberarDrenagem();
        verify(submissaoTransicaoService).falhar(eq(50L), contains("fila de processamento"));
        verify(notificacaoService, never()).notificarReprocessamento(any());
    }

    @Test
    @DisplayName("Deve recuperar quando o enfileiramento falhar sem deixar item abandonado")
    void deveRecuperarQuandoEnfileiramentoFalhar() {
        prepararReprocessamento();
        doThrow(new IllegalStateException("fila indisponível"))
            .when(filaSubmissao).enfileirar(50L);

        service.reprocessar(1L, 50L);

        verify(filaSubmissao, never()).remover(anyLong());
        verify(filaSubmissao, never()).reservarDrenagem();
        verify(filaSubmissao, never()).liberarDrenagem();
        verify(submissaoTransicaoService).falhar(eq(50L), anyString());
        verify(notificacaoService, never()).notificarReprocessamento(any());
    }

    @Test
    @DisplayName("Falha ao notificar não deve desfazer o reprocessamento nem perder o item da fila")
    void falhaNotificacaoNaoDesfazReprocessamento() {
        prepararReprocessamento();
        when(filaSubmissao.reservarDrenagem()).thenReturn(true);
        doThrow(new RuntimeException("notificação indisponível"))
            .when(notificacaoService).notificarReprocessamento(any());

        SubmissaoModel resultado = service.reprocessar(1L, 50L);

        assertEquals(StatusSubmissao.EM_FILA, resultado.getStatus());
        verify(filaSubmissao).enfileirar(50L);
        verify(submissaoProcessador).processarFila();
        verify(submissaoTransicaoService, never()).falhar(anyLong(), anyString());
    }

    private void prepararReprocessamento() {
        when(submissaoRepository.findComHistoricoByIdParaAtualizacao(50L))
            .thenReturn(Optional.of(submissao));
        when(atividadeRepository.findById(10L)).thenReturn(Optional.of(atividade));
        lenient().when(submissaoRepository.save(any(SubmissaoModel.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));
    }
}
