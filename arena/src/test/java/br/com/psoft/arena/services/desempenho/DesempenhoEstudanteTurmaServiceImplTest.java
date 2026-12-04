package br.com.psoft.arena.services.desempenho;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;

import br.com.psoft.arena.dtos.desempenho.DesempenhoAtividadeEstudanteDto;
import br.com.psoft.arena.dtos.desempenho.DesempenhoEstudanteTurmaResponseDto;
import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.atividade.StatusAtividade;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.avaliacao.NotaFinal;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoNotaProjection;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.estudante.EstudanteRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoResumoProjection;
import br.com.psoft.arena.repositories.turma.TurmaRepository;

/**
 * Testes unitários do {@link DesempenhoEstudanteTurmaServiceImpl} (US16).
 *
 * <p>Repositórios, entidades e projeções são mocks; a
 * {@link CalculadoraEstatisticasDesempenho} é a implementação real. Cada teste
 * parte de um cenário válido (estudante e turma existentes, estudante
 * matriculado e turma sem atividades) e altera apenas o que precisa.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("DesempenhoEstudanteTurmaServiceImpl")
class DesempenhoEstudanteTurmaServiceImplTest {

    private static final Long ESTUDANTE_ID = 5L;
    private static final Long TURMA_ID = 10L;

    @Mock private EstudanteRepository estudanteRepository;
    @Mock private TurmaRepository turmaRepository;
    @Mock private AtividadeRepository atividadeRepository;
    @Mock private SubmissaoRepository submissaoRepository;
    @Mock private AvaliacaoRepository avaliacaoRepository;

    private DesempenhoEstudanteTurmaServiceImpl service;
    private EstudanteModel estudante;
    private TurmaModel turma;

    @BeforeEach
    void setUp() {
        service = new DesempenhoEstudanteTurmaServiceImpl(
                estudanteRepository, turmaRepository, atividadeRepository,
                submissaoRepository, avaliacaoRepository,
                new CalculadoraEstatisticasDesempenho());

        estudante = mock(EstudanteModel.class);
        turma = mock(TurmaModel.class);

        lenient().when(estudante.getId()).thenReturn(ESTUDANTE_ID);
        lenient().when(estudante.getNome()).thenReturn("Ana");
        lenient().when(turma.getId()).thenReturn(TURMA_ID);
        lenient().when(turma.getNome()).thenReturn("Turma de PSoft");

        lenient().when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(estudante));
        lenient().when(turmaRepository.findById(TURMA_ID)).thenReturn(Optional.of(turma));
        lenient().when(turmaRepository.existeEstudanteNaTurma(TURMA_ID, ESTUDANTE_ID)).thenReturn(true);
        lenient().when(atividadeRepository.findByTurmaId(TURMA_ID)).thenReturn(List.of());
        lenient().when(submissaoRepository
                .findByEstudanteIdAndAtividadeIdInOrderByAtividadeIdAscVersaoDesc(anyLong(), anyCollection()))
                .thenReturn(List.of());
        lenient().when(avaliacaoRepository.findNotasBySubmissaoIdIn(anyCollection())).thenReturn(List.of());
    }

    // ------------------------------------------------------------------
    // Fábricas de cenário
    // ------------------------------------------------------------------

    private AtividadeModel atividade(Long id, String titulo, StatusAtividade status) {
        AtividadeModel atividade = mock(AtividadeModel.class);
        lenient().when(atividade.getId()).thenReturn(id);
        lenient().when(atividade.getTitulo()).thenReturn(titulo);
        lenient().when(atividade.getStatus()).thenReturn(status);
        return atividade;
    }

    private AtividadeModel atividade(Long id) {
        return atividade(id, "Atividade " + id, StatusAtividade.ABERTA);
    }

    private SubmissaoResumoProjection submissao(
            Long id, Long atividadeId, int versao, StatusSubmissao status) {
        SubmissaoResumoProjection submissao = mock(SubmissaoResumoProjection.class);
        lenient().when(submissao.getId()).thenReturn(id);
        lenient().when(submissao.getAtividadeId()).thenReturn(atividadeId);
        lenient().when(submissao.getVersao()).thenReturn(versao);
        lenient().when(submissao.getStatus()).thenReturn(status);
        return submissao;
    }

    private AvaliacaoNotaProjection avaliacao(SubmissaoResumoProjection submissao, String nota) {
        return avaliacao(submissao.getId(), nota);
    }

    private AvaliacaoNotaProjection avaliacao(Long submissaoId, String nota) {
        AvaliacaoNotaProjection avaliacao = mock(AvaliacaoNotaProjection.class);
        lenient().when(avaliacao.getSubmissaoId()).thenReturn(submissaoId);
        lenient().when(avaliacao.getNota()).thenReturn(nota == null ? null : new BigDecimal(nota));
        return avaliacao;
    }

    private void comAtividades(AtividadeModel... atividades) {
        lenient().when(atividadeRepository.findByTurmaId(TURMA_ID)).thenReturn(List.of(atividades));
    }

    private void comSubmissoes(SubmissaoResumoProjection... submissoes) {
        lenient().when(submissaoRepository
                .findByEstudanteIdAndAtividadeIdInOrderByAtividadeIdAscVersaoDesc(anyLong(), anyCollection()))
                .thenReturn(List.of(submissoes));
    }

    private void comAvaliacoes(AvaliacaoNotaProjection... avaliacoes) {
        lenient().when(avaliacaoRepository.findNotasBySubmissaoIdIn(anyCollection()))
                .thenReturn(List.of(avaliacoes));
    }

    private DesempenhoAtividadeEstudanteDto linha(DesempenhoEstudanteTurmaResponseDto resposta, Long atividadeId) {
        return resposta.atividades().stream()
                .filter(linha -> linha.atividadeId().equals(atividadeId))
                .findFirst()
                .orElseThrow();
    }

    // ------------------------------------------------------------------
    // Validações
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Validações de existência e vínculo")
    class Validacoes {

        @Test
        @DisplayName("estudante inexistente lança ResourceNotFoundException")
        void estudanteInexistente() {
            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Estudante");

            verifyNoInteractions(turmaRepository, atividadeRepository, submissaoRepository, avaliacaoRepository);
        }

        @Test
        @DisplayName("turma inexistente lança ResourceNotFoundException")
        void turmaInexistente() {
            when(turmaRepository.findById(TURMA_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Turma");

            verifyNoInteractions(atividadeRepository, submissaoRepository, avaliacaoRepository);
        }

        @Test
        @DisplayName("estudante que não pertence à turma lança BusinessRuleException")
        void estudanteForaDaTurma() {
            when(turmaRepository.existeEstudanteNaTurma(TURMA_ID, ESTUDANTE_ID)).thenReturn(false);

            assertThatThrownBy(() -> service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("não participa");

            verifyNoInteractions(atividadeRepository, submissaoRepository, avaliacaoRepository);
        }
    }

    // ------------------------------------------------------------------
    // Atividades e submissões
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Situação por atividade")
    class PorAtividade {

        @Test
        @DisplayName("turma sem atividades devolve lista vazia e indicadores nulos")
        void turmaSemAtividades() {
            DesempenhoEstudanteTurmaResponseDto resposta =
                    service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID);

            assertThat(resposta.turmaId()).isEqualTo(TURMA_ID);
            assertThat(resposta.nomeTurma()).isEqualTo("Turma de PSoft");
            assertThat(resposta.estudanteId()).isEqualTo(ESTUDANTE_ID);
            assertThat(resposta.nomeEstudante()).isEqualTo("Ana");
            assertThat(resposta.atividades()).isEmpty();
            assertThat(resposta.indicadores().mediaNotas()).isNull();
            assertThat(resposta.indicadores().maiorNota()).isNull();
            assertThat(resposta.indicadores().menorNota()).isNull();
            assertThat(resposta.indicadores().atividadesAvaliadas()).isZero();

            verify(submissaoRepository, never())
                    .findByEstudanteIdAndAtividadeIdInOrderByAtividadeIdAscVersaoDesc(anyLong(), anyCollection());
            verifyNoInteractions(avaliacaoRepository);
        }

        @Test
        @DisplayName("atividades são ordenadas pelo identificador")
        void atividadesOrdenadas() {
            comAtividades(atividade(3L), atividade(1L), atividade(2L));

            DesempenhoEstudanteTurmaResponseDto resposta =
                    service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID);

            assertThat(resposta.atividades())
                    .extracting(DesempenhoAtividadeEstudanteDto::atividadeId)
                    .containsExactly(1L, 2L, 3L);
        }

        @Test
        @DisplayName("atividade sem submissões fica com contagem zero e campos da última submissão nulos")
        void atividadeSemSubmissoes() {
            comAtividades(atividade(1L, "Atividade sem envio", StatusAtividade.CONCLUIDA));

            DesempenhoAtividadeEstudanteDto linha =
                    linha(service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID), 1L);

            assertThat(linha.titulo()).isEqualTo("Atividade sem envio");
            assertThat(linha.statusAtividade()).isEqualTo(StatusAtividade.CONCLUIDA);
            assertThat(linha.quantidadeSubmissoes()).isZero();
            assertThat(linha.ultimaSubmissaoId()).isNull();
            assertThat(linha.ultimaSubmissaoVersao()).isNull();
            assertThat(linha.ultimaSubmissaoStatus()).isNull();
            assertThat(linha.nota()).isNull();
        }

        @Test
        @DisplayName("atividade com uma submissão concluída e avaliação expõe versão, status e nota")
        void umaSubmissaoConcluidaComNota() {
            comAtividades(atividade(1L));
            SubmissaoResumoProjection submissao = submissao(11L, 1L, 1, StatusSubmissao.CONCLUIDA);
            comSubmissoes(submissao);
            comAvaliacoes(avaliacao(submissao, "8.50"));

            DesempenhoAtividadeEstudanteDto linha =
                    linha(service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID), 1L);

            assertThat(linha.quantidadeSubmissoes()).isEqualTo(1);
            assertThat(linha.ultimaSubmissaoId()).isEqualTo(11L);
            assertThat(linha.ultimaSubmissaoVersao()).isEqualTo(1);
            assertThat(linha.ultimaSubmissaoStatus()).isEqualTo(StatusSubmissao.CONCLUIDA);
            assertThat(linha.nota()).isEqualByComparingTo("8.50");
        }

        @Test
        @DisplayName("com várias submissões, conta todas e usa a maior versão")
        void multiplasSubmissoesUsaMaiorVersao() {
            comAtividades(atividade(1L));
            SubmissaoResumoProjection versao1 = submissao(11L, 1L, 1, StatusSubmissao.FALHA);
            SubmissaoResumoProjection versao3 = submissao(13L, 1L, 3, StatusSubmissao.CONCLUIDA);
            SubmissaoResumoProjection versao2 = submissao(12L, 1L, 2, StatusSubmissao.PROCESSANDO);
            comSubmissoes(versao1, versao3, versao2);
            comAvaliacoes(avaliacao(versao3, "9.00"));

            DesempenhoAtividadeEstudanteDto linha =
                    linha(service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID), 1L);

            assertThat(linha.quantidadeSubmissoes()).isEqualTo(3);
            assertThat(linha.ultimaSubmissaoId()).isEqualTo(13L);
            assertThat(linha.ultimaSubmissaoVersao()).isEqualTo(3);
            assertThat(linha.ultimaSubmissaoStatus()).isEqualTo(StatusSubmissao.CONCLUIDA);
            assertThat(linha.nota()).isEqualByComparingTo("9.00");
        }

        @Test
        @DisplayName("submissão em fila não expõe nota mesmo com avaliação persistida")
        void emFilaSemNota() {
            verificaStatusSemNota(StatusSubmissao.EM_FILA);
        }

        @Test
        @DisplayName("submissão processando não expõe nota mesmo com avaliação persistida")
        void processandoSemNota() {
            verificaStatusSemNota(StatusSubmissao.PROCESSANDO);
        }

        @Test
        @DisplayName("submissão em falha não expõe nota mesmo com avaliação persistida")
        void falhaSemNota() {
            verificaStatusSemNota(StatusSubmissao.FALHA);
        }

        private void verificaStatusSemNota(StatusSubmissao status) {
            comAtividades(atividade(1L));
            SubmissaoResumoProjection submissao = submissao(11L, 1L, 1, status);
            comSubmissoes(submissao);
            comAvaliacoes(avaliacao(submissao, "10.00"));

            DesempenhoAtividadeEstudanteDto linha =
                    linha(service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID), 1L);

            assertThat(linha.ultimaSubmissaoStatus()).isEqualTo(status);
            assertThat(linha.nota()).isNull();
        }

        @Test
        @DisplayName("versão 2 em FALHA suprime a nota 9,0 da versão 1 concluída")
        void falhaNaVersaoDoisSuprimeNotaAntiga() {
            verificaSupressaoNotaAntiga(StatusSubmissao.FALHA);
        }

        @Test
        @DisplayName("versão 2 em EM_FILA suprime a nota 9,0 da versão 1 concluída")
        void emFilaNaVersaoDoisSuprimeNotaAntiga() {
            verificaSupressaoNotaAntiga(StatusSubmissao.EM_FILA);
        }

        @Test
        @DisplayName("versão 2 em PROCESSANDO suprime a nota 9,0 da versão 1 concluída")
        void processandoNaVersaoDoisSuprimeNotaAntiga() {
            verificaSupressaoNotaAntiga(StatusSubmissao.PROCESSANDO);
        }

        private void verificaSupressaoNotaAntiga(StatusSubmissao statusNovaVersao) {
            comAtividades(atividade(1L));
            SubmissaoResumoProjection versao1 =
                    submissao(11L, 1L, 1, StatusSubmissao.CONCLUIDA);
            SubmissaoResumoProjection versao2 =
                    submissao(12L, 1L, 2, statusNovaVersao);
            comSubmissoes(versao1, versao2);
            comAvaliacoes(avaliacao(versao1, "9.00"));

            DesempenhoEstudanteTurmaResponseDto resposta =
                    service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID);
            DesempenhoAtividadeEstudanteDto linha = linha(resposta, 1L);

            assertThat(linha.quantidadeSubmissoes()).isEqualTo(2);
            assertThat(linha.ultimaSubmissaoId()).isEqualTo(12L);
            assertThat(linha.ultimaSubmissaoVersao()).isEqualTo(2);
            assertThat(linha.ultimaSubmissaoStatus()).isEqualTo(statusNovaVersao);
            assertThat(linha.nota()).isNull();
            assertThat(resposta.indicadores().atividadesAvaliadas()).isZero();
            assertThat(resposta.indicadores().mediaNotas()).isNull();
            assertThat(resposta.indicadores().maiorNota()).isNull();
            assertThat(resposta.indicadores().menorNota()).isNull();
        }

        @Test
        @DisplayName("nota individual é formatada em duas casas com HALF_UP")
        void notaIndividualComDuasCasas() {
            comAtividades(atividade(1L));
            SubmissaoResumoProjection submissao =
                    submissao(11L, 1L, 1, StatusSubmissao.CONCLUIDA);
            comSubmissoes(submissao);
            comAvaliacoes(avaliacao(submissao, "8.5"));

            DesempenhoAtividadeEstudanteDto linha =
                    linha(service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID), 1L);

            assertThat(linha.nota()).isEqualTo(new BigDecimal("8.50"));
        }

        @Test
        @DisplayName("avaliação sem nota final não gera NPE nem conta a atividade")
        void avaliacaoSemNotaFinalNaoConta() {
            comAtividades(atividade(1L));
            SubmissaoResumoProjection submissao =
                    submissao(11L, 1L, 1, StatusSubmissao.CONCLUIDA);
            comSubmissoes(submissao);
            comAvaliacoes(avaliacao(submissao.getId(), null));

            DesempenhoEstudanteTurmaResponseDto resposta =
                    service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID);

            assertThat(resposta.atividades().get(0).nota()).isNull();
            assertThat(resposta.indicadores().atividadesAvaliadas()).isZero();
            assertThat(resposta.indicadores().mediaNotas()).isNull();
        }

        @Test
        @DisplayName("submissão concluída sem avaliação persistida não gera nota")
        void concluidaSemAvaliacao() {
            comAtividades(atividade(1L));
            comSubmissoes(submissao(11L, 1L, 1, StatusSubmissao.CONCLUIDA));

            DesempenhoAtividadeEstudanteDto linha =
                    linha(service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID), 1L);

            assertThat(linha.ultimaSubmissaoStatus()).isEqualTo(StatusSubmissao.CONCLUIDA);
            assertThat(linha.nota()).isNull();
        }

        @Test
        @DisplayName("carrega submissões em uma única consulta para todas as atividades")
        void carregaSubmissoesEmLote() {
            comAtividades(atividade(1L), atividade(2L));

            service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID);

            verify(submissaoRepository).findByEstudanteIdAndAtividadeIdInOrderByAtividadeIdAscVersaoDesc(
                    ESTUDANTE_ID, List.of(1L, 2L));
            verify(submissaoRepository, never()).findByEstudanteIdAndAtividadeIdOrderByVersaoDesc(anyLong(), anyLong());
        }
    }

    // ------------------------------------------------------------------
    // Indicadores
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Indicadores gerais")
    class Indicadores {

        @Test
        @DisplayName("calcula média, maior, menor e quantidade apenas das atividades com nota")
        void variasAtividadesAvaliadas() {
            comAtividades(atividade(1L), atividade(2L), atividade(3L), atividade(4L));
            SubmissaoResumoProjection s1 = submissao(11L, 1L, 1, StatusSubmissao.CONCLUIDA);
            SubmissaoResumoProjection s2 = submissao(12L, 2L, 1, StatusSubmissao.CONCLUIDA);
            SubmissaoResumoProjection s3 = submissao(13L, 3L, 1, StatusSubmissao.EM_FILA);
            comSubmissoes(s1, s2, s3);
            comAvaliacoes(avaliacao(s1, "8.50"), avaliacao(s2, "6.25"));

            DesempenhoEstudanteTurmaResponseDto resposta =
                    service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID);

            assertThat(resposta.indicadores().atividadesAvaliadas()).isEqualTo(2);
            assertThat(resposta.indicadores().mediaNotas()).isEqualByComparingTo("7.38");
            assertThat(resposta.indicadores().maiorNota()).isEqualByComparingTo("8.50");
            assertThat(resposta.indicadores().menorNota()).isEqualByComparingTo("6.25");
        }

        @Test
        @DisplayName("nota zero é válida e entra nos indicadores como 0,00")
        void notaZeroValida() {
            comAtividades(atividade(1L));
            SubmissaoResumoProjection submissao =
                    submissao(11L, 1L, 1, StatusSubmissao.CONCLUIDA);
            comSubmissoes(submissao);
            comAvaliacoes(avaliacao(submissao, "0.0"));

            DesempenhoEstudanteTurmaResponseDto resposta =
                    service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID);

            assertThat(resposta.atividades().get(0).nota())
                    .isEqualTo(new BigDecimal("0.00"));
            assertThat(resposta.indicadores().mediaNotas())
                    .isEqualTo(new BigDecimal("0.00"));
            assertThat(resposta.indicadores().maiorNota())
                    .isEqualTo(new BigDecimal("0.00"));
            assertThat(resposta.indicadores().menorNota())
                    .isEqualTo(new BigDecimal("0.00"));
            assertThat(resposta.indicadores().atividadesAvaliadas()).isEqualTo(1);
        }

        @Test
        @DisplayName("sem nenhuma avaliação disponível, indicadores ficam nulos e contagem zero")
        void nenhumaAvaliacaoDisponivel() {
            comAtividades(atividade(1L), atividade(2L));
            comSubmissoes(
                    submissao(11L, 1L, 1, StatusSubmissao.EM_FILA),
                    submissao(12L, 2L, 1, StatusSubmissao.CONCLUIDA));

            DesempenhoEstudanteTurmaResponseDto resposta =
                    service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID);

            assertThat(resposta.indicadores().atividadesAvaliadas()).isZero();
            assertThat(resposta.indicadores().mediaNotas()).isNull();
            assertThat(resposta.indicadores().maiorNota()).isNull();
            assertThat(resposta.indicadores().menorNota()).isNull();
        }

        @Test
        @DisplayName("avaliação ausente não é convertida em nota zero")
        void avaliacaoAusenteNaoViraZero() {
            comAtividades(atividade(1L));
            comSubmissoes(submissao(11L, 1L, 1, StatusSubmissao.CONCLUIDA));

            DesempenhoEstudanteTurmaResponseDto resposta =
                    service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID);

            assertThat(resposta.atividades().get(0).nota()).isNull();
            assertThat(resposta.indicadores().mediaNotas()).isNull();
            assertThat(resposta.indicadores().atividadesAvaliadas()).isZero();
        }

        @Test
        @DisplayName("média e notas são arredondadas com HALF_UP em duas casas")
        void arredondamentoDecimal() {
            comAtividades(atividade(1L), atividade(2L));
            SubmissaoResumoProjection s1 = submissao(11L, 1L, 1, StatusSubmissao.CONCLUIDA);
            SubmissaoResumoProjection s2 = submissao(12L, 2L, 1, StatusSubmissao.CONCLUIDA);
            comSubmissoes(s1, s2);
            comAvaliacoes(avaliacao(s1, "7.005"), avaliacao(s2, "7.005"));

            DesempenhoEstudanteTurmaResponseDto resposta =
                    service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID);

            assertThat(resposta.indicadores().mediaNotas()).isEqualByComparingTo("7.01");
            assertThat(resposta.indicadores().maiorNota()).isEqualByComparingTo("7.01");
            assertThat(resposta.indicadores().menorNota()).isEqualByComparingTo("7.01");
        }

        @Test
        @DisplayName("considera apenas a nota da última submissão de cada atividade")
        void umaNotaPorAtividade() {
            comAtividades(atividade(1L));
            SubmissaoResumoProjection antiga = submissao(11L, 1L, 1, StatusSubmissao.CONCLUIDA);
            SubmissaoResumoProjection recente = submissao(12L, 1L, 2, StatusSubmissao.CONCLUIDA);
            comSubmissoes(antiga, recente);
            comAvaliacoes(avaliacao(antiga, "1.00"), avaliacao(recente, "9.00"));

            DesempenhoEstudanteTurmaResponseDto resposta =
                    service.consultarDesempenho(ESTUDANTE_ID, TURMA_ID);

            assertThat(resposta.indicadores().atividadesAvaliadas()).isEqualTo(1);
            assertThat(resposta.indicadores().mediaNotas()).isEqualByComparingTo("9.00");
            assertThat(resposta.atividades().get(0).nota()).isEqualByComparingTo("9.00");
        }
    }

    // ------------------------------------------------------------------
    // Estados de nota ausente no modelo
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Nota final ausente no modelo")
    class NotaFinalAusenteNoModelo {

        @Test
        @DisplayName("AvaliacaoModel com NotaFinal nulo não gera NPE ao ler a nota")
        void avaliacaoComNotaFinalNula() {
            AvaliacaoModel avaliacao =
                    new AvaliacaoModel(mock(SubmissaoModel.class), null);

            assertThat(avaliacao.getNotaFinal()).isNull();
        }

        @Test
        @DisplayName("NotaFinal com nota nula não gera NPE ao ler a nota")
        void notaFinalComNotaNula() {
            NotaFinal notaFinal = BeanUtils.instantiateClass(NotaFinal.class);

            assertThat(notaFinal.getNota()).isNull();
        }
    }
}
