package br.com.psoft.arena.services.professor.consultaSubmissao;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.psoft.arena.dtos.avaliacao.ResultadoAvaliacaoResponseDto;
import br.com.psoft.arena.dtos.submissao.submissaoProfessor.SubmissaoDetalheProfessorResponseDto;
import br.com.psoft.arena.dtos.submissao.submissaoProfessor.SubmissaoProfessorResponseDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.professor.ProfessorRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConsultaSubmissaoProfessorServiceImpl implements ConsultaSubmissaoProfessorService {

    private final AtividadeRepository atividadeRepository;
    private final SubmissaoRepository submissaoRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final ProfessorRepository professorRepository;

    @Override
    public List<SubmissaoProfessorResponseDto> listarSubmissoes(
        Long professorId,
        Long atividadeId,
        StatusSubmissao status
    ) {
        AtividadeModel atividade = validarAcesso(professorId, atividadeId);

        List<SubmissaoModel> submissoes = status == null
            ? submissaoRepository.findByAtividadeIdOrderByDataHoraSubmissaoDescVersaoDescIdDesc(
                atividade.getId()
            )
            : submissaoRepository
                .findByAtividadeIdAndStatusOrderByDataHoraSubmissaoDescVersaoDescIdDesc(
                    atividade.getId(),
                    status
                );

        Map<Long, BigDecimal> notas = notasPorSubmissao(
            submissoes.stream()
                .filter(submissao -> submissao.getStatus() == StatusSubmissao.CONCLUIDA)
                .map(SubmissaoModel::getId)
                .toList()
        );

        return submissoes.stream()
            .map(submissao -> SubmissaoProfessorResponseDto.de(
                submissao,
                notas.get(submissao.getId())
            ))
            .toList();
    }

    @Override
    public SubmissaoDetalheProfessorResponseDto detalharSubmissao(
        Long professorId,
        Long atividadeId,
        Long submissaoId
    ) {
        AtividadeModel atividade = validarAcesso(professorId, atividadeId);

        SubmissaoModel submissao = submissaoRepository.findComHistoricoById(submissaoId)
            .orElseThrow(() -> new ResourceNotFoundException("Submissão", submissaoId));

        if (!atividade.getId().equals(submissao.getAtividadeId())) {
            throw new ResourceNotFoundException(
                "Submissão não encontrada na atividade " + atividadeId + ": " + submissaoId
            );
        }

        return SubmissaoDetalheProfessorResponseDto.de(
            submissao,
            atividade,
            resultadoDaAvaliacao(submissao)
        );
    }

    private AtividadeModel validarAcesso(Long professorId, Long atividadeId) {
        if (!professorRepository.existsById(professorId)) {
            throw new ResourceNotFoundException("Professor", professorId);
        }

        AtividadeModel atividade = atividadeRepository.findById(atividadeId)
            .orElseThrow(() -> new ResourceNotFoundException("Atividade", atividadeId));

        if (!atividade.getTurma().getProfessorResponsavel().getId().equals(professorId)) {
            throw new AcessoNegadoException(
                "O professor " + professorId + " não é responsável pela turma da atividade "
                    + atividadeId + "."
            );
        }

        return atividade;
    }

    private Map<Long, BigDecimal> notasPorSubmissao(List<Long> submissoesConcluidas) {
        if (submissoesConcluidas.isEmpty()) {
            return Collections.emptyMap();
        }

        List<AvaliacaoModel> avaliacoes = avaliacaoRepository.findBySubmissaoIdIn(
            submissoesConcluidas
        );

        return avaliacoes.stream()
            .filter(avaliacao -> avaliacao.getSubmissao() != null)
            .filter(avaliacao -> avaliacao.getNotaFinal() != null)
            .collect(Collectors.toMap(
                avaliacao -> avaliacao.getSubmissao().getId(),
                avaliacao -> avaliacao.getNotaFinal().getNota(),
                (primeira, ignorada) -> primeira
            ));
    }

    private ResultadoAvaliacaoResponseDto resultadoDaAvaliacao(SubmissaoModel submissao) {
        if (submissao.getStatus() != StatusSubmissao.CONCLUIDA) {
            return null;
        }

        Optional<AvaliacaoModel> avaliacao = avaliacaoRepository.findBySubmissaoId(
            submissao.getId()
        );

        // Regra única de US11/US13/US14: submissão CONCLUIDA sem avaliação
        // expõe resultado indisponível, nunca nota zero e nunca ausência de
        // informação que sugira sucesso.
        return avaliacao
            .map(ResultadoAvaliacaoResponseDto::disponivel)
            .orElseGet(() -> ResultadoAvaliacaoResponseDto.indisponivel(submissao));
    }
}
