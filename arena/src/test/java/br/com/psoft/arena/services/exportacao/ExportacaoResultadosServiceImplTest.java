package br.com.psoft.arena.services.exportacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import br.com.psoft.arena.dtos.exportacao.ArquivoExportacaoDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.professor.ProfessorModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.professor.ProfessorRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoExportacaoProjection;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;
import br.com.psoft.arena.services.avaliacao.NotasSubmissaoConsulta;

@ExtendWith(MockitoExtension.class)
class ExportacaoResultadosServiceImplTest {

    private static final Long PROFESSOR_ID = 1L;
    private static final Long TURMA_ID = 5L;
    private static final String CABECALHO = GeradorCsv.CABECALHO + "\r\n";

    @Mock
    private AtividadeRepository atividadeRepository;
    @Mock
    private TurmaRepository turmaRepository;
    @Mock
    private SubmissaoRepository submissaoRepository;
    @Mock
    private ProfessorRepository professorRepository;
    @Mock
    private NotasSubmissaoConsulta notasSubmissaoConsulta;

    @InjectMocks
    private ExportacaoResultadosServiceImpl service;

    private TurmaModel turma;

    @BeforeEach
    void prepararTurma() {
        ProfessorModel professor = new ProfessorModel("Professor");
        ReflectionTestUtils.setField(professor, "id", PROFESSOR_ID);

        turma = new TurmaModel("Turma A", "COD-1", "2026.2", professor);
        ReflectionTestUtils.setField(turma, "id", TURMA_ID);
    }

    // ---------- atividade ----------

    @Test
    void exportaAtividadeComUmaLinhaPorEstudanteOrdenadaPorNomeSemAcentos() {
        AtividadeModel atividade = criarAtividade(12L, "Lista 1");
        EstudanteModel ana = criarEstudante(1L, "Ana", "2021001");
        EstudanteModel bia = criarEstudante(2L, "Bia", "2021002");
        EstudanteModel alvaro = criarEstudante(3L, "Álvaro", "2021003");
        turma.adicionarEstudante(ana);
        turma.adicionarEstudante(bia);
        turma.adicionarEstudante(alvaro);

        when(professorRepository.existsById(PROFESSOR_ID)).thenReturn(true);
        when(atividadeRepository.findById(12L)).thenReturn(Optional.of(atividade));
        when(turmaRepository.buscarComEstudantes(TURMA_ID)).thenReturn(Optional.of(turma));
        when(submissaoRepository.findResumosParaExportacao(Set.of(12L))).thenReturn(List.of(
                resumo(102L, 1L, 12L, 2, LocalDateTime.of(2026, 12, 10, 10, 0, 0), StatusSubmissao.CONCLUIDA),
                resumo(101L, 1L, 12L, 1, LocalDateTime.of(2026, 12, 9, 9, 0, 0), StatusSubmissao.FALHA),
                resumo(103L, 3L, 12L, 1, LocalDateTime.of(2026, 12, 11, 8, 30, 0), StatusSubmissao.EM_FILA)));
        when(notasSubmissaoConsulta.notasDasConcluidas(eq(Set.of(102L))))
                .thenReturn(Map.of(102L, new BigDecimal("8.50")));

        ArquivoExportacaoDto arquivo = service.exportarResultadosDaAtividade(PROFESSOR_ID, 12L);

        assertThat(arquivo.nomeArquivo()).isEqualTo("resultados-atividade-12.csv");
        assertThat(texto(arquivo)).isEqualTo(CABECALHO
                + "Álvaro;2021003;Lista 1;1;2026-12-11 08:30:00;Em fila;\r\n"
                + "Ana;2021001;Lista 1;2;2026-12-10 10:00:00;Concluída;8,5\r\n"
                + "Bia;2021002;Lista 1;0;;Sem submissão;\r\n");
    }

    @Test
    void conteudoComecaComBomUtf8() {
        AtividadeModel atividade = criarAtividade(12L, "Lista 1");
        stubAcessoDaAtividade(atividade);
        when(submissaoRepository.findResumosParaExportacao(Set.of(12L))).thenReturn(List.of());
        turma.adicionarEstudante(criarEstudante(1L, "Ana", "2021001"));

        ArquivoExportacaoDto arquivo = service.exportarResultadosDaAtividade(PROFESSOR_ID, 12L);

        assertThat(arquivo.conteudo()).startsWith((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);
    }

    @Test
    void notaSaiVaziaQuandoAUltimaSubmissaoNaoEstaConcluidaMesmoComVersaoAnteriorAvaliada() {
        AtividadeModel atividade = criarAtividade(12L, "Lista 1");
        turma.adicionarEstudante(criarEstudante(1L, "Ana", "2021001"));
        stubAcessoDaAtividade(atividade);
        when(submissaoRepository.findResumosParaExportacao(Set.of(12L))).thenReturn(List.of(
                resumo(302L, 1L, 12L, 2, LocalDateTime.of(2026, 12, 10, 10, 0, 0), StatusSubmissao.EM_FILA),
                resumo(301L, 1L, 12L, 1, LocalDateTime.of(2026, 12, 9, 9, 0, 0), StatusSubmissao.CONCLUIDA)));
        when(notasSubmissaoConsulta.notasDasConcluidas(eq(Set.of()))).thenReturn(Map.of());

        ArquivoExportacaoDto arquivo = service.exportarResultadosDaAtividade(PROFESSOR_ID, 12L);

        assertThat(texto(arquivo)).isEqualTo(CABECALHO
                + "Ana;2021001;Lista 1;2;2026-12-10 10:00:00;Em fila;\r\n");
        verify(notasSubmissaoConsulta).notasDasConcluidas(Set.of());
    }

    @Test
    void submissaoConcluidaSemAvaliacaoTemNotaVaziaENuncaZero() {
        AtividadeModel atividade = criarAtividade(12L, "Lista 1");
        turma.adicionarEstudante(criarEstudante(1L, "Ana", "2021001"));
        stubAcessoDaAtividade(atividade);
        when(submissaoRepository.findResumosParaExportacao(Set.of(12L))).thenReturn(List.of(
                resumo(401L, 1L, 12L, 1, LocalDateTime.of(2026, 12, 10, 10, 0, 0), StatusSubmissao.CONCLUIDA)));
        when(notasSubmissaoConsulta.notasDasConcluidas(eq(Set.of(401L)))).thenReturn(Map.of());

        ArquivoExportacaoDto arquivo = service.exportarResultadosDaAtividade(PROFESSOR_ID, 12L);

        assertThat(texto(arquivo)).isEqualTo(CABECALHO
                + "Ana;2021001;Lista 1;1;2026-12-10 10:00:00;Concluída;\r\n");
    }

    @Test
    void atividadeInexistenteLancaResourceNotFound() {
        when(professorRepository.existsById(PROFESSOR_ID)).thenReturn(true);
        when(atividadeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.exportarResultadosDaAtividade(PROFESSOR_ID, 99L))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(turmaRepository, submissaoRepository, notasSubmissaoConsulta);
    }

    @Test
    void professorInexistenteNaAtividadeLancaResourceNotFound() {
        when(professorRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.exportarResultadosDaAtividade(99L, 12L))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(atividadeRepository, turmaRepository, submissaoRepository, notasSubmissaoConsulta);
    }

    @Test
    void professorNaoResponsavelNaoExportaAtividade() {
        AtividadeModel atividade = criarAtividade(12L, "Lista 1");
        when(professorRepository.existsById(2L)).thenReturn(true);
        when(atividadeRepository.findById(12L)).thenReturn(Optional.of(atividade));
        when(turmaRepository.buscarComEstudantes(TURMA_ID)).thenReturn(Optional.of(turma));

        assertThatThrownBy(() -> service.exportarResultadosDaAtividade(2L, 12L))
                .isInstanceOf(AcessoNegadoException.class);
        verifyNoInteractions(submissaoRepository, notasSubmissaoConsulta);
    }

    // ---------- turma ----------

    @Test
    void exportaTurmaComUmaLinhaPorEstudanteEPorAtividadeOrdenadaPorTituloENome() {
        AtividadeModel lista2 = criarAtividade(21L, "Lista 2");
        AtividadeModel lista1 = criarAtividade(20L, "Lista 1");
        turma.adicionarEstudante(criarEstudante(2L, "Bia", "2021002"));
        turma.adicionarEstudante(criarEstudante(1L, "Ana", "2021001"));

        when(professorRepository.existsById(PROFESSOR_ID)).thenReturn(true);
        when(turmaRepository.buscarComEstudantes(TURMA_ID)).thenReturn(Optional.of(turma));
        when(submissaoRepository.findResumosParaExportacao(Set.of(20L, 21L))).thenReturn(List.of(
                resumo(201L, 1L, 21L, 1, LocalDateTime.of(2026, 12, 12, 15, 0, 0), StatusSubmissao.CONCLUIDA)));
        when(notasSubmissaoConsulta.notasDasConcluidas(eq(Set.of(201L))))
                .thenReturn(Map.of(201L, new BigDecimal("9")));

        ArquivoExportacaoDto arquivo = service.exportarResultadosDaTurma(PROFESSOR_ID, TURMA_ID);

        assertThat(lista1.getTitulo()).isEqualTo("Lista 1");
        assertThat(lista2.getTitulo()).isEqualTo("Lista 2");
        assertThat(arquivo.nomeArquivo()).isEqualTo("resultados-turma-5.csv");
        assertThat(texto(arquivo)).isEqualTo(CABECALHO
                + "Ana;2021001;Lista 1;0;;Sem submissão;\r\n"
                + "Bia;2021002;Lista 1;0;;Sem submissão;\r\n"
                + "Ana;2021001;Lista 2;1;2026-12-12 15:00:00;Concluída;9\r\n"
                + "Bia;2021002;Lista 2;0;;Sem submissão;\r\n");
    }

    @Test
    void turmaSemAtividadesGeraSomenteCabecalhoSemConsultarSubmissoes() {
        turma.adicionarEstudante(criarEstudante(1L, "Ana", "2021001"));
        when(professorRepository.existsById(PROFESSOR_ID)).thenReturn(true);
        when(turmaRepository.buscarComEstudantes(TURMA_ID)).thenReturn(Optional.of(turma));

        ArquivoExportacaoDto arquivo = service.exportarResultadosDaTurma(PROFESSOR_ID, TURMA_ID);

        assertThat(texto(arquivo)).isEqualTo(CABECALHO);
        verifyNoInteractions(submissaoRepository, notasSubmissaoConsulta);
    }

    @Test
    void turmaSemEstudantesGeraSomenteCabecalhoSemConsultarSubmissoes() {
        criarAtividade(20L, "Lista 1");
        when(professorRepository.existsById(PROFESSOR_ID)).thenReturn(true);
        when(turmaRepository.buscarComEstudantes(TURMA_ID)).thenReturn(Optional.of(turma));

        ArquivoExportacaoDto arquivo = service.exportarResultadosDaTurma(PROFESSOR_ID, TURMA_ID);

        assertThat(texto(arquivo)).isEqualTo(CABECALHO);
        verifyNoInteractions(submissaoRepository, notasSubmissaoConsulta);
    }

    @Test
    void turmaInexistenteLancaResourceNotFound() {
        when(professorRepository.existsById(PROFESSOR_ID)).thenReturn(true);
        when(turmaRepository.buscarComEstudantes(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.exportarResultadosDaTurma(PROFESSOR_ID, 99L))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(submissaoRepository, notasSubmissaoConsulta);
    }

    @Test
    void professorInexistenteNaTurmaLancaResourceNotFound() {
        when(professorRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.exportarResultadosDaTurma(99L, TURMA_ID))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(turmaRepository, submissaoRepository, notasSubmissaoConsulta);
    }

    @Test
    void professorNaoResponsavelNaoExportaTurma() {
        when(professorRepository.existsById(2L)).thenReturn(true);
        when(turmaRepository.buscarComEstudantes(TURMA_ID)).thenReturn(Optional.of(turma));

        assertThatThrownBy(() -> service.exportarResultadosDaTurma(2L, TURMA_ID))
                .isInstanceOf(AcessoNegadoException.class);
        verifyNoInteractions(submissaoRepository, notasSubmissaoConsulta);
    }

    // ---------- auxiliares ----------

    private void stubAcessoDaAtividade(AtividadeModel atividade) {
        when(professorRepository.existsById(PROFESSOR_ID)).thenReturn(true);
        when(atividadeRepository.findById(atividade.getId())).thenReturn(Optional.of(atividade));
        when(turmaRepository.buscarComEstudantes(TURMA_ID)).thenReturn(Optional.of(turma));
    }

    private AtividadeModel criarAtividade(Long id, String titulo) {
        AtividadeModel atividade = new AtividadeModel(titulo, "Descrição", LocalDateTime.of(2027, 1, 1, 0, 0));
        ReflectionTestUtils.setField(atividade, "id", id);
        turma.adicionarAtividade(atividade);
        return atividade;
    }

    private static EstudanteModel criarEstudante(Long id, String nome, String matricula) {
        EstudanteModel estudante = new EstudanteModel(nome, matricula, nome.toLowerCase() + "@email.com");
        estudante.setId(id);
        return estudante;
    }

    private static SubmissaoExportacaoProjection resumo(
            Long id, Long estudanteId, Long atividadeId, Integer versao,
            LocalDateTime dataHora, StatusSubmissao status) {
        return new ResumoFake(id, estudanteId, atividadeId, versao, dataHora, status);
    }

    private static String texto(ArquivoExportacaoDto arquivo) {
        byte[] bytes = arquivo.conteudo();
        return new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
    }

    private record ResumoFake(
            Long id, Long estudanteId, Long atividadeId, Integer versao,
            LocalDateTime dataHoraSubmissao, StatusSubmissao status)
            implements SubmissaoExportacaoProjection {

        @Override
        public Long getId() {
            return id;
        }

        @Override
        public Long getEstudanteId() {
            return estudanteId;
        }

        @Override
        public Long getAtividadeId() {
            return atividadeId;
        }

        @Override
        public Integer getVersao() {
            return versao;
        }

        @Override
        public LocalDateTime getDataHoraSubmissao() {
            return dataHoraSubmissao;
        }

        @Override
        public StatusSubmissao getStatus() {
            return status;
        }
    }
}