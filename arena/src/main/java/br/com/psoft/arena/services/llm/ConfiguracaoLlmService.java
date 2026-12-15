package br.com.psoft.arena.services.llm;

import java.util.List;
import br.com.psoft.arena.dtos.llm.ConfiguracaoLlmResponseDto;
import br.com.psoft.arena.exception.*;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.llm.ConfiguracaoLlmModel;
import br.com.psoft.arena.repositories.llm.ConfiguracaoLlmRepository;
import br.com.psoft.arena.services.atividade.AtividadeService;
import br.com.psoft.arena.services.professor.ProfessorService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ConfiguracaoLlmService {
    private final AtividadeService atividades;
    private final ProfessorService professores;
    private final ModeloLlmService modelos;
    private final ConfiguracaoLlmRepository configuracoes;

    @Transactional(readOnly = true)
    public List<ConfiguracaoLlmResponseDto> listar(Long professorId, Long atividadeId) {
        return atividadeDoProfessor(professorId, atividadeId).getConfiguracoesLlm().stream()
                .map(ConfiguracaoLlmResponseDto::de).toList();
    }

    @Transactional
    public ConfiguracaoLlmResponseDto adicionar(Long professorId, Long atividadeId, Long modeloId) {
        var modelo = modelos.buscarParaAlteracao(professorId, modeloId);
        var atividade = atividadeDoProfessor(professorId, atividadeId);
        var configuracao = new ConfiguracaoLlmModel(modelo);
        atividade.adicionarConfiguracaoLlm(configuracao);
        return ConfiguracaoLlmResponseDto.de(configuracoes.save(configuracao));
    }

    @Transactional
    public void remover(Long professorId, Long atividadeId, Long configuracaoId) {
        var atividade = atividadeDoProfessor(professorId, atividadeId);
        atividade.getConfiguracoesLlm().stream().filter(c -> configuracaoId.equals(c.getId())).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Configuração", configuracaoId)).desvincular();
    }

    private AtividadeModel atividadeDoProfessor(Long professorId, Long atividadeId) {
        professores.buscarPorId(professorId);
        var atividade = atividades.buscarEntidadePorId(atividadeId);
        if (!professorId.equals(atividade.getTurma().getProfessorResponsavel().getId())) {
            throw new AcessoNegadoException("O professor não é responsável pela turma");
        }
        return atividade;
    }
}
