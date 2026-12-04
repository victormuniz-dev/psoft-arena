package br.com.psoft.arena.services.desempenho;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.psoft.arena.dtos.desempenho.DesempenhoAtividadeEstudanteDto;
import br.com.psoft.arena.dtos.desempenho.DesempenhoEstudanteTurmaResponseDto;
import br.com.psoft.arena.dtos.desempenho.IndicadoresDesempenhoEstudanteDto;
import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoNotaProjection;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.estudante.EstudanteRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoResumoProjection;
import br.com.psoft.arena.repositories.turma.TurmaRepository;
import br.com.psoft.arena.services.desempenho.CalculadoraEstatisticasDesempenho.EstatisticasNotas;
import lombok.RequiredArgsConstructor;

/**
 * Implementação da consulta de desempenho do estudante em uma turma (US16).
 *
 * <p>A consulta é somente leitura e valida, nesta ordem, que o estudante existe,
 * que a turma existe e que o estudante está matriculado nela. Depois carrega em
 * lote as atividades da turma, o resumo das submissões do estudante nessas
 * atividades e as notas das últimas submissões concluídas, evitando consultas
 * por atividade. As consultas usam projeções: o {@code codigoFonte} das
 * submissões e os resultados de LLM das avaliações não são carregados.
 *
 * <p>A nota de uma atividade só é exposta quando a <b>última</b> submissão do
 * estudante está {@link StatusSubmissao#CONCLUIDA} e possui avaliação
 * persistida com nota. Avaliação ausente não vira zero e submissões em fila,
 * processando ou em falha não expõem a nota de versões anteriores. As notas por
 * atividade e os indicadores são normalizados em duas casas decimais com
 * {@link java.math.RoundingMode#HALF_UP}.
 *
 * <p><b>Limitação de autenticação:</b> a rota usa {@code estudanteId} como
 * identificador do recurso, mas o sistema ainda não autentica o requisitante. A
 * validação do vínculo estudante-turma não garante a identidade de quem realiza
 * a requisição. A proteção efetiva depende da implementação futura de
 * autenticação e autorização; esta consulta não é segura contra acesso cruzado
 * entre estudantes enquanto isso não existir.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DesempenhoEstudanteTurmaServiceImpl implements DesempenhoEstudanteTurmaService {

    private static final int ESCALA_NOTA = 2;
    private static final RoundingMode ARREDONDAMENTO_NOTA = RoundingMode.HALF_UP;

    private final EstudanteRepository estudanteRepository;
    private final TurmaRepository turmaRepository;
    private final AtividadeRepository atividadeRepository;
    private final SubmissaoRepository submissaoRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final CalculadoraEstatisticasDesempenho calculadora;

    @Override
    public DesempenhoEstudanteTurmaResponseDto consultarDesempenho(Long estudanteId, Long turmaId) {
        EstudanteModel estudante = estudanteRepository.findById(estudanteId)
                .orElseThrow(() -> new ResourceNotFoundException("Estudante", estudanteId));

        TurmaModel turma = turmaRepository.findById(turmaId)
                .orElseThrow(() -> new ResourceNotFoundException("Turma", turmaId));

        if (!turmaRepository.existeEstudanteNaTurma(turmaId, estudanteId)) {
            throw new BusinessRuleException("O estudante não participa desta turma");
        }

        List<AtividadeModel> atividades = atividadeRepository.findByTurmaId(turmaId).stream()
                .sorted(Comparator.comparing(AtividadeModel::getId))
                .toList();

        List<SubmissaoResumoProjection> submissoes = atividades.isEmpty()
                ? List.of()
                : submissaoRepository
                        .findByEstudanteIdAndAtividadeIdInOrderByAtividadeIdAscVersaoDesc(
                                estudanteId,
                                atividades.stream().map(AtividadeModel::getId).toList());

        Map<Long, Integer> quantidadePorAtividade = new HashMap<>();
        Map<Long, SubmissaoResumoProjection> ultimaPorAtividade = new HashMap<>();

        for (SubmissaoResumoProjection submissao : submissoes) {
            quantidadePorAtividade.merge(submissao.getAtividadeId(), 1, Integer::sum);
            ultimaPorAtividade.merge(
                    submissao.getAtividadeId(),
                    submissao,
                    (atual, candidata) -> candidata.getVersao() > atual.getVersao()
                            ? candidata
                            : atual);
        }

        Map<Long, BigDecimal> notasPorSubmissao = carregarNotasDasUltimasSubmissoes(ultimaPorAtividade);

        List<DesempenhoAtividadeEstudanteDto> desempenhoPorAtividade = atividades.stream()
                .map(atividade -> montarAtividade(
                        atividade,
                        quantidadePorAtividade.getOrDefault(atividade.getId(), 0),
                        ultimaPorAtividade.get(atividade.getId()),
                        notasPorSubmissao))
                .toList();

        List<BigDecimal> notas = desempenhoPorAtividade.stream()
                .map(DesempenhoAtividadeEstudanteDto::nota)
                .filter(Objects::nonNull)
                .toList();

        EstatisticasNotas estatisticas = calculadora.calcular(notas);

        return new DesempenhoEstudanteTurmaResponseDto(
                turma.getId(),
                turma.getNome(),
                estudante.getId(),
                estudante.getNome(),
                desempenhoPorAtividade,
                new IndicadoresDesempenhoEstudanteDto(
                        estatisticas.media(),
                        estatisticas.maior(),
                        estatisticas.menor(),
                        notas.size()));
    }

    /**
     * Carrega em lote as notas das últimas submissões concluídas. Submissões em
     * outros estados e avaliações ausentes ou sem nota ficam de fora do mapa.
     */
    private Map<Long, BigDecimal> carregarNotasDasUltimasSubmissoes(
            Map<Long, SubmissaoResumoProjection> ultimaPorAtividade) {
        List<Long> submissaoIds = ultimaPorAtividade.values().stream()
                .filter(submissao -> submissao.getStatus() == StatusSubmissao.CONCLUIDA)
                .map(SubmissaoResumoProjection::getId)
                .toList();

        if (submissaoIds.isEmpty()) {
            return Map.of();
        }

        return avaliacaoRepository.findNotasBySubmissaoIdIn(submissaoIds).stream()
                .filter(avaliacao -> avaliacao.getNota() != null)
                .collect(Collectors.toMap(
                        AvaliacaoNotaProjection::getSubmissaoId,
                        AvaliacaoNotaProjection::getNota,
                        (primeira, segunda) -> primeira));
    }

    private DesempenhoAtividadeEstudanteDto montarAtividade(
            AtividadeModel atividade,
            int quantidadeSubmissoes,
            SubmissaoResumoProjection ultimaSubmissao,
            Map<Long, BigDecimal> notasPorSubmissao) {
        if (ultimaSubmissao == null) {
            return new DesempenhoAtividadeEstudanteDto(
                    atividade.getId(),
                    atividade.getTitulo(),
                    atividade.getStatus(),
                    0,
                    null,
                    null,
                    null,
                    null);
        }

        BigDecimal nota = notasPorSubmissao.get(ultimaSubmissao.getId());
        BigDecimal notaNormalizada = nota == null
                ? null
                : nota.setScale(ESCALA_NOTA, ARREDONDAMENTO_NOTA);

        return new DesempenhoAtividadeEstudanteDto(
                atividade.getId(),
                atividade.getTitulo(),
                atividade.getStatus(),
                quantidadeSubmissoes,
                ultimaSubmissao.getId(),
                ultimaSubmissao.getVersao(),
                ultimaSubmissao.getStatus(),
                notaNormalizada);
    }
}
