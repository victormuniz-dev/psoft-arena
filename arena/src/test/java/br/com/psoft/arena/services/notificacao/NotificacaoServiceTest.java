package br.com.psoft.arena.services.notificacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import br.com.psoft.arena.dtos.notificacao.NotificacaoResponseDto;
import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.notificacao.NotificacaoModel;
import br.com.psoft.arena.models.submissao.HistoricoStatusSubmissaoModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.estudante.EstudanteRepository;
import br.com.psoft.arena.repositories.notificacao.NotificacaoRepository;

@ExtendWith(MockitoExtension.class)
class NotificacaoServiceTest {

    @Mock
    private NotificacaoRepository notificacaoRepository;

    @Mock
    private EstudanteRepository estudanteRepository;

    @Mock
    private AvaliacaoRepository avaliacaoRepository;

    @Mock
    private NotificacaoReconciliacaoService reconciliacaoService;

    private NotificacaoService notificacaoService;

    private EstudanteModel estudante;
    private SubmissaoModel submissao;

    @BeforeEach
    void setUp() {
        notificacaoService = new NotificacaoService(
            notificacaoRepository,
            estudanteRepository,
            avaliacaoRepository,
            reconciliacaoService
        );

        estudante = new EstudanteModel("Estudante Teste", "2026001", "teste@email.com");
        ReflectionTestUtils.setField(estudante, "id", 1L);

        submissao = new SubmissaoModel(estudante, 10L, "public class Code {}", 1);
        ReflectionTestUtils.setField(submissao, "id", 100L);
    }

    @Test
    void deveCriarNotificacaoQuandoSubmissaoConcluidaEComAvaliacao() {
        concluir(submissao);
        HistoricoStatusSubmissaoModel evento = ultimoEvento(submissao);

        when(avaliacaoRepository.existsBySubmissaoId(100L)).thenReturn(true);
        when(notificacaoRepository.findByEventoId(evento.getEventoId()))
            .thenReturn(Optional.empty());
        when(notificacaoRepository.save(any(NotificacaoModel.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        NotificacaoModel notificacao = notificacaoService.notificarResultadoDisponivel(submissao);

        assertThat(notificacao).isNotNull();
        assertThat(notificacao.getEstudante()).isEqualTo(estudante);
        assertThat(notificacao.getSubmissao()).isEqualTo(submissao);
        assertThat(notificacao.getStatus()).isEqualTo(StatusSubmissao.CONCLUIDA);
        assertThat(notificacao.getVersaoSubmissao()).isEqualTo(1);
        assertThat(notificacao.getEventoId()).isEqualTo(evento.getEventoId());
        assertThat(notificacao.getMensagem()).contains("100", "versão 1", "atividade #10", "concluída");
        verify(notificacaoRepository, times(1)).save(any(NotificacaoModel.class));
    }

    @Test
    void deveRejeitarNotificacaoQuandoSubmissaoNaoConcluida() {
        assertThatThrownBy(() -> notificacaoService.notificarResultadoDisponivel(submissao))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("Somente submissões concluídas");

        verifyNoInteractions(avaliacaoRepository);
        verifyNoInteractions(notificacaoRepository);
    }

    @Test
    void deveRejeitarNotificacaoQuandoNaoExisteAvaliacaoPersistida() {
        concluir(submissao);

        when(avaliacaoRepository.existsBySubmissaoId(100L)).thenReturn(false);

        assertThatThrownBy(() -> notificacaoService.notificarResultadoDisponivel(submissao))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("sem avaliação persistida");

        verify(avaliacaoRepository, times(1)).existsBySubmissaoId(100L);
        verify(notificacaoRepository, never()).save(any(NotificacaoModel.class));
    }

    @Test
    void naoDeveDuplicarNotificacaoAoRepetirOperacaoParaOMesmoEvento() {
        concluir(submissao);
        HistoricoStatusSubmissaoModel evento = ultimoEvento(submissao);

        NotificacaoModel existente = new NotificacaoModel(
            estudante,
            submissao,
            StatusSubmissao.CONCLUIDA,
            "Mensagem existente",
            evento.getDataHora(),
            evento.getEventoId(),
            submissao.getVersao()
        );

        when(avaliacaoRepository.existsBySubmissaoId(100L)).thenReturn(true);
        when(notificacaoRepository.findByEventoId(evento.getEventoId()))
            .thenReturn(Optional.of(existente));

        NotificacaoModel resultado = notificacaoService.notificarResultadoDisponivel(submissao);

        assertThat(resultado).isEqualTo(existente);
        verify(notificacaoRepository, never()).save(any());
    }

    @Test
    void deveCriarNotificacoesDistintasParaTransicoesDiferentesDaMesmaSubmissao() {
        submissao.encaminharParaFila();
        submissao.iniciarProcessamento();
        submissao.falhar("Erro interno na avaliação");

        String eventoFalha = ultimoEvento(submissao).getEventoId();

        when(notificacaoRepository.findByEventoId(anyString())).thenReturn(Optional.empty());
        when(notificacaoRepository.save(any(NotificacaoModel.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        NotificacaoModel falha = notificacaoService.notificarFalha(submissao);

        submissao.reprocessar();
        String eventoReprocessamento = ultimoEvento(submissao).getEventoId();

        NotificacaoModel reprocessamento = notificacaoService.notificarReprocessamento(submissao);

        assertThat(falha.getStatus()).isEqualTo(StatusSubmissao.FALHA);
        assertThat(falha.getEventoId()).isEqualTo(eventoFalha);
        assertThat(falha.getMensagem()).contains("falha", "reprocessamento");
        assertThat(reprocessamento.getStatus()).isEqualTo(StatusSubmissao.EM_FILA);
        assertThat(reprocessamento.getEventoId()).isEqualTo(eventoReprocessamento);
        assertThat(reprocessamento.getMensagem()).contains("reprocessada");
        assertThat(eventoFalha).isNotEqualTo(eventoReprocessamento);
        verify(notificacaoRepository, times(2)).save(any(NotificacaoModel.class));
    }

    @Test
    void deveRejeitarNotificacaoDeFalhaQuandoSubmissaoNaoEstaEmFalha() {
        assertThatThrownBy(() -> notificacaoService.notificarFalha(submissao))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("com falha");

        verifyNoInteractions(notificacaoRepository);
    }

    @Test
    void deveRejeitarNotificacaoDeReprocessamentoQuandoSubmissaoNaoEstaEmFila() {
        concluir(submissao);

        assertThatThrownBy(() -> notificacaoService.notificarReprocessamento(submissao))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("reenfileiradas");

        verifyNoInteractions(notificacaoRepository);
    }

    @Test
    void deveListarNotificacoesDoEstudanteEExporStatusEVersao() {
        when(estudanteRepository.existsById(1L)).thenReturn(true);

        NotificacaoModel notif = new NotificacaoModel(
            estudante,
            submissao,
            StatusSubmissao.CONCLUIDA,
            "Mensagem 1",
            LocalDateTime.now(),
            "evento-1",
            1
        );
        when(notificacaoRepository.findByEstudanteIdOrderByDataHoraDesc(1L))
            .thenReturn(List.of(notif));

        List<NotificacaoResponseDto> resultado = notificacaoService.listarPorEstudante(1L);

        assertThat(resultado).hasSize(1);
        assertThat(resultado.get(0).submissaoId()).isEqualTo(100L);
        assertThat(resultado.get(0).status()).isEqualTo(StatusSubmissao.CONCLUIDA);
        assertThat(resultado.get(0).versao()).isEqualTo(1);
        assertThat(resultado.get(0).mensagem()).isEqualTo("Mensagem 1");
        verify(reconciliacaoService).reconciliar(1L);
    }

    @Test
    void deveReconciliarNotificacoesPendentesAntesDeListar() {
        when(estudanteRepository.existsById(1L)).thenReturn(true);
        when(reconciliacaoService.reconciliar(1L)).thenReturn(2);
        when(notificacaoRepository.findByEstudanteIdOrderByDataHoraDesc(1L))
            .thenReturn(List.of());

        notificacaoService.listarPorEstudante(1L);

        verify(reconciliacaoService, times(1)).reconciliar(1L);
        verify(notificacaoRepository).findByEstudanteIdOrderByDataHoraDesc(1L);
    }

    @Test
    void deveLancarExcecaoAoListarNotificacoesDeEstudanteInexistente() {
        when(estudanteRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> notificacaoService.listarPorEstudante(999L))
            .isInstanceOf(ResourceNotFoundException.class);

        verify(reconciliacaoService, never()).reconciliar(anyLong());
        verify(notificacaoRepository, never()).findByEstudanteIdOrderByDataHoraDesc(anyLong());
    }

    @Test
    void deveListarVazioQuandoNaoHaNotificacoes() {
        when(estudanteRepository.existsById(1L)).thenReturn(true);
        when(notificacaoRepository.findByEstudanteIdOrderByDataHoraDesc(eq(1L)))
            .thenReturn(List.of());

        assertThat(notificacaoService.listarPorEstudante(1L)).isEmpty();
    }

    private void concluir(SubmissaoModel submissao) {
        submissao.encaminharParaFila();
        submissao.iniciarProcessamento();
        submissao.concluir();
    }

    private HistoricoStatusSubmissaoModel ultimoEvento(SubmissaoModel submissao) {
        List<HistoricoStatusSubmissaoModel> historico = submissao.getHistorico();

        return historico.get(historico.size() - 1);
    }
}
