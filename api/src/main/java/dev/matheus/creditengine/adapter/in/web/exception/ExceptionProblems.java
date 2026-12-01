package dev.matheus.creditengine.adapter.in.web.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import dev.matheus.creditengine.application.service.fx.DuplicateFxRateException;
import dev.matheus.creditengine.application.service.fx.FxRateUnavailableException;
import dev.matheus.creditengine.application.service.fx.InvalidFxRateException;
import dev.matheus.creditengine.application.service.receivable.AssignorNotFoundException;
import dev.matheus.creditengine.application.service.receivable.ReceivableNotFoundException;
import dev.matheus.creditengine.application.service.settlement.IdempotencyKeyReusedException;
import dev.matheus.creditengine.application.service.settlement.InvalidBatchException;
import dev.matheus.creditengine.application.service.settlement.SettlementNotFoundException;
import dev.matheus.creditengine.domain.exception.InvalidPricingInputException;
import dev.matheus.creditengine.domain.exception.NonPositiveTermException;
import dev.matheus.creditengine.domain.receivable.ReceivableAlreadySettledException;
import lombok.extern.slf4j.Slf4j;

/**
 * A tabela única exceção → status e título. Usada pelo {@link ApiExceptionHandler} (erro da requisição inteira) e
 * pelo lote de liquidações (erro de um item): os dois respondem o mesmo para o mesmo erro, e uma exceção nova entra
 * num lugar só.
 *
 * <p>Regra dos status: 400 = requisição malformada (o cliente corrige o formato); 404 = o recurso pedido não existe;
 * 422 = bem formada, mas a regra de negócio recusa; 409 = conflito com o que já está gravado; 503 = dependência
 * fora, tente de novo; 500 = bug, com detalhe genérico (nada interno vaza).
 */
@Slf4j
public final class ExceptionProblems {

    private ExceptionProblems() {
    }

    public static ProblemDetail of(Exception ex) {
        return switch (ex) {
            case NonPositiveTermException e -> problem(HttpStatus.UNPROCESSABLE_CONTENT, "Prazo inválido", e);
            case InvalidPricingInputException e ->
                    problem(HttpStatus.UNPROCESSABLE_CONTENT, "Precificação recusada", e);
            case InvalidFxRateException e -> problem(HttpStatus.UNPROCESSABLE_CONTENT, "Cotação recusada", e);
            case DuplicateFxRateException e -> problem(HttpStatus.CONFLICT, "Cotação já registrada", e);
            case FxRateUnavailableException e -> {
                log.warn("Requisição recusada sem cotação válida: {}", e.getMessage());
                yield problem(HttpStatus.SERVICE_UNAVAILABLE, "Câmbio indisponível", e);
            }
            case ReceivableNotFoundException e -> problem(HttpStatus.NOT_FOUND, "Recebível não encontrado", e);
            case AssignorNotFoundException e -> problem(HttpStatus.UNPROCESSABLE_CONTENT, "Cedente inexistente", e);
            case ReceivableAlreadySettledException e -> problem(HttpStatus.CONFLICT, "Recebível já liquidado", e);
            case IdempotencyKeyReusedException e ->
                    problem(HttpStatus.UNPROCESSABLE_CONTENT, "Chave de idempotência reutilizada", e);
            case SettlementNotFoundException e -> problem(HttpStatus.NOT_FOUND, "Liquidação não encontrada", e);
            case InvalidBatchException e -> problem(HttpStatus.BAD_REQUEST, "Lote inválido", e);
            default -> {
                log.error("Erro inesperado ao processar a requisição", ex);
                yield problem(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno",
                        "Não foi possível processar a requisição. Tente novamente mais tarde");
            }
        };
    }

    static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }

    private static ProblemDetail problem(HttpStatus status, String title, Exception ex) {
        return problem(status, title, ex.getMessage());
    }
}
