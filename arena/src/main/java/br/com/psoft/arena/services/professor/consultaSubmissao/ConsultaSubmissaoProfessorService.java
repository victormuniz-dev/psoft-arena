package br.com.psoft.arena.services.professor.consultaSubmissao;

import java.util.List;

import br.com.psoft.arena.dtos.submissao.submissaoProfessor.SubmissaoDetalheProfessorResponseDto;
import br.com.psoft.arena.dtos.submissao.submissaoProfessor.SubmissaoProfessorResponseDto;
import br.com.psoft.arena.models.submissao.StatusSubmissao;

public interface ConsultaSubmissaoProfessorService {

    List<SubmissaoProfessorResponseDto> listarSubmissoes(
        Long professorId,
        Long atividadeId,
        StatusSubmissao status
    );

    SubmissaoDetalheProfessorResponseDto detalharSubmissao(
        Long professorId,
        Long atividadeId,
        Long submissaoId
    );
}
