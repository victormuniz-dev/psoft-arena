package br.com.psoft.arena.services.llm;

import java.util.List;

import br.com.psoft.arena.dtos.llm.*;
import br.com.psoft.arena.exception.*;
import br.com.psoft.arena.models.llm.ModeloLlmModel;
import br.com.psoft.arena.models.llm.UrlApiLlm;
import br.com.psoft.arena.repositories.llm.*;
import br.com.psoft.arena.services.criptografia.CriptografiaService;
import br.com.psoft.arena.services.professor.ProfessorService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ModeloLlmService {
    private final ModeloLlmRepository modelos;
    private final ConfiguracaoLlmRepository configuracoes;
    private final ProfessorService professores;
    private final CriptografiaService criptografia;

    @Transactional
    public ModeloLlmResponseDto criar(Long professorId, ConfiguracaoLlmRequestDto dados) {
        var professor = professores.buscarPorId(professorId);
        validarCampos(dados.getNomeModelo(), dados.getUrlApi(), dados.getChaveApi());
        ModeloLlmModel modelo = new ModeloLlmModel(professor, dados.getNomeModelo(), dados.getUrlApi(),
                cifrar(dados.getChaveApi()));
        return ModeloLlmResponseDto.de(modelos.save(modelo));
    }

    public List<ModeloLlmResponseDto> listar(Long professorId) {
        professores.buscarPorId(professorId);
        return modelos.findByProfessorIdOrderById(professorId).stream().map(ModeloLlmResponseDto::de).toList();
    }

    public ModeloLlmResponseDto consultar(Long professorId, Long modeloId) {
        professores.buscarPorId(professorId);
        var modelo = modelos.findById(modeloId).orElseThrow(() -> new ResourceNotFoundException("Modelo", modeloId));
        validarResponsavel(professorId, modelo);
        return ModeloLlmResponseDto.de(modelo);
    }

    @Transactional
    public ModeloLlmResponseDto editar(Long professorId, Long modeloId, ModeloLlmUpdateDto dados) {
        var modelo = buscarParaAlteracao(professorId, modeloId);
        String chaveAnterior = criptografia.descriptografar(modelo.getChaveApiCriptografada());
        validarCampos(dados.getNomeModelo(), dados.getUrlApi(), chaveAnterior);
        validarCampos(dados.getNomeModelo(), dados.getUrlApi(), dados.getChaveApi());
        if (!UrlApiLlm.mesmoDestino(modelo.getUrlApi(), dados.getUrlApi())
                && (dados.getChaveApi() == null || chaveAnterior.equals(dados.getChaveApi()))) {
            throw new BusinessRuleException("Alterar o destino da API exige uma chave diferente");
        }
        modelo.atualizar(dados.getNomeModelo(), dados.getUrlApi(),
                dados.getChaveApi() == null ? null : cifrar(dados.getChaveApi()));
        return ModeloLlmResponseDto.de(modelo);
    }

    @Transactional
    public void remover(Long professorId, Long modeloId) {
        var modelo = buscarParaAlteracao(professorId, modeloId);
        if (configuracoes.existsByModeloId(modeloId)) {
            throw new BusinessRuleException("Modelo associado a uma atividade");
        }
        modelos.delete(modelo);
    }

    @Transactional
    public ModeloLlmModel buscarParaAlteracao(Long professorId, Long modeloId) {
        professores.buscarPorId(professorId);
        var modelo = modelos.findModeloById(modeloId).orElseThrow(() -> new ResourceNotFoundException("Modelo", modeloId));
        validarResponsavel(professorId, modelo);
        return modelo;
    }

    private void validarResponsavel(Long professorId, ModeloLlmModel modelo) {
        if (!modelo.getProfessor().getId().equals(professorId)) {
            throw new AcessoNegadoException("O professor não é responsável pelo modelo");
        }
    }

    private String cifrar(String chave) {
        if (chave.isBlank()) {
            throw new BusinessRuleException("A chave não pode estar em branco");
        }
        String cifrada = criptografia.criptografar(chave);
        if (cifrada.length() > 2048) {
            throw new BusinessRuleException("A chave excede o tamanho permitido");
        }
        return cifrada;
    }

    private void validarCampos(String nome, String url, String chave) {
        try {
            UrlApiLlm.validarCamposPublicos(nome, url, chave);
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleException(e.getMessage());
        }
    }
}
