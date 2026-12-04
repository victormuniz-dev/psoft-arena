package br.com.psoft.arena.services.desempenho;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.psoft.arena.dtos.avaliacao.AvaliacaoResponseDto;
import br.com.psoft.arena.dtos.desempenho.DesempenhoAtividadeResponseDto;
import br.com.psoft.arena.dtos.desempenho.DesempenhoEstudanteDetalheResponseDto;
import br.com.psoft.arena.dtos.desempenho.DesempenhoEstudanteResponseDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.professor.ProfessorRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;
import br.com.psoft.arena.services.desempenho.CalculadoraEstatisticasDesempenho.EstatisticasNotas;
import lombok.RequiredArgsConstructor;

/**
 * Implementação do {@link DesempenhoAtividadeService} (US15).
 *
 * <p>Regras aplicadas em todas as consultas:
 * <ul>
 *   <li>o professor deve existir (404) e ser o responsável pela turma (403);</li>
 *   <li>a atividade deve existir (404) e estar concluída (422);</li>
 *   <li>o universo de estudantes é o da turma da atividade;</li>
 *   <li>para cada estudante, vale apenas a <b>última versão</b> submetida;</li>
 *   <li>só conta como nota a avaliação de uma submissão com status
 *       {@link StatusSubmissao#CONCLUIDA}.</li>
 * </ul>
 *
 * <p>A classe é {@code readOnly}: nenhuma operação altera dados. A transação
 * também mantém a sessão aberta para carregar os resultados por LLM (lazy) ao
 * montar o detalhe individual.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DesempenhoAtividadeServiceImpl implements DesempenhoAtividadeService {

    private final AtividadeRepository atividadeRepository;
    private final TurmaRepository turmaRepository;
    private final SubmissaoRepository submissaoRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final ProfessorRepository professorRepository;
    private final CalculadoraEstatisticasDesempenho calculadora;

    /**
     * {@inheritDoc}
     *
     * <p>Média, maior e menor nota são calculadas apenas sobre as avaliações
     * concluídas; sem nenhuma, os três valores ficam {@code null}.
     */
    @Override
    public DesempenhoAtividadeResponseDto consultarDesempenho(Long professorId, Long atividadeId) {
        DadosDesempenho dados = carregarDados(professorId, atividadeId);

        List<BigDecimal> notas = dados.estudantes().stream()
                .map(estudante -> notaDoEstudante(dados, estudante.getId()))
                .filter(Objects::nonNull)
                .toList();

        EstatisticasNotas estatisticas = calculadora.calcular(notas);

        return new DesempenhoAtividadeResponseDto(
                dados.atividade().getId(),
                dados.atividade().getTitulo(),
                dados.estudantes().size(),
                dados.submissoesPorEstudante().size(),
                notas.size(),
                estatisticas.media(),
                estatisticas.maior(),
                estatisticas.menor());
    }

    /**
     * {@inheritDoc}
     *
     * <p>A lista inclui todos os estudantes da turma, ordenados por nome. Quem não
     * submeteu aparece com {@code realizouSubmissao = false} e demais campos nulos.
     */
    @Override
    public List<DesempenhoEstudanteResponseDto> listarDesempenhoEstudantes(Long professorId, Long atividadeId) {
        DadosDesempenho dados = carregarDados(professorId, atividadeId);

        return dados.estudantes().stream()
                .map(estudante -> montarLinha(dados, estudante))
                .toList();
    }

    /**
     * {@inheritDoc}
     *
     * @throws ResourceNotFoundException se o estudante não pertencer à turma da atividade
     */
    @Override
    public DesempenhoEstudanteDetalheResponseDto consultarDesempenhoEstudante(
            Long professorId, Long atividadeId, Long estudanteId) {
        DadosDesempenho dados = carregarDados(professorId, atividadeId);

        EstudanteModel estudante = dados.estudantes().stream()
                .filter(e -> e.getId().equals(estudanteId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "O estudante " + estudanteId + " não pertence à turma da atividade " + atividadeId));

        SubmissaoModel submissao = dados.submissoesPorEstudante().get(estudanteId);
        if (submissao == null) {
            return new DesempenhoEstudanteDetalheResponseDto(
                    estudante.getId(), estudante.getNome(), estudante.getMatricula(),
                    null, null, null, null);
        }

        // O detalhe usa a consulta com os resultados por LLM carregados.
        AvaliacaoResponseDto avaliacao = null;
        if (submissao.getStatus() == StatusSubmissao.CONCLUIDA) {
            avaliacao = avaliacaoRepository.findBySubmissaoId(submissao.getId())
                    .map(AvaliacaoResponseDto::de)
                    .orElse(null);
        }

        return new DesempenhoEstudanteDetalheResponseDto(
                estudante.getId(), estudante.getNome(), estudante.getMatricula(),
                submissao.getId(), submissao.getVersao(), submissao.getStatus(), avaliacao);
    }

    // ------------------------------------------------------------------
    // Auxiliares
    // ------------------------------------------------------------------

    /**
     * Carrega e valida tudo o que as três consultas precisam, em poucas queries:
     * professor, atividade, turma com estudantes, últimas versões das submissões
     * e as avaliações das submissões concluídas.
     *
     * @throws ResourceNotFoundException se o professor, a atividade ou a turma não existirem
     * @throws AcessoNegadoException     se o professor não for responsável pela turma da atividade
     * @throws BusinessRuleException     se a atividade ainda não estiver concluída
     */
    private DadosDesempenho carregarDados(Long professorId, Long atividadeId) {
        if (professorId == null || !professorRepository.existsById(professorId)) {
            throw new ResourceNotFoundException("Professor", professorId);
        }

        AtividadeModel atividade = atividadeRepository.findById(atividadeId)
                .orElseThrow(() -> new ResourceNotFoundException("Atividade não encontrada: " + atividadeId));

        if (!atividade.getTurma().getProfessorResponsavel().getId().equals(professorId)) {
            throw new AcessoNegadoException(
                    "O professor " + professorId + " não é responsável pela turma da atividade "
                            + atividadeId + ".");
        }

        if (!atividade.estaConcluida()) {
            throw new BusinessRuleException(
                    "O desempenho só pode ser consultado para atividades concluídas.");
        }

        TurmaModel turma = turmaRepository.buscarComEstudantes(atividade.getTurma().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Turma da atividade não encontrada."));

        List<EstudanteModel> estudantes = turma.getEstudantes().stream()
                .sorted(Comparator.comparing(EstudanteModel::getNome))
                .toList();
        Set<Long> idsDaTurma = estudantes.stream()
                .map(EstudanteModel::getId)
                .collect(Collectors.toSet());

        // Descarta submissões de quem já saiu da turma, para manter os números coerentes.
        Map<Long, SubmissaoModel> submissoesPorEstudante = submissaoRepository
                .findUltimasVersoesPorAtividade(atividadeId).stream()
                .filter(s -> idsDaTurma.contains(s.getEstudante().getId()))
                .collect(Collectors.toMap(s -> s.getEstudante().getId(), Function.identity()));

        List<Long> idsConcluidas = submissoesPorEstudante.values().stream()
                .filter(s -> s.getStatus() == StatusSubmissao.CONCLUIDA)
                .map(SubmissaoModel::getId)
                .toList();

        Map<Long, AvaliacaoModel> avaliacoesPorSubmissao = idsConcluidas.isEmpty()
                ? Map.of()
                : avaliacaoRepository.findBySubmissaoIdIn(idsConcluidas).stream()
                        .collect(Collectors.toMap(a -> a.getSubmissao().getId(), Function.identity()));

        return new DadosDesempenho(atividade, estudantes, submissoesPorEstudante, avaliacoesPorSubmissao);
    }

    /**
     * Retorna a nota do estudante ou {@code null} se ele não submeteu ou se a
     * avaliação ainda não foi concluída.
     */
    private BigDecimal notaDoEstudante(DadosDesempenho dados, Long estudanteId) {
        SubmissaoModel submissao = dados.submissoesPorEstudante().get(estudanteId);
        if (submissao == null) {
            return null;
        }
        AvaliacaoModel avaliacao = dados.avaliacoesPorSubmissao().get(submissao.getId());
        return avaliacao == null ? null : avaliacao.getNotaFinal().getNota();
    }

    /** Monta uma linha da lista individual; sem submissão, os dados dela ficam nulos. */
    private DesempenhoEstudanteResponseDto montarLinha(DadosDesempenho dados, EstudanteModel estudante) {
        SubmissaoModel submissao = dados.submissoesPorEstudante().get(estudante.getId());

        return new DesempenhoEstudanteResponseDto(
                estudante.getId(),
                estudante.getNome(),
                estudante.getMatricula(),
                submissao != null,
                submissao == null ? null : submissao.getId(),
                submissao == null ? null : submissao.getVersao(),
                submissao == null ? null : submissao.getStatus(),
                notaDoEstudante(dados, estudante.getId()));
    }

    /**
     * Dados já carregados e validados de uma atividade concluída.
     *
     * @param atividade               a atividade consultada
     * @param estudantes              estudantes da turma, ordenados por nome
     * @param submissoesPorEstudante  última versão de cada estudante, indexada pelo id do estudante
     * @param avaliacoesPorSubmissao  avaliações das submissões concluídas, indexadas pelo id da submissão
     */
    private record DadosDesempenho(
            AtividadeModel atividade,
            List<EstudanteModel> estudantes,
            Map<Long, SubmissaoModel> submissoesPorEstudante,
            Map<Long, AvaliacaoModel> avaliacoesPorSubmissao) {
    }
}