package br.com.psoft.arena.services.submissao.reprocessamentoSubmissao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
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

        when(submissaoRepository.findComHistoricoById(50L)).thenReturn(Optional.of(submissao));
        when(atividadeRepository.findById(10L)).thenReturn(Optional.of(atividade));
        when(submissaoRepository.save(any(SubmissaoModel.class))).thenAnswer(inv -> inv.getArgument(0));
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

        when(submissaoRepository.findComHistoricoById(50L)).thenReturn(Optional.of(submissao));
        when(atividadeRepository.findById(10L)).thenReturn(Optional.of(atividade));

        assertThrows(BusinessRuleException.class, () -> service.reprocessar(1L, 50L));

        verify(submissaoRepository, never()).save(any());
        verify(filaSubmissao, never()).enfileirar(any());
    }

    @Test
    @DisplayName("Não deve permitir reprocessamento por professor que não é dono da turma")
    void naoDevePermitirProfessorNaoResponsavel() {
        when(submissaoRepository.findComHistoricoById(50L)).thenReturn(Optional.of(submissao));
        when(atividadeRepository.findById(10L)).thenReturn(Optional.of(atividade));

        assertThrows(AcessoNegadoException.class, () -> service.reprocessar(999L, 50L));

        verify(submissaoRepository, never()).save(any());
        verify(filaSubmissao, never()).enfileirar(any());
        verifyNoInteractions(notificacaoService);
    }

}
