package br.com.psoft.arena.exception;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Manipulador global de exceções da aplicação.
 * Intercepta exceções lançadas pelos controllers e padroniza as respostas HTTP de erro.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Trata exceções do tipo {@link ResourceNotFoundException}.
     * 
     * @param e A exceção capturada contendo a mensagem do recurso ausente.
     * @return Um {@link ResponseEntity} com status HTTP 404 (Not Found) e a mensagem de erro.
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<String> handleNotFound(ResourceNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
    }

    /**
     * Trata exceções do tipo {@link AcessoNegadoException}.
     *
     * @param e A exceção capturada contendo o motivo da recusa de acesso.
     * @return Um {@link ResponseEntity} com status HTTP 403 (Forbidden) e a mensagem de erro.
     */
    @ExceptionHandler(AcessoNegadoException.class)
    public ResponseEntity<String> handleAcessoNegado(AcessoNegadoException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
    }

    /**
     * Trata exceções do tipo {@link BusinessRuleException}.
     * 
     * @param e A exceção capturada contendo a regra de negócio violada.
     * @return Um {@link ResponseEntity} com status HTTP 422 e a mensagem de erro.
     */
    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<String> handleBusinessRule(BusinessRuleException e) {
        return ResponseEntity.status(422).body(e.getMessage());
    }

    /**
     * Trata falhas de validação em argumentos anotados com {@link jakarta.validation.Valid}.
     *
     * <p>Com um único campo inválido, a resposta traz exatamente essa mensagem, como
     * antes. Com mais de um campo inválido, as mensagens são concatenadas na ordem de
     * validação, separadas por {@code "; "}, para que o cliente saiba de todos os
     * campos rejeitados de uma só vez, em vez de receber apenas o primeiro.
     *
     * @param e A exceção de validação capturada.
     * @return Um {@link ResponseEntity} com status HTTP 400 (Bad Request) e as mensagens de validação.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<String> handleValidation(MethodArgumentNotValidException e) {
        List<String> mensagens = new ArrayList<>();

        for (FieldError erro : e.getBindingResult().getFieldErrors()) {
            String mensagem = erro.getDefaultMessage();

            if (mensagem != null && !mensagens.contains(mensagem)) {
                mensagens.add(mensagem);
            }
        }

        // Erros de objeto (validação não vinculada a um campo) também são reportados.
        if (mensagens.isEmpty()) {
            for (ObjectError erro : e.getBindingResult().getGlobalErrors()) {
                String mensagem = erro.getDefaultMessage();

                if (mensagem != null && !mensagens.contains(mensagem)) {
                    mensagens.add(mensagem);
                }
            }
        }

        if (mensagens.isEmpty()) {
            return ResponseEntity.badRequest().body("Requisição inválida.");
        }

        return ResponseEntity.badRequest().body(String.join("; ", mensagens));
    }
}