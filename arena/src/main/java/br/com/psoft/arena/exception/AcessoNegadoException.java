package br.com.psoft.arena.exception;

/**
 * Exceção lançada quando o usuário informado não tem permissão para acessar
 * ou alterar o recurso solicitado.
 * Resulta em um retorno HTTP 403 (Forbidden).
 */
public class AcessoNegadoException extends RuntimeException {

    public AcessoNegadoException(String message) {
        super(message);
    }
}
