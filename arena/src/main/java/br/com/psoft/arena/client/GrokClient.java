package br.com.psoft.arena.client;

import java.net.http.HttpClient;
import java.time.Duration;
import java.net.InetAddress;
import java.net.UnknownHostException;

import java.util.Map;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.databind.ObjectMapper;

import br.com.psoft.arena.exception.LLMIndisponivelException;
import br.com.psoft.arena.exception.RespostaLLMInvalidaException;
import br.com.psoft.arena.models.llm.ConfiguracaoLlmModel;
import br.com.psoft.arena.models.llm.TipoFalhaLlm;
import br.com.psoft.arena.models.llm.UrlApiLlm;
import br.com.psoft.arena.services.criptografia.CriptografiaService;

/**
 * Cliente HTTP para chamar LLMs compatíveis com a API de chat completions.
 *
 * Cada {@link ConfiguracaoLlmModel} contém a URL‑base da API e a chave API criptografada.
 * O cliente valida a URL, descriptografa a chave e a envia via cabeçalho Authorization.
 */
@Component
public class GrokClient implements LLMClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final CriptografiaService criptografiaService;
    private void validateUrl(String baseUrl) {
        String host = UrlApiLlm.validar(baseUrl).getHost();
        try {
            for (InetAddress endereco : resolveAll(host)) {
                UrlApiLlm.validarEndereco(endereco);
            }
        } catch (UnknownHostException e) {
            throw new LLMIndisponivelException("Falha de resolução DNS");
        }
    }

    /** Allows overriding in tests. */
    protected InetAddress[] resolveAll(String host) throws UnknownHostException {
        return InetAddress.getAllByName(host);
    }

    @Autowired
    public GrokClient(CriptografiaService criptografiaService) {
        this(criarRestClient(RestClient.builder()),
                new ObjectMapper(),
                criptografiaService);
    }

    // Constructor used in tests to supply a pre‑built RestClient and mocks.
    GrokClient(RestClient restClient, ObjectMapper objectMapper, CriptografiaService criptografiaService) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.criptografiaService = criptografiaService;
    }

    private static RestClient criarRestClient(RestClient.Builder builder) {
        var transporte = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(5)).build();
        var factory = new JdkClientHttpRequestFactory(transporte);
        factory.setReadTimeout(Duration.ofSeconds(60));
        // No base URL – o endpoint completo será definido por cada {@link ConfiguracaoLlmModel}.
        return builder.requestFactory(factory).build();
    }

    @Override
    public RespostaLLM avaliar(ConfiguracaoLlmModel llm, String prompt) {
        // ---------- validação da URL ----------
        String baseUrl = llm.getUrlApi();
        validateUrl(baseUrl);

        // ---------- descriptografia da chave ----------
        String apiKey;
        try {
            apiKey = criptografiaService.descriptografar(llm.getChaveApiCriptografada());
        } catch (Exception e) {
            throw new LLMIndisponivelException("Falha ao descriptografar chave API", null, TipoFalhaLlm.CONFIGURACAO_INVALIDA);
        }
        UrlApiLlm.validarCamposPublicos(llm.getNomeModelo(), baseUrl, apiKey);

        // Monta URL completa para chat completions.
        String endpoint = baseUrl.endsWith("/") ? baseUrl + "chat/completions" : baseUrl + "/chat/completions";

        Map<String, Object> body = Map.of(
                "model", llm.getNomeModelo(),
                "messages", List.of(Map.of("role", "user", "content", prompt)),
                "response_format", Map.of("type", "json_object")
        );

        String corpo;
        try {
            corpo = restClient.post()
                    .uri(endpoint)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .onStatus(status -> status.is3xxRedirection(), (request, response) -> {
                        throw new LLMIndisponivelException("Redirecionamento de LLM recusado", null, TipoFalhaLlm.ERRO_API);
                    })
                    .body(String.class);
        } catch (RestClientResponseException e) {
            String mensagem = "Grok retornou erro HTTP " + e.getStatusCode().value();
            // Preserva o status para diagnóstico, nunca o corpo nem os headers do provedor.
            var causa = new RestClientResponseException(mensagem, e.getStatusCode(), "", null, null, null);
            throw new LLMIndisponivelException(mensagem, causa, TipoFalhaLlm.ERRO_API);
        } catch (RestClientException e) {
            throw new LLMIndisponivelException("Falha de comunicação com o Grok");
        }

        RespostaLLM resultado = extrair(corpo);
        if ((resultado.evidencias() != null && resultado.evidencias().contains(apiKey))
                || (resultado.justificativa() != null && resultado.justificativa().contains(apiKey))) {
            throw new RespostaLLMInvalidaException("Resposta contém credencial");
        }
        return resultado;
    }

    private RespostaLLM extrair(String corpo) {
        if (corpo == null || corpo.isBlank()) {
            throw new LLMIndisponivelException("Grok não respondeu", null, TipoFalhaLlm.SEM_RESPOSTA);
        }
        RespostaLLM resposta;
        try {
            var conteudo = objectMapper.readTree(corpo).at("/choices/0/message/content");
            if (!conteudo.isTextual() || conteudo.textValue().isBlank()) {
                throw new RespostaLLMInvalidaException("Estrutura da resposta do Grok inválida");
            }
            resposta = objectMapper.readValue(conteudo.textValue(), RespostaLLM.class);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new RespostaLLMInvalidaException("Resposta do Grok não é um JSON válido");
        }

        if (resposta == null || resposta.nota() == null) {
            throw new RespostaLLMInvalidaException("Resposta do Grok sem nota");
        }
        if (!Double.isFinite(resposta.nota()) || resposta.nota() < 0 || resposta.nota() > 10) {
            throw new RespostaLLMInvalidaException(
                    "Nota fora do intervalo de 0 a 10: " + resposta.nota());
        }
        return resposta;
    }

}
