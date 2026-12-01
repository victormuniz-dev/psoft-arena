package br.com.psoft.arena.services.desempenho;

import java.util.List;

import br.com.psoft.arena.dtos.desempenho.DesempenhoAtividadeResponseDto;
import br.com.psoft.arena.dtos.desempenho.DesempenhoEstudanteDetalheResponseDto;
import br.com.psoft.arena.dtos.desempenho.DesempenhoEstudanteResponseDto;

public interface DesempenhoAtividadeService {

    DesempenhoAtividadeResponseDto consultarDesempenho(Long professorId, Long atividadeId);

    List<DesempenhoEstudanteResponseDto> listarDesempenhoEstudantes(Long professorId, Long atividadeId);

    DesempenhoEstudanteDetalheResponseDto consultarDesempenhoEstudante(
            Long professorId, Long atividadeId, Long estudanteId);
}