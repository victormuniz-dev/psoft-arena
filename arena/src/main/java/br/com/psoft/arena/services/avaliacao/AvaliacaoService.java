package br.com.psoft.arena.services.avaliacao;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import br.com.psoft.arena.models.llm.TentativaLlmModel;
import br.com.psoft.arena.models.llm.TipoFalhaLlm;
import br.com.psoft.arena.exception.LLMIndisponivelException;
import br.com.psoft.arena.exception.RespostaLLMInvalidaException;
import br.com.psoft.arena.services.llm.RegistroTentativaLlmService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.dtos.avaliacao.ResultadoAvaliacaoResponseDto;
import br.com.psoft.arena.client.LLMClient;
import br.com.psoft.arena.client.RespostaLLM;
import br.com.psoft.arena.exception.AvaliacaoFalhaException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.avaliacao.NotaFinal;
import br.com.psoft.arena.models.llm.ConfiguracaoLlmModel;
import br.com.psoft.arena.models.resultado_llm.ResultadoLLMModel;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import jakarta.persistence.EntityNotFoundException;

@Service
public class AvaliacaoService {

    private final SubmissaoRepository submissaoRepository;
    private final AtividadeRepository atividadeRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final PromptBuilder promptBuilder;
    private final LLMClient llmClient;
    private final CalculadoraNotaFinal calculadora;
    private final RegistroTentativaLlmService registro;

    public AvaliacaoService(SubmissaoRepository submissaoRepository,
                            AtividadeRepository atividadeRepository,
                            AvaliacaoRepository avaliacaoRepository,
                            PromptBuilder promptBuilder,
                            LLMClient llmClient,
                            CalculadoraNotaFinal calculadora, RegistroTentativaLlmService registro) {
        this.submissaoRepository = submissaoRepository;
        this.atividadeRepository = atividadeRepository;
        this.avaliacaoRepository = avaliacaoRepository;
        this.promptBuilder = promptBuilder;
        this.llmClient = llmClient;
        this.calculadora = calculadora;
        this.registro = registro;
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public AvaliacaoModel avaliar(Long submissaoId) {
        // Uma única avaliação final por submissão
        Optional<AvaliacaoModel> existente = avaliacaoRepository.findBySubmissaoId(submissaoId);
        if (existente.isPresent()) {
            return existente.get();
        }

        SubmissaoModel submissao = submissaoRepository.findById(submissaoId)
                .orElseThrow(() -> new EntityNotFoundException("Submissão não encontrada: " + submissaoId));

        Long atividadeId = submissao.getAtividadeId();
        AtividadeModel atividade = atividadeRepository.findById(atividadeId)
                .orElseThrow(() -> new EntityNotFoundException("Atividade não encontrada: " + atividadeId));

        List<ConfiguracaoLlmModel> llms = atividade.getConfiguracoesLlm();
        if (llms == null || llms.isEmpty()) {
            throw new AvaliacaoFalhaException("Atividade sem LLM configurado");
        }

        String prompt = promptBuilder.montar(submissao, atividade);

        UUID rodada = UUID.randomUUID();
        List<TentativaLlmModel> tentativas = new ArrayList<>();
        List<ResultadoLLMModel> resultados = new ArrayList<>();
        AvaliacaoFalhaException primeiraFalha = null;
        for (ConfiguracaoLlmModel llm : llms) {
            try {
                ResultadoLLMModel resultado = avaliarModelo(llm, prompt);
                resultados.add(resultado);
                tentativas.add(TentativaLlmModel.sucesso(rodada, submissao, resultado));
            } catch (RuntimeException erro) {
                TipoFalhaLlm tipo = classificar(erro);
                tentativas.add(TentativaLlmModel.falha(rodada, submissao, llm, tipo));
                if (primeiraFalha == null) {
                    // A causa HTTP pode conter cabeçalhos ou corpo com credenciais.
                    primeiraFalha = tipo == TipoFalhaLlm.RESPOSTA_INVALIDA
                            ? new RespostaLLMInvalidaException("Resposta inválida do modelo")
                            : new LLMIndisponivelException("Avaliação interrompida: " + tipo, null, tipo);
                }
            }
        }
        registro.registrar(tentativas);
        if (primeiraFalha != null) {
            throw primeiraFalha;
        }

        NotaFinal notaFinal = calculadora.calcular(resultados);
        AvaliacaoModel avaliacao = new AvaliacaoModel(submissao, notaFinal, resultados);

        return avaliacaoRepository.save(avaliacao);
    }

    private ResultadoLLMModel avaliarModelo(ConfiguracaoLlmModel llm, String prompt) {
        RespostaLLM resposta = llmClient.avaliar(llm, prompt);
        if (resposta == null) {
            throw new LLMIndisponivelException("Modelo sem resposta", null, TipoFalhaLlm.SEM_RESPOSTA);
        }
        if (resposta.nota() == null || !Double.isFinite(resposta.nota()) || resposta.nota() < 0 || resposta.nota() > 10
                || resposta.evidencias() == null || resposta.evidencias().isBlank()
                || resposta.justificativa() == null || resposta.justificativa().isBlank()) {
            throw new RespostaLLMInvalidaException("Resultado incompleto ou nota inválida");
        }
        return new ResultadoLLMModel(llm, BigDecimal.valueOf(resposta.nota()), resposta.evidencias(), resposta.justificativa());
    }

    private TipoFalhaLlm classificar(RuntimeException erro) {
        if (erro instanceof LLMIndisponivelException indisponivel) {
            return indisponivel.getTipo();
        }
        if (erro instanceof RespostaLLMInvalidaException) {
            return TipoFalhaLlm.RESPOSTA_INVALIDA;
        }
        return erro instanceof IllegalArgumentException ? TipoFalhaLlm.CONFIGURACAO_INVALIDA : TipoFalhaLlm.OUTRO;
    }

    @Transactional(readOnly = true)
    public ResultadoAvaliacaoResponseDto consultarResultado(
        Long estudanteId,
        Long submissaoId
    ) {
        SubmissaoModel submissao = submissaoRepository
            .findByIdAndEstudanteId(submissaoId, estudanteId)
            .orElseThrow(() -> new ResourceNotFoundException("Submissão", submissaoId));

        if (submissao.getStatus() != StatusSubmissao.CONCLUIDA) {
            return ResultadoAvaliacaoResponseDto.indisponivel(submissao);
        }

        // Regra única para submissão CONCLUIDA sem avaliação: o resultado fica
        // indisponível e a nota nunca é exposta (muito menos como zero).
        return avaliacaoRepository.findBySubmissaoId(submissaoId)
            .map(ResultadoAvaliacaoResponseDto::disponivel)
            .orElseGet(() -> ResultadoAvaliacaoResponseDto.indisponivel(submissao));
    }

}
