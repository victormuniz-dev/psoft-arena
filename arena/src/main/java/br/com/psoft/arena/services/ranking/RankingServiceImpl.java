package br.com.psoft.arena.services.ranking;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.psoft.arena.dtos.ranking.ItemRankingDto;
import br.com.psoft.arena.dtos.ranking.PontuacaoEstudanteDto;
import br.com.psoft.arena.dtos.ranking.RankingResponseDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoExportacaoProjection;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;
import br.com.psoft.arena.services.avaliacao.NotasSubmissaoConsulta;
import lombok.RequiredArgsConstructor;

/**
 * Implementação do serviço de consulta e cálculo de ranking de atividade e
 * turma (US17).
 *
 * <p>Considera todos os estudantes participantes da turma e aplica a regra de
 * pontuação sobre a última submissão de cada atividade. Estudantes sem
 * submissão ou sem nota válida na última submissão recebem pontuação zero.
 * As consultas de submissões e notas são feitas em lote, sem carregar o código
 * fonte ({@code @Lob}) das submissões.
 */
@Service
@RequiredArgsConstructor
public class RankingServiceImpl implements RankingService {

    private final TurmaRepository turmaRepository;
    private final AtividadeRepository atividadeRepository;
    private final SubmissaoRepository submissaoRepository;
    private final NotasSubmissaoConsulta notasSubmissaoConsulta;

    /**
     * {@inheritDoc}
     *
     * @throws ResourceNotFoundException se a atividade ou turma não for encontrada.
     * @throws AcessoNegadoException se o usuário não for o professor responsável nem estudante da turma.
     */
    @Override
    @Transactional(readOnly = true)
    public RankingResponseDto consultarRankingAtividade(Long atividadeId, Long usuarioId) {
        AtividadeModel atividade = atividadeRepository.findById(atividadeId)
            .orElseThrow(() -> new ResourceNotFoundException("Atividade", atividadeId));

        TurmaModel turma = turmaRepository.buscarComEstudantes(atividade.getTurma().getId())
            .orElseThrow(() -> new ResourceNotFoundException("Turma", atividade.getTurma().getId()));

        validarPermissaoAcesso(turma, usuarioId);

        Map<Long, SubmissaoExportacaoProjection> ultimaPorEstudante = ultimasPorEstudanteEAtividade(
            submissaoRepository.findResumosParaExportacao(List.of(atividadeId))
        ).getOrDefault(atividadeId, Map.of());

        Map<Long, BigDecimal> notas = notasDasUltimasConcluidas(ultimaPorEstudante.values());

        List<PontuacaoEstudanteDto> pontuacao = turma.getEstudantes().stream()
            .map(estudante -> new PontuacaoEstudanteDto(
                estudante.getId(),
                estudante.getNome(),
                pontuacaoDaUltima(ultimaPorEstudante.get(estudante.getId()), notas)
            ))
            .toList();

        return RankingResponseDto.builder()
            .referenciaId(atividade.getId())
            .titulo(atividade.getTitulo())
            .tipo("ATIVIDADE")
            .classificacao(calcularPosicoesComEmpate(pontuacao))
            .build();
    }

    /**
     * {@inheritDoc}
     *
     * @throws ResourceNotFoundException se a turma não for encontrada.
     * @throws AcessoNegadoException se o usuário não for o professor responsável nem estudante da turma.
     */
    @Override
    @Transactional(readOnly = true)
    public RankingResponseDto consultarRankingTurma(Long turmaId, Long usuarioId) {
        TurmaModel turma = turmaRepository.buscarComEstudantes(turmaId)
            .orElseThrow(() -> new ResourceNotFoundException("Turma", turmaId));

        validarPermissaoAcesso(turma, usuarioId);

        List<AtividadeModel> atividades = atividadeRepository.findByTurmaId(turmaId);
        List<Long> atividadeIds = atividades.stream().map(AtividadeModel::getId).toList();

        Map<Long, Map<Long, SubmissaoExportacaoProjection>> ultimasPorAtividade =
            atividadeIds.isEmpty() ? Map.of() : ultimasPorEstudanteEAtividade(
                submissaoRepository.findResumosParaExportacao(atividadeIds)
            );

        List<SubmissaoExportacaoProjection> ultimas = ultimasPorAtividade.values().stream()
            .flatMap(porEstudante -> porEstudante.values().stream())
            .toList();
        Map<Long, BigDecimal> notas = notasDasUltimasConcluidas(ultimas);

        Map<Long, BigDecimal> somaNotasPorEstudante = new HashMap<>();
        for (EstudanteModel estudante : turma.getEstudantes()) {
            somaNotasPorEstudante.put(estudante.getId(), BigDecimal.ZERO);
        }
        for (Map.Entry<Long, Map<Long, SubmissaoExportacaoProjection>> entry : ultimasPorAtividade.entrySet()) {
            for (Map.Entry<Long, SubmissaoExportacaoProjection> submissaoEntry : entry.getValue().entrySet()) {
                Long estudanteId = submissaoEntry.getKey();
                if (!somaNotasPorEstudante.containsKey(estudanteId)) {
                    continue;
                }
                BigDecimal nota = pontuacaoDaUltima(submissaoEntry.getValue(), notas);
                if (nota.compareTo(BigDecimal.ZERO) > 0) {
                    somaNotasPorEstudante.merge(estudanteId, nota, BigDecimal::add);
                }
            }
        }

        List<PontuacaoEstudanteDto> pontuacao = turma.getEstudantes().stream()
            .map(estudante -> new PontuacaoEstudanteDto(
                estudante.getId(),
                estudante.getNome(),
                somaNotasPorEstudante.getOrDefault(estudante.getId(), BigDecimal.ZERO)
            ))
            .toList();

        return RankingResponseDto.builder()
            .referenciaId(turma.getId())
            .titulo(turma.getNome())
            .tipo("TURMA")
            .classificacao(calcularPosicoesComEmpate(pontuacao))
            .build();
    }

    /**
     * Agrupa os resumos pela atividade e, dentro dela, pelo estudante, mantendo
     * apenas a primeira submissão encontrada para cada par. Como a consulta
     * ordena por versão decrescente, a primeira é a última versão.
     */
    private Map<Long, Map<Long, SubmissaoExportacaoProjection>> ultimasPorEstudanteEAtividade(
        List<SubmissaoExportacaoProjection> resumos
    ) {
        Map<Long, Map<Long, SubmissaoExportacaoProjection>> ultimas = new LinkedHashMap<>();
        for (SubmissaoExportacaoProjection resumo : resumos) {
            ultimas.computeIfAbsent(resumo.getAtividadeId(), id -> new LinkedHashMap<>())
                .putIfAbsent(resumo.getEstudanteId(), resumo);
        }
        return ultimas;
    }

    /**
     * Busca em lote as notas das últimas submissões concluídas.
     */
    private Map<Long, BigDecimal> notasDasUltimasConcluidas(Collection<SubmissaoExportacaoProjection> ultimas) {
        List<Long> idsConcluidas = ultimas.stream()
            .filter(resumo -> resumo.getStatus() == StatusSubmissao.CONCLUIDA)
            .map(SubmissaoExportacaoProjection::getId)
            .toList();
        return notasSubmissaoConsulta.notasDasConcluidas(idsConcluidas);
    }

    /**
     * Calcula a pontuação de uma atividade a partir da última submissão.
     * Apenas a última submissão concluída com nota válida gera pontuação positiva;
     * caso contrário, a pontuação é zero.
     */
    private BigDecimal pontuacaoDaUltima(
        SubmissaoExportacaoProjection ultima,
        Map<Long, BigDecimal> notas
    ) {
        if (ultima == null || ultima.getStatus() != StatusSubmissao.CONCLUIDA) {
            return BigDecimal.ZERO;
        }
        return notas.getOrDefault(ultima.getId(), BigDecimal.ZERO);
    }

    /**
     * Verifica se o usuário solicitante possui permissão para visualizar o ranking da turma.
     * Apenas o professor responsável pela turma ou estudantes nela matriculados têm acesso.
     */
    private void validarPermissaoAcesso(TurmaModel turma, Long usuarioId) {
        boolean isProfessorResponsavel = turma.getProfessorResponsavel() != null
            && turma.getProfessorResponsavel().getId().equals(usuarioId);

        boolean isEstudanteMatriculado = turma.getEstudantes().stream()
            .anyMatch(e -> e.getId().equals(usuarioId));

        if (!isProfessorResponsavel && !isEstudanteMatriculado) {
            throw new AcessoNegadoException("Usuário não tem permissão para consultar o ranking desta turma.");
        }
    }

    /**
     * Ordena as pontuações de forma decrescente e atribui as posições no ranking.
     * Estudantes com pontuações idênticas recebem a mesma posição, avançando a
     * numeração subsequente conforme a quantidade de empatados (ex.: 1, 2, 2, 4).
     * O desempate visual é determinístico por nome e, por fim, por identificador.
     */
    private List<ItemRankingDto> calcularPosicoesComEmpate(List<PontuacaoEstudanteDto> pontuacao) {
        List<PontuacaoEstudanteDto> ordenado = pontuacao.stream()
            .sorted(Comparator.comparing(PontuacaoEstudanteDto::getPontuacao).reversed()
                .thenComparing(PontuacaoEstudanteDto::getNome, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(PontuacaoEstudanteDto::getEstudanteId))
            .toList();

        List<ItemRankingDto> resultado = new ArrayList<>();
        int posicaoAtual = 1;

        for (int i = 0; i < ordenado.size(); i++) {
            PontuacaoEstudanteDto item = ordenado.get(i);
            if (i > 0 && item.getPontuacao().compareTo(ordenado.get(i - 1).getPontuacao()) != 0) {
                posicaoAtual = i + 1;
            }
            resultado.add(ItemRankingDto.builder()
                .posicao(posicaoAtual)
                .estudanteId(item.getEstudanteId())
                .estudanteNome(item.getNome())
                .pontuacao(item.getPontuacao())
                .build());
        }
        return resultado;
    }
}
