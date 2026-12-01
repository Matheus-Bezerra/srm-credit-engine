package dev.matheus.creditengine.adapter.in.web.exception;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import tools.jackson.core.JacksonException;

/**
 * Traduz erros para {@code application/problem+json} (RFC 9457), com título e detalhe em português e sem stack
 * trace. A regra dos status está em {@link ExceptionProblems}.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    /**
     * Toda exceção que não é do próprio Spring MVC (essas o {@link ResponseEntityExceptionHandler} trata, com os
     * ajustes abaixo). O status e o título vêm da tabela única em {@link ExceptionProblems}.
     */
    @ExceptionHandler(Exception.class)
    ProblemDetail handle(Exception ex) {
        return ExceptionProblems.of(ex);
    }

    /** Bean Validation: um 400 com todos os campos inválidos de uma vez, para o formulário marcar cada um. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, List<String>> byField = ex.getBindingResult().getFieldErrors().stream()
                .sorted(Comparator.comparing(FieldError::getField))
                .collect(Collectors.groupingBy(FieldError::getField, LinkedHashMap::new,
                        Collectors.mapping(ApiExceptionHandler::messageOf, Collectors.toList())));
        List<Map<String, Object>> errors = byField.entrySet().stream()
                .map(e -> Map.<String, Object>of("field", e.getKey(), "messages", e.getValue()))
                .toList();
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Dados inválidos",
                "Um ou mais campos estão ausentes ou em formato inválido");
        problem.setProperty("errors", errors);
        return respond(problem, headers, request);
    }

    /** JSON malformado ou valor de tipo errado (enum desconhecido, data inválida): aponta o campo quando dá. */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = "O corpo da requisição está ausente ou não é um JSON válido";
        if (ex.getCause() instanceof JacksonException jackson && !jackson.getPath().isEmpty()) {
            String field = jackson.getPath().stream()
                    .map(JacksonException.Reference::getPropertyName)
                    .filter(name -> name != null)
                    .collect(Collectors.joining("."));
            detail = "O campo '" + field + "' tem valor ou formato inválido";
        }
        return respond(problem(HttpStatus.BAD_REQUEST, "Corpo da requisição inválido", detail), headers, request);
    }

    /** Hoje o único cabeçalho obrigatório é o Idempotency-Key da liquidação. */
    @Override
    protected ResponseEntity<Object> handleServletRequestBindingException(ServletRequestBindingException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (ex instanceof MissingRequestHeaderException missing) {
            return respond(problem(HttpStatus.BAD_REQUEST, "Cabeçalho obrigatório ausente",
                    "Informe o cabeçalho " + missing.getHeaderName()), headers, request);
        }
        return respond(problem(HttpStatus.BAD_REQUEST, "Requisição inválida",
                "A requisição não tem um parâmetro obrigatório"), headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        return respond(problem(HttpStatus.BAD_REQUEST, "Parâmetro inválido",
                "O valor informado para o parâmetro '" + ex.getPropertyName() + "' tem formato inválido"),
                headers, request);
    }

    /**
     * Falha de conversão (ex.: {@code ?status=FOO}) vem com a mensagem técnica do Spring, em inglês e com nome de
     * classe; troca por uma mensagem neutra. As demais são as mensagens das anotações de validação.
     */
    private static String messageOf(FieldError error) {
        return error.isBindingFailure() ? "tem valor ou formato inválido" : error.getDefaultMessage();
    }

    private ResponseEntity<Object> respond(ProblemDetail problem, HttpHeaders headers, WebRequest request) {
        return handleExceptionInternal(new IllegalStateException(problem.getDetail()), problem, headers,
                HttpStatusCode.valueOf(problem.getStatus()), request);
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        return ExceptionProblems.problem(status, title, detail);
    }
}
