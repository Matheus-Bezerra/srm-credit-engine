package dev.matheus.creditengine.adapter.in.web.dto.settlement;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ProblemDetail;

import com.fasterxml.jackson.annotation.JsonInclude;

import dev.matheus.creditengine.adapter.in.web.dto.error.ApiProblem;
import dev.matheus.creditengine.adapter.in.web.exception.ExceptionProblems;
import dev.matheus.creditengine.application.service.settlement.BatchItemResult;
import dev.matheus.creditengine.application.service.settlement.SettlementOutcome;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado do lote, item a item, na ordem do pedido")
public record BatchSettlementResponse(
        @Schema(description = "Itens liquidados agora ou devolvidos por repetição", example = "2") int succeeded,
        @Schema(description = "Itens recusados; os outros não foram afetados", example = "1") int failed,
        List<Item> results) {

    public static BatchSettlementResponse from(List<BatchItemResult> results) {
        int failed = (int) results.stream().filter(result -> !result.succeeded()).count();
        return new BatchSettlementResponse(results.size() - failed, failed,
                results.stream().map(Item::from).toList());
    }

    @Schema(description = "Resultado de um item: a liquidação ou o problema, nunca os dois")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Item(
            UUID receivableId,
            @Schema(description = "O status que este item teria sozinho: 201 liquidado agora, 200 repetição, "
                    + "404/409/422/503/500 recusado", example = "201") int status,
            @Schema(description = "Presente quando o item foi liquidado") SettlementResponse settlement,
            @Schema(description = "Presente quando o item foi recusado") ApiProblem problem) {

        /** Item com o mesmo status e o mesmo problema que ele teria se fosse uma liquidação unitária. */
        static Item from(BatchItemResult result) {
            if (result.succeeded()) {
                SettlementOutcome outcome = result.outcome();
                return new Item(result.receivableId(), outcome.replayed() ? 200 : 201,
                        SettlementResponse.from(outcome.settlement()), null);
            }
            ProblemDetail problem = ExceptionProblems.of(result.error());
            return new Item(result.receivableId(), problem.getStatus(), null,
                    new ApiProblem(problem.getTitle(), problem.getStatus(), problem.getDetail(), null));
        }
    }
}
