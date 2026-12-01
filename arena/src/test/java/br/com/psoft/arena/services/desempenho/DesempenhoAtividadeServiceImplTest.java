package br.com.psoft.arena.services.desempenho;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import br.com.psoft.arena.dtos.desempenho.DesempenhoAtividadeResponseDto;
import br.com.psoft.arena.dtos.desempenho.DesempenhoEstudanteDetalheResponseDto;
import br.com.psoft.arena.dtos.desempenho.DesempenhoEstudanteResponseDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.avaliacao.NotaFinal;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.professor.ProfessorModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.professor.ProfessorRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;



/**
 * Testes unitários do {@link DesempenhoAtividadeServiceImpl} (US15).
 *
 * <p>Os repositórios e as entidades são mocks; a {@link CalculadoraEstatisticasDesempenho}
 * é a implementação real, por ser uma classe pura. Cada teste monta apenas o
 * cenário de que precisa, a partir de uma base com atividade concluída, turma
 * vazia e nenhuma submissão.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("DesempenhoAtividadeServiceImpl")
class DesempenhoAtividadeServiceImplTest {

    private static final Long ATIVIDADE_ID = 1L;
    private static final Long TURMA_ID = 10L;
    private static final Long PROFESSOR_ID = 100L;

    @Mock private AtividadeRepository atividadeRepository;
    @Mock private TurmaRepository turmaRepository;
    @Mock private SubmissaoRepository submissaoRepository;
    @Mock private AvaliacaoRepository avaliacaoRepository;
    @Mock private ProfessorRepository professorRepository;

    private DesempenhoAtividadeServiceImpl service;
    private AtividadeModel atividade;
    private TurmaModel turma;

    /** Base comum: atividade concluída, turma sem estudantes e nenhuma submissão. */
    @BeforeEach
    void setUp() {
        service = new DesempenhoAtividadeServiceImpl(
                atividadeRepository, turmaRepository, submissaoRepository,
                avaliacaoRepository, professorRepository, new CalculadoraEstatisticasDesempenho());

        atividade = mock(AtividadeModel.class);
        turma = mock(TurmaModel.class);
        ProfessorModel professor = mock(ProfessorModel.class);

        lenient().when(atividade.getId()).thenReturn(ATIVIDADE_ID);
        lenient().when(atividade.getTitulo()).thenReturn("Atividade de teste");
        lenient().when(atividade.getTurma()).thenReturn(turma);
        lenient().when(atividade.estaConcluida()).thenReturn(true);
        lenient().when(professor.getId()).thenReturn(PROFESSOR_ID);
        lenient().when(turma.getProfessorResponsavel()).thenReturn(professor);
        lenient().when(turma.getId()).thenReturn(TURMA_ID);
        lenient().when(turma.getEstudantes()).thenReturn(Set.of());

        lenient().when(professorRepository.existsById(PROFESSOR_ID)).thenReturn(true);
        lenient().when(atividadeRepository.findById(ATIVIDADE_ID)).thenReturn(Optional.of(atividade));
        lenient().when(turmaRepository.buscarComEstudantes(TURMA_ID)).thenReturn(Optional.of(turma));
        lenient().when(submissaoRepository.findUltimasVersoesPorAtividade(ATIVIDADE_ID)).thenReturn(List.of());
        lenient().when(avaliacaoRepository.findBySubmissaoIdIn(anyCollection())).thenReturn(List.of());
    }

    // ------------------------------------------------------------------
    // Fábricas de cenário
    // ------------------------------------------------------------------

    private EstudanteModel estudante(Long id, String nome, String matricula) {
        EstudanteModel e = mock(EstudanteModel.class);
        lenient().when(e.getId()).thenReturn(id);
        lenient().when(e.getNome()).thenReturn(nome);
        lenient().when(e.getMatricula()).thenReturn(matricula);
        return e;
    }

    private SubmissaoModel submissao(Long id, EstudanteModel estudante, int versao, StatusSubmissao status) {
        SubmissaoModel s = mock(SubmissaoModel.class);
        lenient().when(s.getId()).thenReturn(id);
        lenient().when(s.getEstudante()).thenReturn(estudante);
        lenient().when(s.getVersao()).thenReturn(versao);
        lenient().when(s.getStatus()).thenReturn(status);
        return s;
    }

    private AvaliacaoModel avaliacao(SubmissaoModel submissao, String nota) {
        NotaFinal notaFinal = mock(NotaFinal.class);
        lenient().when(notaFinal.getNota()).thenReturn(new BigDecimal(nota));
        AvaliacaoModel a = mock(AvaliacaoModel.class);
        lenient().when(a.getNotaFinal()).thenReturn(notaFinal);
        lenient().when(a.getSubmissao()).thenReturn(submissao);
        return a;
    }

    private void turmaComEstudantes(EstudanteModel... estudantes) {
        lenient().when(turma.getEstudantes()).thenReturn(Set.of(estudantes));
    }

    private void comSubmissoes(SubmissaoModel... submissoes) {
        lenient().when(submissaoRepository.findUltimasVersoesPorAtividade(ATIVIDADE_ID))
                .thenReturn(List.of(submissoes));
    }

    private void comAvaliacoes(AvaliacaoModel... avaliacoes) {
        lenient().when(avaliacaoRepository.findBySubmissaoIdIn(anyCollection()))
                .thenReturn(List.of(avaliacoes));
    }

    // ------------------------------------------------------------------
    // Validações comuns às três consultas
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Validações da atividade")
    class Validacoes {

        @Test
        @DisplayName("atividade inexistente lança ResourceNotFoundException em todas as consultas")
        void atividadeInexistente() {
            lenient().when(atividadeRepository.findById(ATIVIDADE_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.consultarDesempenho(PROFESSOR_ID, ATIVIDADE_ID))
                    .isInstanceOf(ResourceNotFoundException.class);
            assertThatThrownBy(() -> service.listarDesempenhoEstudantes(PROFESSOR_ID, ATIVIDADE_ID))
                    .isInstanceOf(ResourceNotFoundException.class);
            assertThatThrownBy(() -> service.consultarDesempenhoEstudante(PROFESSOR_ID, ATIVIDADE_ID, 1L))
                    .isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        @DisplayName("atividade ainda aberta lança BusinessRuleException e não consulta a turma")
        void atividadeAberta() {
            lenient().when(atividade.estaConcluida()).thenReturn(false);

            assertThatThrownBy(() -> service.consultarDesempenho(PROFESSOR_ID, ATIVIDADE_ID))
                    .isInstanceOf(BusinessRuleException.class);
            assertThatThrownBy(() -> service.listarDesempenhoEstudantes(PROFESSOR_ID, ATIVIDADE_ID))
                    .isInstanceOf(BusinessRuleException.class);
            assertThatThrownBy(() -> service.consultarDesempenhoEstudante(PROFESSOR_ID, ATIVIDADE_ID, 1L))
                    .isInstanceOf(BusinessRuleException.class);

            verifyNoInteractions(turmaRepository, submissaoRepository, avaliacaoRepository);
        }

        @Test
        @DisplayName("turma não encontrada lança ResourceNotFoundException")
        void turmaNaoEncontrada() {
            lenient().when(turmaRepository.buscarComEstudantes(TURMA_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.consultarDesempenho(PROFESSOR_ID, ATIVIDADE_ID))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("Autorização do professor")
    class Autorizacao {

        @Test
        @DisplayName("professor inexistente lança ResourceNotFoundException em todas as consultas")
        void professorInexistente() {
            Long professorInexistente = 999L;

            assertThatThrownBy(() -> service.consultarDesempenho(professorInexistente, ATIVIDADE_ID))
                    .isInstanceOf(ResourceNotFoundException.class);
            assertThatThrownBy(() -> service.listarDesempenhoEstudantes(professorInexistente, ATIVIDADE_ID))
                    .isInstanceOf(ResourceNotFoundException.class);
            assertThatThrownBy(() -> service.consultarDesempenhoEstudante(
                    professorInexistente, ATIVIDADE_ID, 1L))
                    .isInstanceOf(ResourceNotFoundException.class);

            verifyNoInteractions(atividadeRepository, turmaRepository, submissaoRepository, avaliacaoRepository);
        }

        @Test
        @DisplayName("professor que não é responsável pela turma recebe AcessoNegadoException")
        void professorDeOutraTurma() {
            Long outroProfessor = 200L;
            lenient().when(professorRepository.existsById(outroProfessor)).thenReturn(true);

            assertThatThrownBy(() -> service.consultarDesempenho(outroProfessor, ATIVIDADE_ID))
                    .isInstanceOf(AcessoNegadoException.class);
            assertThatThrownBy(() -> service.listarDesempenhoEstudantes(outroProfessor, ATIVIDADE_ID))
                    .isInstanceOf(AcessoNegadoException.class);
            assertThatThrownBy(() -> service.consultarDesempenhoEstudante(
                    outroProfessor, ATIVIDADE_ID, 1L))
                    .isInstanceOf(AcessoNegadoException.class);

            verifyNoInteractions(turmaRepository, submissaoRepository, avaliacaoRepository);
        }
    }

    // ------------------------------------------------------------------
    // GET /atividades/{id}/desempenho
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("consultarDesempenho (resumo da turma)")
    class Resumo {

        @Test
        @DisplayName("sem submissões: conta os estudantes e deixa média, maior e menor nulas")
        void semSubmissoes() {
            turmaComEstudantes(estudante(1L, "Ana", "111"), estudante(2L, "Bruno", "222"));

            DesempenhoAtividadeResponseDto resumo = service.consultarDesempenho(PROFESSOR_ID, ATIVIDADE_ID);

            assertThat(resumo.atividadeId()).isEqualTo(ATIVIDADE_ID);
            assertThat(resumo.tituloAtividade()).isEqualTo("Atividade de teste");
            assertThat(resumo.totalEstudantes()).isEqualTo(2);
            assertThat(resumo.estudantesComSubmissao()).isZero();
            assertThat(resumo.avaliacoesConcluidas()).isZero();
            assertThat(resumo.mediaNotas()).isNull();
            assertThat(resumo.maiorNota()).isNull();
            assertThat(resumo.menorNota()).isNull();
        }

        @Test
        @DisplayName("calcula contagens e estatísticas só com as avaliações concluídas")
        void estatisticasComAvaliacoesConcluidas() {
            EstudanteModel ana = estudante(1L, "Ana", "111");
            EstudanteModel bruno = estudante(2L, "Bruno", "222");
            EstudanteModel carla = estudante(3L, "Carla", "333");
            turmaComEstudantes(ana, bruno, carla);

            SubmissaoModel sAna = submissao(11L, ana, 1, StatusSubmissao.CONCLUIDA);
            SubmissaoModel sBruno = submissao(12L, bruno, 2, StatusSubmissao.CONCLUIDA);
            SubmissaoModel sCarla = submissao(13L, carla, 1, StatusSubmissao.PROCESSANDO);
            comSubmissoes(sAna, sBruno, sCarla);
            comAvaliacoes(avaliacao(sAna, "8.00"), avaliacao(sBruno, "6.00"));

            DesempenhoAtividadeResponseDto resumo = service.consultarDesempenho(PROFESSOR_ID, ATIVIDADE_ID);

            assertThat(resumo.totalEstudantes()).isEqualTo(3);
            assertThat(resumo.estudantesComSubmissao()).isEqualTo(3);
            assertThat(resumo.avaliacoesConcluidas()).isEqualTo(2);
            assertThat(resumo.mediaNotas()).isEqualTo(new BigDecimal("7.00"));
            assertThat(resumo.maiorNota()).isEqualTo(new BigDecimal("8.00"));
            assertThat(resumo.menorNota()).isEqualTo(new BigDecimal("6.00"));
        }

        @Test
        @DisplayName("submissão de quem saiu da turma não entra na contagem")
        void ignoraSubmissaoDeQuemSaiuDaTurma() {
            EstudanteModel ana = estudante(1L, "Ana", "111");
            EstudanteModel exEstudante = estudante(99L, "Ex-aluno", "999");
            turmaComEstudantes(ana);

            SubmissaoModel sAna = submissao(11L, ana, 1, StatusSubmissao.CONCLUIDA);
            SubmissaoModel sEx = submissao(12L, exEstudante, 1, StatusSubmissao.CONCLUIDA);
            comSubmissoes(sAna, sEx);
            comAvaliacoes(avaliacao(sAna, "9.00"));

            DesempenhoAtividadeResponseDto resumo = service.consultarDesempenho(PROFESSOR_ID, ATIVIDADE_ID);

            assertThat(resumo.totalEstudantes()).isEqualTo(1);
            assertThat(resumo.estudantesComSubmissao()).isEqualTo(1);
            assertThat(resumo.avaliacoesConcluidas()).isEqualTo(1);
        }

        @Test
        @DisplayName("submissão concluída sem avaliação encontrada não gera nota")
        void concluidaSemAvaliacao() {
            EstudanteModel ana = estudante(1L, "Ana", "111");
            turmaComEstudantes(ana);
            comSubmissoes(submissao(11L, ana, 1, StatusSubmissao.CONCLUIDA));

            DesempenhoAtividadeResponseDto resumo = service.consultarDesempenho(PROFESSOR_ID, ATIVIDADE_ID);

            assertThat(resumo.estudantesComSubmissao()).isEqualTo(1);
            assertThat(resumo.avaliacoesConcluidas()).isZero();
            assertThat(resumo.mediaNotas()).isNull();
        }
    }

    // ------------------------------------------------------------------
    // GET /atividades/{id}/desempenho/estudantes
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("listarDesempenhoEstudantes (lista individual)")
    class Lista {

        @Test
        @DisplayName("retorna todos os estudantes da turma, ordenados por nome")
        void ordenadaPorNome() {
            turmaComEstudantes(estudante(1L, "Carlos", "333"), estudante(2L, "Ana", "111"));

            List<DesempenhoEstudanteResponseDto> lista = service.listarDesempenhoEstudantes(PROFESSOR_ID, ATIVIDADE_ID);

            assertThat(lista).extracting(DesempenhoEstudanteResponseDto::nome)
                    .containsExactly("Ana", "Carlos");
        }

        @Test
        @DisplayName("estudante que não submeteu aparece sem dados de submissão")
        void semSubmissao() {
            turmaComEstudantes(estudante(1L, "Ana", "111"));

            DesempenhoEstudanteResponseDto linha = service.listarDesempenhoEstudantes(PROFESSOR_ID, ATIVIDADE_ID).get(0);

            assertThat(linha.realizouSubmissao()).isFalse();
            assertThat(linha.submissaoId()).isNull();
            assertThat(linha.versao()).isNull();
            assertThat(linha.statusSubmissao()).isNull();
            assertThat(linha.nota()).isNull();
        }

        @Test
        @DisplayName("submissão concluída traz versão, status e nota")
        void concluidaComNota() {
            EstudanteModel ana = estudante(1L, "Ana", "111");
            turmaComEstudantes(ana);
            SubmissaoModel sAna = submissao(11L, ana, 3, StatusSubmissao.CONCLUIDA);
            comSubmissoes(sAna);
            comAvaliacoes(avaliacao(sAna, "8.50"));

            DesempenhoEstudanteResponseDto linha = service.listarDesempenhoEstudantes(PROFESSOR_ID, ATIVIDADE_ID).get(0);

            assertThat(linha.realizouSubmissao()).isTrue();
            assertThat(linha.submissaoId()).isEqualTo(11L);
            assertThat(linha.versao()).isEqualTo(3);
            assertThat(linha.statusSubmissao()).isEqualTo(StatusSubmissao.CONCLUIDA);
            assertThat(linha.nota()).isEqualTo(new BigDecimal("8.50"));
        }

        @Test
        @DisplayName("submissão ainda não concluída aparece com o status e sem nota")
        void emAndamentoSemNota() {
            EstudanteModel ana = estudante(1L, "Ana", "111");
            turmaComEstudantes(ana);
            comSubmissoes(submissao(11L, ana, 1, StatusSubmissao.EM_FILA));

            DesempenhoEstudanteResponseDto linha = service.listarDesempenhoEstudantes(PROFESSOR_ID, ATIVIDADE_ID).get(0);

            assertThat(linha.realizouSubmissao()).isTrue();
            assertThat(linha.statusSubmissao()).isEqualTo(StatusSubmissao.EM_FILA);
            assertThat(linha.nota()).isNull();
        }
    }

    // ------------------------------------------------------------------
    // GET /atividades/{id}/desempenho/estudantes/{estudanteId}
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("consultarDesempenhoEstudante (detalhe individual)")
    class Detalhe {

        @Test
        @DisplayName("estudante fora da turma lança ResourceNotFoundException")
        void estudanteForaDaTurma() {
            turmaComEstudantes(estudante(1L, "Ana", "111"));

            assertThatThrownBy(() -> service.consultarDesempenhoEstudante(PROFESSOR_ID, ATIVIDADE_ID, 99L))
                    .isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        @DisplayName("estudante da turma sem submissão retorna dados dele e o restante nulo")
        void semSubmissao() {
            turmaComEstudantes(estudante(1L, "Ana", "111"));

            DesempenhoEstudanteDetalheResponseDto detalhe =
                    service.consultarDesempenhoEstudante(PROFESSOR_ID, ATIVIDADE_ID, 1L);

            assertThat(detalhe.estudanteId()).isEqualTo(1L);
            assertThat(detalhe.nome()).isEqualTo("Ana");
            assertThat(detalhe.matricula()).isEqualTo("111");
            assertThat(detalhe.submissaoId()).isNull();
            assertThat(detalhe.versao()).isNull();
            assertThat(detalhe.statusSubmissao()).isNull();
            assertThat(detalhe.avaliacao()).isNull();
        }

        @Test
    @DisplayName("submissão concluída traz a avaliação completa")
    void concluidaComAvaliacao() {
        EstudanteModel ana = estudante(1L, "Ana", "111");
        turmaComEstudantes(ana);
        SubmissaoModel sAna = submissao(11L, ana, 1, StatusSubmissao.CONCLUIDA);
        comSubmissoes(sAna);

        AvaliacaoModel avaliacaoAna = avaliacao(sAna, "9.00");   // stubbing interno termina aqui
        lenient().when(avaliacaoRepository.findBySubmissaoId(11L))
                .thenReturn(Optional.of(avaliacaoAna));          // stubbing externo, limpo

        DesempenhoEstudanteDetalheResponseDto detalhe =
                service.consultarDesempenhoEstudante(PROFESSOR_ID, ATIVIDADE_ID, 1L);

        assertThat(detalhe.statusSubmissao()).isEqualTo(StatusSubmissao.CONCLUIDA);
        assertThat(detalhe.avaliacao()).isNotNull();
        verify(avaliacaoRepository).findBySubmissaoId(11L);
        }
    }
}
