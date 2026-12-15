package br.com.psoft.arena.services.exportacao;

import java.math.BigDecimal;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.psoft.arena.dtos.exportacao.ArquivoExportacaoDto;
import br.com.psoft.arena.dtos.exportacao.ResultadoExportacaoDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.professor.ProfessorRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoExportacaoProjection;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;
import br.com.psoft.arena.services.avaliacao.NotasSubmissaoConsulta;
import lombok.RequiredArgsConstructor;

/**
 * Implementação da exportação de resultados em CSV (US20).
 *
 * <p>A nota exportada é a da avaliação da <b>última submissão</b> do estudante na
 * atividade, e só existe quando essa submissão está {@code CONCLUIDA}. Caso contrário
 * (sem avaliação, em processamento ou em falha), a nota fica vazia, nunca zero,
 * seguindo a mesma regra da US14.
 */
@Service
@RequiredArgsConstructor
public class ExportacaoResultadosServiceImpl implements ExportacaoResultadosService {

    private final AtividadeRepository atividadeRepository;
    private final TurmaRepository turmaRepository;
    private final SubmissaoRepository submissaoRepository;
    private final ProfessorRepository professorRepository;
    private final NotasSubmissaoConsulta notasSubmissaoConsulta;

    @Override
    @Transactional(readOnly = true)
    public ArquivoExportacaoDto exportarResultadosDaAtividade(Long professorId, Long atividadeId) {
        garantirProfessorExistente(professorId);
        AtividadeModel atividade = atividadeRepository.findById(atividadeId)
                .orElseThrow(() -> new ResourceNotFoundException("Atividade", atividadeId));
        TurmaModel turma = buscarTurmaComEstudantes(atividade.getTurma().getId());
        garantirProfessorResponsavel(turma, professorId);

        List<ResultadoExportacaoDto> linhas = montarLinhas(turma, List.of(atividade));
        return new ArquivoExportacaoDto(
                "resultados-atividade-" + atividadeId + ".csv", GeradorCsv.gerarBytes(linhas));
    }

    @Override
    @Transactional(readOnly = true)
    public ArquivoExportacaoDto exportarResultadosDaTurma(Long professorId, Long turmaId) {
        garantirProfessorExistente(professorId);
        TurmaModel turma = buscarTurmaComEstudantes(turmaId);
        garantirProfessorResponsavel(turma, professorId);

        List<ResultadoExportacaoDto> linhas = montarLinhas(turma, turma.getAtividades());
        return new ArquivoExportacaoDto(
                "resultados-turma-" + turmaId + ".csv", GeradorCsv.gerarBytes(linhas));
    }

    private TurmaModel buscarTurmaComEstudantes(Long turmaId) {
        return turmaRepository.buscarComEstudantes(turmaId)
                .orElseThrow(() -> new ResourceNotFoundException("Turma", turmaId));
    }

    /** Mesma verificação da US14: professor inexistente resulta em 404. */
    private void garantirProfessorExistente(Long professorId) {
        if (!professorRepository.existsById(professorId)) {
            throw new ResourceNotFoundException("Professor", professorId);
        }
    }

    /**
     * Mesma regra da US14 (ConsultaSubmissaoProfessorServiceImpl.validarAcesso):
     * só o professor responsável pela turma tem acesso.
     */
    private void garantirProfessorResponsavel(TurmaModel turma, Long professorId) {
        if (!turma.getProfessorResponsavel().getId().equals(professorId)) {
            throw new AcessoNegadoException(
                    "O professor " + professorId + " não é responsável pela turma " + turma.getId() + ".");
        }
    }

    private List<ResultadoExportacaoDto> montarLinhas(TurmaModel turma, Collection<AtividadeModel> atividades) {
        Collator collator = Collator.getInstance(Locale.forLanguageTag("pt-BR"));
        collator.setStrength(Collator.PRIMARY); // ignora maiúsculas e acentos
        Comparator<String> porTexto = collator::compare;

        List<AtividadeModel> atividadesOrdenadas = atividades.stream()
                .sorted(Comparator.comparing(AtividadeModel::getTitulo, porTexto)
                        .thenComparing(AtividadeModel::getId))
                .toList();
        List<EstudanteModel> estudantesOrdenados = turma.getEstudantes().stream()
                .sorted(Comparator.comparing(EstudanteModel::getNome, porTexto)
                        .thenComparing(EstudanteModel::getMatricula))
                .toList();

        if (atividadesOrdenadas.isEmpty() || estudantesOrdenados.isEmpty()) {
            return List.of();
        }

        Set<Long> atividadeIds = atividadesOrdenadas.stream()
                .map(AtividadeModel::getId)
                .collect(Collectors.toSet());

        // Cada lista fica da maior para a menor versão: o primeiro item é a última submissão.
        Map<ParEstudanteAtividade, List<SubmissaoExportacaoProjection>> submissoes = new HashMap<>();
        for (SubmissaoExportacaoProjection s : submissaoRepository.findResumosParaExportacao(atividadeIds)) {
            submissoes.computeIfAbsent(
                    new ParEstudanteAtividade(s.getEstudanteId(), s.getAtividadeId()),
                    k -> new ArrayList<>()).add(s);
        }

        Map<Long, BigDecimal> notas = buscarNotasDasUltimasSubmissoes(submissoes.values());

        List<ResultadoExportacaoDto> linhas = new ArrayList<>();
        for (AtividadeModel atividade : atividadesOrdenadas) {
            for (EstudanteModel estudante : estudantesOrdenados) {
                List<SubmissaoExportacaoProjection> doPar = submissoes.get(
                        new ParEstudanteAtividade(estudante.getId(), atividade.getId()));
                if (doPar == null || doPar.isEmpty()) {
                    linhas.add(ResultadoExportacaoDto.semSubmissao(
                            estudante.getNome(), estudante.getMatricula(), atividade.getTitulo()));
                    continue;
                }
                SubmissaoExportacaoProjection ultima = doPar.get(0);
                linhas.add(new ResultadoExportacaoDto(
                        estudante.getNome(),
                        estudante.getMatricula(),
                        atividade.getTitulo(),
                        doPar.size(),
                        ultima.getDataHoraSubmissao(),
                        ultima.getStatus(),
                        notas.get(ultima.getId())));
            }
        }
        return linhas;
    }

    /** Busca a nota só das últimas submissões que estão {@code CONCLUIDA}. */
    private Map<Long, BigDecimal> buscarNotasDasUltimasSubmissoes(
            Collection<List<SubmissaoExportacaoProjection>> grupos) {
        Set<Long> idsUltimasConcluidas = grupos.stream()
                .map(g -> g.get(0))
                .filter(s -> s.getStatus() == StatusSubmissao.CONCLUIDA)
                .map(SubmissaoExportacaoProjection::getId)
                .collect(Collectors.toSet());
        return notasSubmissaoConsulta.notasDasConcluidas(idsUltimasConcluidas);
    }

    private record ParEstudanteAtividade(Long estudanteId, Long atividadeId) {
        private ParEstudanteAtividade {
            Objects.requireNonNull(estudanteId);
            Objects.requireNonNull(atividadeId);
        }
    }
}