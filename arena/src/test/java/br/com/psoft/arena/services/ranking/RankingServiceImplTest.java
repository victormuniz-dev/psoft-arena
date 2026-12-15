package br.com.psoft.arena.services.ranking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import br.com.psoft.arena.dtos.ranking.RankingResponseDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.professor.ProfessorModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoExportacaoProjection;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;
import br.com.psoft.arena.services.avaliacao.NotasSubmissaoConsulta;

/**
 * Testes unitários para {@link RankingServiceImpl}, cobrindo consultas de ranking
 * por atividade e por turma, controle de acesso e tratamento de empates.
 */
@ExtendWith(MockitoExtension.class)
public class RankingServiceImplTest {

    @Mock
    private TurmaRepository turmaRepository;

    @Mock
    private AtividadeRepository atividadeRepository;

    @Mock
    private SubmissaoRepository submissaoRepository;

    @Mock
    private NotasSubmissaoConsulta notasSubmissaoConsulta;

    @InjectMocks
    private RankingServiceImpl rankingService;

    private ProfessorModel professor;
    private EstudanteModel ana;
    private EstudanteModel lucas;
    private EstudanteModel emanuel;
    private TurmaModel turma;
    private AtividadeModel atividade1;

    @BeforeEach
    void setUp() {
        professor = mock(ProfessorModel.class);
        lenient().when(professor.getId()).thenReturn(1L);

        ana = mock(EstudanteModel.class);
        lenient().when(ana.getId()).thenReturn(10L);
        lenient().when(ana.getNome()).thenReturn("Ana");

        lucas = mock(EstudanteModel.class);
        lenient().when(lucas.getId()).thenReturn(20L);
        lenient().when(lucas.getNome()).thenReturn("Lucas");

        emanuel = mock(EstudanteModel.class);
        lenient().when(emanuel.getId()).thenReturn(30L);
        lenient().when(emanuel.getNome()).thenReturn("Emanuel");

        turma = mock(TurmaModel.class);
        lenient().when(turma.getId()).thenReturn(100L);
        lenient().when(turma.getNome()).thenReturn("Projeto de software");
        lenient().when(turma.getProfessorResponsavel()).thenReturn(professor);
        lenient().when(turma.getEstudantes()).thenReturn(Set.of(ana, lucas, emanuel));

        atividade1 = mock(AtividadeModel.class);
        lenient().when(atividade1.getId()).thenReturn(200L);
        lenient().when(atividade1.getTitulo()).thenReturn("Lista 01");
        lenient().when(atividade1.getTurma()).thenReturn(turma);
    }

    @Test
    @DisplayName("Deve consultar ranking da atividade ordenando notas e tratando empates (1, 2, 2)")
    void deveConsultarRankingAtividadeComEmpate() {
        SubmissaoExportacaoProjection subAna = submissao(1L, 10L, 200L, 1, StatusSubmissao.CONCLUIDA);
        SubmissaoExportacaoProjection subLucas = submissao(2L, 20L, 200L, 1, StatusSubmissao.CONCLUIDA);
        SubmissaoExportacaoProjection subEmanuel = submissao(3L, 30L, 200L, 1, StatusSubmissao.CONCLUIDA);

        when(atividadeRepository.findById(200L)).thenReturn(Optional.of(atividade1));
        when(turmaRepository.buscarComEstudantes(100L)).thenReturn(Optional.of(turma));
        when(submissaoRepository.findResumosParaExportacao(List.of(200L)))
            .thenReturn(List.of(subAna, subLucas, subEmanuel));
        when(notasSubmissaoConsulta.notasDasConcluidas(List.of(1L, 2L, 3L)))
            .thenReturn(Map.of(1L, new BigDecimal("8.50"), 2L, new BigDecimal("10.00"), 3L, new BigDecimal("8.50")));

        RankingResponseDto resultado = rankingService.consultarRankingAtividade(200L, 10L);

        assertThat(resultado.getTipo()).isEqualTo("ATIVIDADE");
        assertThat(resultado.getClassificacao()).hasSize(3);
        assertThat(resultado.getClassificacao().get(0).getPosicao()).isEqualTo(1);
        assertThat(resultado.getClassificacao().get(0).getEstudanteNome()).isEqualTo("Lucas");
        assertThat(resultado.getClassificacao().get(1).getPosicao()).isEqualTo(2);
        assertThat(resultado.getClassificacao().get(1).getEstudanteNome()).isEqualTo("Ana");
        assertThat(resultado.getClassificacao().get(2).getPosicao()).isEqualTo(2);
        assertThat(resultado.getClassificacao().get(2).getEstudanteNome()).isEqualTo("Emanuel");
    }

    @Test
    @DisplayName("Deve consultar ranking da turma somando notas das atividades e atribuindo 0 para quem não entregou")
    void deveConsultarRankingTurmaConsolidado() {
        AtividadeModel atividade2 = mock(AtividadeModel.class);
        when(atividade2.getId()).thenReturn(201L);

        SubmissaoExportacaoProjection subAnaAtv1 = submissao(1L, 10L, 200L, 1, StatusSubmissao.CONCLUIDA);
        SubmissaoExportacaoProjection subLucasAtv1 = submissao(3L, 20L, 200L, 1, StatusSubmissao.CONCLUIDA);
        SubmissaoExportacaoProjection subAnaAtv2 = submissao(2L, 10L, 201L, 1, StatusSubmissao.CONCLUIDA);

        when(turmaRepository.buscarComEstudantes(100L)).thenReturn(Optional.of(turma));
        when(atividadeRepository.findByTurmaId(100L)).thenReturn(List.of(atividade1, atividade2));
        when(submissaoRepository.findResumosParaExportacao(List.of(200L, 201L)))
            .thenReturn(List.of(subAnaAtv1, subLucasAtv1, subAnaAtv2));
        when(notasSubmissaoConsulta.notasDasConcluidas(List.of(1L, 3L, 2L)))
            .thenReturn(Map.of(1L, new BigDecimal("7.00"), 3L, new BigDecimal("9.50"), 2L, new BigDecimal("8.00")));

        RankingResponseDto resultado = rankingService.consultarRankingTurma(100L, 1L);

        assertThat(resultado.getTipo()).isEqualTo("TURMA");
        assertThat(resultado.getClassificacao()).hasSize(3);
        assertThat(resultado.getClassificacao().get(0).getEstudanteNome()).isEqualTo("Ana");
        assertThat(resultado.getClassificacao().get(0).getPontuacao()).isEqualByComparingTo("15.00");
        assertThat(resultado.getClassificacao().get(1).getEstudanteNome()).isEqualTo("Lucas");
        assertThat(resultado.getClassificacao().get(1).getPontuacao()).isEqualByComparingTo("9.50");
        assertThat(resultado.getClassificacao().get(2).getEstudanteNome()).isEqualTo("Emanuel");
        assertThat(resultado.getClassificacao().get(2).getPontuacao()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Deve bloquear acesso quando usuário não pertence à turma nem é o professor responsável")
    void deveLancarAcessoNegadoParaUsuarioSemVinculo() {
        when(turmaRepository.buscarComEstudantes(100L)).thenReturn(Optional.of(turma));

        assertThrows(AcessoNegadoException.class,
            () -> rankingService.consultarRankingTurma(100L, 999L));
    }

    @Test
    @DisplayName("Deve lançar exceção 404 quando atividade não existir")
    void deveLancarExcecaoAtividadeInexistente() {
        when(atividadeRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
            () -> rankingService.consultarRankingAtividade(999L, 10L));
    }

    @Test
    @DisplayName("Ranking de atividade inclui estudante sem submissão com pontuação zero")
    void atividadeIncluiEstudanteSemSubmissao() {
        SubmissaoExportacaoProjection subLucas = submissao(2L, 20L, 200L, 1, StatusSubmissao.CONCLUIDA);

        when(atividadeRepository.findById(200L)).thenReturn(Optional.of(atividade1));
        when(turmaRepository.buscarComEstudantes(100L)).thenReturn(Optional.of(turma));
        when(submissaoRepository.findResumosParaExportacao(List.of(200L))).thenReturn(List.of(subLucas));
        when(notasSubmissaoConsulta.notasDasConcluidas(List.of(2L))).thenReturn(Map.of(2L, new BigDecimal("7.00")));

        RankingResponseDto resultado = rankingService.consultarRankingAtividade(200L, 1L);

        assertThat(resultado.getClassificacao()).hasSize(3);
        assertThat(resultado.getClassificacao().stream()
            .filter(i -> i.getEstudanteNome().equals("Ana"))
            .findFirst().orElseThrow().getPontuacao()).isEqualByComparingTo("0.00");
        assertThat(resultado.getClassificacao().stream()
            .filter(i -> i.getEstudanteNome().equals("Emanuel"))
            .findFirst().orElseThrow().getPontuacao()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Não usa nota de versão antiga quando a última submissão falhou")
    void naoUsaNotaAntigaQuandoUltimaFalhou() {
        // última versão (v2) falhou; v1 antiga tinha nota mas não deve ser usada
        SubmissaoExportacaoProjection ultimaFalha = submissao(5L, 10L, 200L, 2, StatusSubmissao.FALHA);
        SubmissaoExportacaoProjection antigaConcluida = submissao(1L, 10L, 200L, 1, StatusSubmissao.CONCLUIDA);

        when(atividadeRepository.findById(200L)).thenReturn(Optional.of(atividade1));
        when(turmaRepository.buscarComEstudantes(100L)).thenReturn(Optional.of(turma));
        // ordenado por versão desc: v2 primeiro
        when(submissaoRepository.findResumosParaExportacao(List.of(200L)))
            .thenReturn(List.of(ultimaFalha, antigaConcluida));
        when(notasSubmissaoConsulta.notasDasConcluidas(List.of())).thenReturn(Map.of());

        RankingResponseDto resultado = rankingService.consultarRankingAtividade(200L, 1L);

        BigDecimal pontuacaoAna = resultado.getClassificacao().stream()
            .filter(i -> i.getEstudanteNome().equals("Ana"))
            .findFirst().orElseThrow().getPontuacao();
        assertThat(pontuacaoAna).isEqualByComparingTo("0.00");
        verify(notasSubmissaoConsulta).notasDasConcluidas(List.of());
    }

    @Test
    @DisplayName("Não usa nota quando última submissão está EM_FILA ou PROCESSANDO")
    void naoUsaNotaQuandoUltimaEmFilaOuProcessando() {
        SubmissaoExportacaoProjection emFila = submissao(6L, 10L, 200L, 3, StatusSubmissao.EM_FILA);
        SubmissaoExportacaoProjection antiga = submissao(1L, 10L, 200L, 1, StatusSubmissao.CONCLUIDA);
        SubmissaoExportacaoProjection processando = submissao(7L, 20L, 200L, 2, StatusSubmissao.PROCESSANDO);

        when(atividadeRepository.findById(200L)).thenReturn(Optional.of(atividade1));
        when(turmaRepository.buscarComEstudantes(100L)).thenReturn(Optional.of(turma));
        when(submissaoRepository.findResumosParaExportacao(List.of(200L)))
            .thenReturn(List.of(emFila, antiga, processando));
        when(notasSubmissaoConsulta.notasDasConcluidas(List.of())).thenReturn(Map.of());

        RankingResponseDto resultado = rankingService.consultarRankingAtividade(200L, 1L);

        assertThat(resultado.getClassificacao()).allMatch(i -> i.getPontuacao().compareTo(BigDecimal.ZERO) == 0);
    }

    @Test
    @DisplayName("Ranking de turma soma notas das últimas submissões concluídas por atividade")
    void rankingTurmaSomaUltimasConcluidas() {
        AtividadeModel atividade2 = mock(AtividadeModel.class);
        when(atividade2.getId()).thenReturn(201L);

        SubmissaoExportacaoProjection anaAtv1v2Falha = submissao(10L, 10L, 200L, 2, StatusSubmissao.FALHA);
        SubmissaoExportacaoProjection anaAtv1v1Ok = submissao(1L, 10L, 200L, 1, StatusSubmissao.CONCLUIDA);
        SubmissaoExportacaoProjection anaAtv2Ok = submissao(2L, 10L, 201L, 1, StatusSubmissao.CONCLUIDA);

        when(turmaRepository.buscarComEstudantes(100L)).thenReturn(Optional.of(turma));
        when(atividadeRepository.findByTurmaId(100L)).thenReturn(List.of(atividade1, atividade2));
        when(submissaoRepository.findResumosParaExportacao(List.of(200L, 201L)))
            .thenReturn(List.of(anaAtv1v2Falha, anaAtv1v1Ok, anaAtv2Ok));
        when(notasSubmissaoConsulta.notasDasConcluidas(List.of(2L)))
            .thenReturn(Map.of(2L, new BigDecimal("8.00")));

        RankingResponseDto resultado = rankingService.consultarRankingTurma(100L, 10L);

        BigDecimal pontuacaoAna = resultado.getClassificacao().stream()
            .filter(i -> i.getEstudanteNome().equals("Ana")).findFirst().orElseThrow().getPontuacao();
        // atv1 última falhou => 0, atv2 concluída => 8.00, total 8.00 (não soma nota antiga da atv1)
        assertThat(pontuacaoAna).isEqualByComparingTo("8.00");
    }

    @Test
    @DisplayName("Empates seguem padrão de competição 1,2,2,4 com ordenação determinística")
    void empateCompeticao124() {
        EstudanteModel davi = mock(EstudanteModel.class);
        lenient().when(davi.getId()).thenReturn(40L);
        lenient().when(davi.getNome()).thenReturn("Davi");
        TurmaModel turma4 = mock(TurmaModel.class);
        lenient().when(turma4.getId()).thenReturn(100L);
        lenient().when(turma4.getNome()).thenReturn("Projeto de software");
        lenient().when(turma4.getProfessorResponsavel()).thenReturn(professor);
        lenient().when(turma4.getEstudantes()).thenReturn(Set.of(ana, lucas, emanuel, davi));

        SubmissaoExportacaoProjection sAna = submissao(1L, 10L, 200L, 1, StatusSubmissao.CONCLUIDA);
        SubmissaoExportacaoProjection sLucas = submissao(2L, 20L, 200L, 1, StatusSubmissao.CONCLUIDA);
        SubmissaoExportacaoProjection sEmanuel = submissao(3L, 30L, 200L, 1, StatusSubmissao.CONCLUIDA);
        SubmissaoExportacaoProjection sDavi = submissao(4L, 40L, 200L, 1, StatusSubmissao.CONCLUIDA);

        when(atividadeRepository.findById(200L)).thenReturn(Optional.of(atividade1));
        when(turmaRepository.buscarComEstudantes(100L)).thenReturn(Optional.of(turma4));
        when(submissaoRepository.findResumosParaExportacao(List.of(200L)))
            .thenReturn(List.of(sAna, sLucas, sEmanuel, sDavi));
        when(notasSubmissaoConsulta.notasDasConcluidas(List.of(1L, 2L, 3L, 4L)))
            .thenReturn(Map.of(
                1L, new BigDecimal("8.00"),
                2L, new BigDecimal("10.00"),
                3L, new BigDecimal("8.00"),
                4L, new BigDecimal("5.00")
            ));

        RankingResponseDto resultado = rankingService.consultarRankingAtividade(200L, 1L);

        assertThat(resultado.getClassificacao()).extracting("posicao").containsExactly(1, 2, 2, 4);
        assertThat(resultado.getClassificacao()).extracting("estudanteNome")
            .containsExactly("Lucas", "Ana", "Emanuel", "Davi");
    }

    @Test
    @DisplayName("Professor responsável pode consultar ranking da turma")
    void professorResponsavelPodeConsultar() {
        when(turmaRepository.buscarComEstudantes(100L)).thenReturn(Optional.of(turma));
        when(atividadeRepository.findByTurmaId(100L)).thenReturn(List.of());

        RankingResponseDto resultado = rankingService.consultarRankingTurma(100L, 1L);

        assertThat(resultado.getReferenciaId()).isEqualTo(100L);
    }

    @Test
    @DisplayName("Estudante matriculado pode consultar ranking da turma")
    void estudanteMatriculadoPodeConsultar() {
        when(turmaRepository.buscarComEstudantes(100L)).thenReturn(Optional.of(turma));
        when(atividadeRepository.findByTurmaId(100L)).thenReturn(List.of());

        RankingResponseDto resultado = rankingService.consultarRankingTurma(100L, 10L);

        assertThat(resultado.getReferenciaId()).isEqualTo(100L);
    }

    @Test
    @DisplayName("Estudante de outra turma não pode consultar ranking")
    void estudanteOutraTurmaNegado() {
        when(turmaRepository.buscarComEstudantes(100L)).thenReturn(Optional.of(turma));

        assertThrows(AcessoNegadoException.class,
            () -> rankingService.consultarRankingTurma(100L, 999L));
    }

    @Test
    @DisplayName("Professor de outra turma não pode consultar ranking")
    void professorOutraTurmaNegado() {
        when(turmaRepository.buscarComEstudantes(100L)).thenReturn(Optional.of(turma));

        assertThrows(AcessoNegadoException.class,
            () -> rankingService.consultarRankingTurma(100L, 777L));
    }

    @Test
    @DisplayName("Turma inexistente deve lançar 404")
    void turmaInexistente404() {
        when(turmaRepository.buscarComEstudantes(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
            () -> rankingService.consultarRankingTurma(999L, 1L));
    }

    @Test
    @DisplayName("Estudante sem avaliação concluída recebe pontuação zero")
    void semAvaliacaoConcluidaRecebeZero() {
        SubmissaoExportacaoProjection subAna = submissao(1L, 10L, 200L, 1, StatusSubmissao.CONCLUIDA);

        when(atividadeRepository.findById(200L)).thenReturn(Optional.of(atividade1));
        when(turmaRepository.buscarComEstudantes(100L)).thenReturn(Optional.of(turma));
        when(submissaoRepository.findResumosParaExportacao(List.of(200L))).thenReturn(List.of(subAna));
        when(notasSubmissaoConsulta.notasDasConcluidas(List.of(1L))).thenReturn(Map.of()); // sem nota

        RankingResponseDto resultado = rankingService.consultarRankingAtividade(200L, 1L);

        BigDecimal pontuacaoAna = resultado.getClassificacao().stream()
            .filter(i -> i.getEstudanteNome().equals("Ana")).findFirst().orElseThrow().getPontuacao();
        assertThat(pontuacaoAna).isEqualByComparingTo("0.00");
    }

    private SubmissaoExportacaoProjection submissao(Long id, Long estudanteId, Long atividadeId, int versao, StatusSubmissao status) {
        SubmissaoExportacaoProjection projection = mock(SubmissaoExportacaoProjection.class);
        lenient().when(projection.getId()).thenReturn(id);
        lenient().when(projection.getEstudanteId()).thenReturn(estudanteId);
        lenient().when(projection.getAtividadeId()).thenReturn(atividadeId);
        lenient().when(projection.getVersao()).thenReturn(versao);
        lenient().when(projection.getStatus()).thenReturn(status);
        lenient().when(projection.getDataHoraSubmissao()).thenReturn(null);
        return projection;
    }
}
