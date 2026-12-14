package br.com.psoft.arena.exception;

import br.com.psoft.arena.models.llm.TipoFalhaLlm;

public class LLMIndisponivelException extends AvaliacaoFalhaException{
    private final TipoFalhaLlm tipo;

    public TipoFalhaLlm getTipo() {
        return tipo;
    }
     public LLMIndisponivelException(String message) {
        this(message, null);
    }

    public LLMIndisponivelException(String message, Throwable cause) {
        this(message, cause, TipoFalhaLlm.FALHA_COMUNICACAO);
    }

    public LLMIndisponivelException(String message, Throwable cause, TipoFalhaLlm tipo) {
        super(message, cause);
        this.tipo = tipo;
    }
}
