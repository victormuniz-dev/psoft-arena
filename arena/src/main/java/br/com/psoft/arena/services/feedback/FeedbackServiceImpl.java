package br.com.psoft.arena.services.feedback;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.psoft.arena.dtos.feedback.FeedbackRequestDto;
import br.com.psoft.arena.dtos.feedback.FeedbackResponseDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.feedback.FeedbackModel;
import br.com.psoft.arena.models.professor.ProfessorModel;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.estudante.EstudanteRepository;
import br.com.psoft.arena.repositories.feedback.FeedbackRepository;
import br.com.psoft.arena.repositories.professor.ProfessorRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;
import lombok.RequiredArgsConstructor;

/**
 * Implementação dos casos de uso da US19 (Feedback sobre a Avaliação).
 *
 * <p>Responsabilidades:
 * <ul>
 *   <li>verificar a existência do estudante/professor e da submissão
 *       (HTTP 404);</li>
 *   <li>garantir que o estudante só envie e consulte feedback de suas próprias
 *       submissões (HTTP 403);</li>
 *   <li>garantir que o professor só consulte feedbacks de suas turmas
 *       (HTTP 403);</li>
 *   <li>aplicar as regras de negócio do envio — avaliação concluída
 *       (HTTP 422); a presença do comentário e da indicação é validada no
 *       DTO (HTTP 400);</li>
 *   <li>montar os DTOs de saída, indicando o feedback mais recente de cada
 *       avaliação.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FeedbackServiceImpl implements FeedbackService {

    private final FeedbackRepository feedbackRepository;
    private final EstudanteRepository estudanteRepository;
    private final ProfessorRepository professorRepository;
    private final SubmissaoRepository submissaoRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final AtividadeRepository atividadeRepository;
    private final TurmaRepository turmaRepository;

    @Override
    @Transactional
    public FeedbackResponseDto enviar(
        Long estudanteId,
        Long submissaoId,
        FeedbackRequestDto request
    ) {
        EstudanteModel estudante = buscarEstudante(estudanteId);
        SubmissaoModel submissao = buscarSubmissao(submissaoId);
        garantirDonoDaSubmissao(estudanteId, submissao);
        garantirVinculoComATurma(estudanteId, submissao);

        AvaliacaoModel avaliacao = avaliacaoRepository.findBySubmissaoId(submissao.getId())
            .orElseThrow(() -> new BusinessRuleException(
                FeedbackModel.MENSAGEM_AVALIACAO_NAO_CONCLUIDA
            ));

        FeedbackModel feedback = new FeedbackModel(
            avaliacao,
            estudante,
            request.getComentario(),
            request.getPosicao(),
            null
        );

        FeedbackModel salvo = feedbackRepository.save(feedback);

        return FeedbackResponseDto.de(salvo, true);
    }

    @Override
    public List<FeedbackResponseDto> consultarDoEstudante(
        Long estudanteId,
        Long atividadeId,
        Long submissaoId
    ) {
        buscarEstudante(estudanteId);

        return montarResposta(
            feedbackRepository.listarDoEstudante(estudanteId, atividadeId, submissaoId)
        );
    }

    @Override
    public List<FeedbackResponseDto> consultarDoEstudantePorSubmissao(
        Long estudanteId,
        Long submissaoId
    ) {
        buscarEstudante(estudanteId);
        garantirDonoDaSubmissao(estudanteId, buscarSubmissao(submissaoId));

        return montarResposta(
            feedbackRepository.listarDoEstudantePorSubmissao(estudanteId, submissaoId)
        );
    }

    @Override
    public FeedbackResponseDto consultarDoEstudantePorId(Long estudanteId, Long feedbackId) {
        buscarEstudante(estudanteId);

        FeedbackModel feedback = feedbackRepository.buscarComDetalhes(feedbackId)
            .filter(encontrado -> encontrado.getEstudante().getId().equals(estudanteId))
            .orElseThrow(() -> new ResourceNotFoundException(
                "Feedback não encontrado para o estudante " + estudanteId + ": " + feedbackId
            ));

        return montarResposta(List.of(feedback)).get(0);
    }

    @Override
    public List<FeedbackResponseDto> consultarDoProfessor(
        Long professorId,
        Long atividadeId,
        Long submissaoId
    ) {
        ProfessorModel professor = buscarProfessor(professorId);
        List<Long> turmas = turmasDoProfessor(professor);
        validarFiltrosDoProfessor(professor, turmas, atividadeId, submissaoId);

        if (turmas.isEmpty()) {
            return List.of();
        }

        return montarResposta(
            feedbackRepository.listarDasTurmas(turmas, atividadeId, submissaoId)
        );
    }

    /**
     * Garante que o estudante ainda pertence à turma da atividade avaliada.
     *
     * <p>A US19 não pode aceitar feedback de quem já não está na turma: as demais
     * funcionalidades do sistema já recusam esse estudante — a US7 não lista as
     * atividades da turma da qual ele saiu (422), a US8 não aceita nova submissão
     * (422) e a US15 descarta as submissões dele do desempenho da turma. Sem esta
     * verificação, o feedback seria o único caminho de escrita aberto a um
     * estudante removido pela US5.
     *
     * <p>A verificação é feita aqui, e não no modelo: o vínculo é um estado atual
     * do cadastro da turma, não uma invariante do registro de feedback. Por isso
     * não invalida feedbacks antigos, enviados enquanto o estudante ainda
     * pertencia à turma.
     *
     * @param estudanteId identificador do estudante autor.
     * @param submissao   submissão cuja avaliação será comentada.
     * @throws ResourceNotFoundException se a atividade da submissão não existir.
     * @throws BusinessRuleException     se o estudante não pertencer à turma.
     */
    private void garantirVinculoComATurma(Long estudanteId, SubmissaoModel submissao) {
        AtividadeModel atividade = buscarAtividade(submissao.getAtividadeId());

        if (!atividade.getTurma().contemEstudante(estudanteId)) {
            throw new BusinessRuleException("O estudante não pertence à turma desta atividade.");
        }
    }

    private EstudanteModel buscarEstudante(Long estudanteId) {
        return estudanteRepository.findById(estudanteId)
            .orElseThrow(() -> new ResourceNotFoundException("Estudante", estudanteId));
    }

    private ProfessorModel buscarProfessor(Long professorId) {
        return professorRepository.findById(professorId)
            .orElseThrow(() -> new ResourceNotFoundException("Professor", professorId));
    }

    private SubmissaoModel buscarSubmissao(Long submissaoId) {
        return submissaoRepository.findById(submissaoId)
            .orElseThrow(() -> new ResourceNotFoundException("Submissão", submissaoId));
    }

    /**
     * Garante que o estudante é o autor da submissão. Estudantes diferentes
     * recebem 403, deixando explícito que o recurso existe mas não pertence ao
     * requisitante.
     */
    private void garantirDonoDaSubmissao(Long estudanteId, SubmissaoModel submissao) {
        if (submissao.getEstudante() == null
            || !submissao.getEstudante().getId().equals(estudanteId)) {
            throw new AcessoNegadoException(
                "O estudante " + estudanteId + " não é autor da submissão "
                    + submissao.getId() + "."
            );
        }
    }

    private List<Long> turmasDoProfessor(ProfessorModel professor) {
        return turmaRepository.findByProfessorResponsavelId(professor.getId())
            .stream()
            .map(TurmaModel::getId)
            .toList();
    }

    /**
     * Verifica os filtros opcionais do professor: a atividade e a submissão
     * precisam existir (404) e pertencer a uma turma do professor (403).
     */
    private void validarFiltrosDoProfessor(
        ProfessorModel professor,
        List<Long> turmasDoProfessor,
        Long atividadeId,
        Long submissaoId
    ) {
        if (atividadeId != null) {
            garantirAtividadeDoProfessor(
                professor,
                turmasDoProfessor,
                buscarAtividade(atividadeId),
                atividadeId
            );
        }

        if (submissaoId != null) {
            SubmissaoModel submissao = buscarSubmissao(submissaoId);

            if (atividadeId != null && !atividadeId.equals(submissao.getAtividadeId())) {
                throw new ResourceNotFoundException(
                    "Submissão não encontrada na atividade " + atividadeId + ": " + submissaoId
                );
            }

            if (atividadeId == null) {
                garantirAtividadeDoProfessor(
                    professor,
                    turmasDoProfessor,
                    buscarAtividade(submissao.getAtividadeId()),
                    submissao.getAtividadeId()
                );
            }
        }
    }

    private AtividadeModel buscarAtividade(Long atividadeId) {
        return atividadeRepository.findById(atividadeId)
            .orElseThrow(() -> new ResourceNotFoundException("Atividade", atividadeId));
    }

    /**
     * Garante que a turma da atividade pertence ao professor (403). A mensagem
     * cita o identificador requisitado, não o da entidade carregada.
     */
    private void garantirAtividadeDoProfessor(
        ProfessorModel professor,
        List<Long> turmasDoProfessor,
        AtividadeModel atividade,
        Long atividadeIdRequisitada
    ) {
        if (!turmasDoProfessor.contains(atividade.getTurma().getId())) {
            throw new AcessoNegadoException(
                "O professor " + professor.getId()
                    + " não é responsável pela turma da atividade " + atividadeIdRequisitada + "."
            );
        }
    }

    /**
     * Converte os feedbacks (já ordenados cronologicamente) em DTOs, marcando
     * como {@code maisRecente} o último feedback de cada avaliação.
     */
    private List<FeedbackResponseDto> montarResposta(List<FeedbackModel> feedbacks) {
        Map<Long, Long> ultimoFeedbackPorAvaliacao = feedbacks.stream()
            .collect(Collectors.toMap(
                feedback -> feedback.getAvaliacao().getId(),
                FeedbackModel::getId,
                (anterior, atual) -> atual
            ));

        return feedbacks.stream()
            .map(feedback -> FeedbackResponseDto.de(
                feedback,
                feedback.getId().equals(ultimoFeedbackPorAvaliacao.get(feedback.getAvaliacao().getId()))
            ))
            .toList();
    }
}
