package br.com.psoft.arena.dtos.submissao.submissaoProfessor;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import br.com.psoft.arena.dtos.avaliacao.ResultadoAvaliacaoResponseDto;
import br.com.psoft.arena.dtos.submissao.HistoricoStatusResponseDto;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import io.swagger.v3.oas.annotations.media.Schema;

@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "SubmissaoDetalheProfessorResponseDto", description = "Detalhe da submissão de uma atividade, com histórico de estados e resultado da avaliação quando disponível.")
public record SubmissaoDetalheProfessorResponseDto(
    @Schema(description = "Identificador da submissão.", example = "10")
    Long id,
    @Schema(description = "Identificador do estudante autor da submissão.", example = "1")
    Long estudanteId,
    @Schema(description = "Nome do estudante autor da submissão.", example = "Carlos")
    String estudanteNome,
    @Schema(description = "Matrícula do estudante autor da submissão.", example = "124567855")
    String estudanteMatricula,
    @Schema(description = "Identificador da atividade submetida.", example = "100")
    Long atividadeId,
    @Schema(description = "Título da atividade.", example = "Refatoração de módulo")
    String atividadeTitulo,
    @Schema(description = "Data e hora em que a submissão foi registrada.", example = "2026-11-28T14:20:00")
    LocalDateTime dataHoraSubmissao,
    @Schema(description = "Versão da solução submetida para a atividade.", example = "2")
    Integer versao,
    @Schema(description = "Estado atual da submissão.", example = "CONCLUIDA")
    StatusSubmissao status,
    @Schema(description = "Descrição legível do estado atual da submissão.", example = "Concluída")
    String descricaoStatus,
    @Schema(description = "Código-fonte submetido pelo estudante.", example = "public class Solucao { ... }")
    String codigoFonte,
    @Schema(description = "Mudanças de estado da submissão, em ordem cronológica.")
    List<HistoricoStatusResponseDto> historico,
    @Schema(description = "Resultado da avaliação; omitido enquanto a submissão não estiver concluída.", nullable = true)
    ResultadoAvaliacaoResponseDto resultado
) {

    public static SubmissaoDetalheProfessorResponseDto de(
        SubmissaoModel submissao,
        AtividadeModel atividade,
        ResultadoAvaliacaoResponseDto resultado
    ) {
        List<HistoricoStatusResponseDto> historico = submissao.getHistorico()
            .stream()
            .map(HistoricoStatusResponseDto::from)
            .toList();

        return new SubmissaoDetalheProfessorResponseDto(
            submissao.getId(),
            submissao.getEstudante().getId(),
            submissao.getEstudante().getNome(),
            submissao.getEstudante().getMatricula(),
            submissao.getAtividadeId(),
            atividade.getTitulo(),
            submissao.getDataHoraSubmissao(),
            submissao.getVersao(),
            submissao.getStatus(),
            submissao.getStatus().getDescricao(),
            submissao.getCodigoFonte(),
            historico,
            resultado
        );
    }
}
