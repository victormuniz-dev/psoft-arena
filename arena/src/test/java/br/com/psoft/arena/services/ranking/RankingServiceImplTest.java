package br.com.psoft.arena.services.ranking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.h2.command.dml.MergeUsing.When;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.jayway.jsonpath.internal.function.text.Length;

import br.com.psoft.arena.dtos.ranking.RankingResponseDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.avaliacao.NotaFinal;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.professor.ProfessorModel;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;


/**
 * Testes unitários para {@link RankingServiceImpl}, cobrindo consultas de ranking
 * por atividade e por turma, controle de acesso e tratamento de empates.
 */
@ExtendWith (MockitoExtension.class)
public class RankingServiceImplTest {

    @Mock 
    private TurmaRepository turmaRepository; 

    @Mock 
    private AtividadeRepository atividadeRepository; 

    @Mock
    private SubmissaoRepository submissaoRepository; 

    @Mock  
    private  AvaliacaoRepository avaliacaoRepository; 

    @InjectMocks 
    private RankingServiceImpl rankingService; 

    private ProfessorModel professor; 
    private EstudanteModel ana; 
    private EstudanteModel lucas; 
    private EstudanteModel emanuel;
    private TurmaModel turma; 
    private AtividadeModel atividade1; 

    @BeforeEach 
    void setUp(){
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
        lenient().when(turma.getEstudantes()).thenReturn(Set.of(ana,lucas,emanuel));
        
        atividade1 = mock(AtividadeModel.class); 
        lenient().when(atividade1.getId()).thenReturn(200L); 
        lenient().when(atividade1.getTitulo()).thenReturn("Lista 01"); 
        lenient().when(atividade1.getTurma()).thenReturn(turma); 
        
    }



    @Test
    @DisplayName("Deve consultar ranking da atividade ordenando notas e tratando empates (1, 2, 2)")
    void deveConsultarRankingAtividadeComEmpate() {
        SubmissaoModel subAna = mock(SubmissaoModel.class);
        when(subAna.getId()).thenReturn(1L);
        when(subAna.getEstudante()).thenReturn(ana);

        SubmissaoModel subLucas = mock(SubmissaoModel.class);
        when(subLucas.getId()).thenReturn(2L);
        when(subLucas.getEstudante()).thenReturn(lucas);

        SubmissaoModel subEmanuel = mock(SubmissaoModel.class);
        when(subEmanuel.getId()).thenReturn(3L);
        when(subEmanuel.getEstudante()).thenReturn(emanuel);

        AvaliacaoModel avAna = criarAvaliacao(subAna, new BigDecimal("8.5"));
        AvaliacaoModel avLucas = criarAvaliacao(subLucas, new BigDecimal("10.0"));
        AvaliacaoModel avEmanuel = criarAvaliacao(subEmanuel, new BigDecimal("8.5"));

        when(atividadeRepository.findById(200L)).thenReturn(Optional.of(atividade1));
        when(turmaRepository.buscarComEstudantes(100L)).thenReturn(Optional.of(turma));
        when(submissaoRepository.findUltimasVersoesPorAtividade(200L))
                .thenReturn(List.of(subAna, subLucas, subEmanuel));
        when(avaliacaoRepository.findBySubmissaoIdIn(List.of(1L, 2L, 3L)))
                .thenReturn(List.of(avAna, avLucas, avEmanuel));

        RankingResponseDto resultado = rankingService.consultarRankingAtividade(200L, 10L);

        assertEquals("ATIVIDADE", resultado.getTipo());
        assertEquals(3, resultado.getClassificacao().size());

        // 1º lugar: Lucas (10.0)
        assertEquals(1, resultado.getClassificacao().get(0).getPosicao());
        assertEquals("Lucas", resultado.getClassificacao().get(0).getEstudanteNome());

        // 2º lugar empatado: Ana e Emanuel (8.5, ordem alfabética)
        assertEquals(2, resultado.getClassificacao().get(1).getPosicao());
        assertEquals("Ana", resultado.getClassificacao().get(1).getEstudanteNome());

        assertEquals(2, resultado.getClassificacao().get(2).getPosicao());
        assertEquals("Emanuel", resultado.getClassificacao().get(2).getEstudanteNome());
    }
    @Test
    @DisplayName("Deve consultar ranking da turma somando notas das atividades e atribuindo 0 para quem não entregou")
    void deveConsultarRankingTurmaConsolidado() {
        AtividadeModel atividade2 = mock(AtividadeModel.class);
        when(atividade2.getId()).thenReturn(201L);

        SubmissaoModel subAnaAtv1 = mock(SubmissaoModel.class);
        when(subAnaAtv1.getId()).thenReturn(1L);
        when(subAnaAtv1.getEstudante()).thenReturn(ana);

        SubmissaoModel subAnaAtv2 = mock(SubmissaoModel.class);
        when(subAnaAtv2.getId()).thenReturn(2L);
        when(subAnaAtv2.getEstudante()).thenReturn(ana);

        SubmissaoModel subLucasAtv1 = mock(SubmissaoModel.class);
        when(subLucasAtv1.getId()).thenReturn(3L);
        when(subLucasAtv1.getEstudante()).thenReturn(lucas);

        AvaliacaoModel avAnaAtv1 = criarAvaliacao(subAnaAtv1, new BigDecimal("7.0"));
        AvaliacaoModel avLucasAtv1 = criarAvaliacao(subLucasAtv1, new BigDecimal("9.5"));
        AvaliacaoModel avAnaAtv2 = criarAvaliacao(subAnaAtv2, new BigDecimal("8.0"));

        when(turmaRepository.buscarComEstudantes(100L)).thenReturn(Optional.of(turma));
        when(atividadeRepository.findByTurmaId(100L)).thenReturn(List.of(atividade1, atividade2));

        when(submissaoRepository.findUltimasVersoesPorAtividade(200L))
                .thenReturn(List.of(subAnaAtv1, subLucasAtv1));
        when(avaliacaoRepository.findBySubmissaoIdIn(List.of(1L, 3L)))
                .thenReturn(List.of(avAnaAtv1, avLucasAtv1));

        when(submissaoRepository.findUltimasVersoesPorAtividade(201L))
                .thenReturn(List.of(subAnaAtv2));
        when(avaliacaoRepository.findBySubmissaoIdIn(List.of(2L)))
                .thenReturn(List.of(avAnaAtv2));

        // Professor responsável (id = 1L) consultando
        RankingResponseDto resultado = rankingService.consultarRankingTurma(100L, 1L);

        assertEquals("TURMA", resultado.getTipo());
        assertEquals(3, resultado.getClassificacao().size());

        // 1º Ana: 7.0 + 8.0 = 15.0
        assertEquals(1, resultado.getClassificacao().get(0).getPosicao());
        assertEquals("Ana", resultado.getClassificacao().get(0).getEstudanteNome());
        assertEquals(0, new BigDecimal("15.0").compareTo(resultado.getClassificacao().get(0).getPontuacao()));

        // 2º Lucas: 9.5
        assertEquals(2, resultado.getClassificacao().get(1).getPosicao());
        assertEquals("Lucas", resultado.getClassificacao().get(1).getEstudanteNome());

        // 3º Emanuel: 0 (sem submissões)
        assertEquals(3, resultado.getClassificacao().get(2).getPosicao());
        assertEquals("Emanuel", resultado.getClassificacao().get(2).getEstudanteNome());
        assertEquals(0, BigDecimal.ZERO.compareTo(resultado.getClassificacao().get(2).getPontuacao()));
    }
    @Test
    @DisplayName("Deve bloquear acesso quando usuário não pertence à turma nem é o professor responsável")
    void deveLancarAcessoNegadoParaUsuarioSemVinculo() {
        when(turmaRepository.buscarComEstudantes(100L)).thenReturn(Optional.of(turma));

        Long usuarioExternoId = 999L;

        assertThrows(AcessoNegadoException.class,
                () -> rankingService.consultarRankingTurma(100L, usuarioExternoId));
    }

    @Test
    @DisplayName("Deve lançar exceção quando atividade não existir")
    void deveLancarExcecaoAtividadeInexistente() {
        when(atividadeRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(BusinessRuleException.class,
                () -> rankingService.consultarRankingAtividade(999L, 10L));
    }

    private AvaliacaoModel criarAvaliacao(SubmissaoModel submissao, BigDecimal valor) {
      NotaFinal notaFinal = mock(NotaFinal.class);
        when(notaFinal.getNota()).thenReturn(valor);

        AvaliacaoModel avaliacao = mock(AvaliacaoModel.class);
        when(avaliacao.getSubmissao()).thenReturn(submissao);
        when(avaliacao.getNotaFinal()).thenReturn(notaFinal);
        return avaliacao;
    }
}
