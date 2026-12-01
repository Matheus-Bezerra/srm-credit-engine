package dev.matheus.creditengine.adapter.in.web.api;

import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;

import dev.matheus.creditengine.adapter.in.web.dto.PageResponse;
import dev.matheus.creditengine.adapter.in.web.dto.error.ApiProblem;
import dev.matheus.creditengine.adapter.in.web.dto.settlement.BatchSettleRequest;
import dev.matheus.creditengine.adapter.in.web.dto.settlement.BatchSettlementResponse;
import dev.matheus.creditengine.adapter.in.web.dto.settlement.SettleRequest;
import dev.matheus.creditengine.adapter.in.web.dto.settlement.SettlementResponse;
import dev.matheus.creditengine.adapter.in.web.dto.settlement.SettlementStatementParams;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Liquidações", description = "Pagamento do cedente, idempotente e com registro imutável")
@RequestMapping("/settlements")
public interface SettlementApi {

    String IDEMPOTENCY_KEY = "Idempotency-Key";
    String IDEMPOTENT_REPLAYED = "Idempotent-Replayed";

    @Operation(summary = "Liquida um recebível",
            description = """
                    Calcula o valor agora (mesmo cálculo da simulação: data de hoje, taxa base e, em USD, a cotação \
                    vigente), marca o recebível como liquidado e grava o registro imutável, tudo numa transação. \
                    Idempotente: repetir o pedido com a mesma Idempotency-Key devolve a liquidação original (200, \
                    header Idempotent-Replayed), mesmo que as duas requisições cheguem ao mesmo tempo. Gere uma \
                    chave nova (UUID) por liquidação e reaproveite-a só no retry.""")
    @ApiResponse(responseCode = "201", description = "Liquidação registrada",
            headers = @Header(name = "Location", description = "URL da liquidação criada"),
            content = @Content(schema = @Schema(implementation = SettlementResponse.class)))
    @ApiResponse(responseCode = "200", description = "Pedido repetido: a liquidação original, sem gravar outra",
            headers = @Header(name = IDEMPOTENT_REPLAYED, description = "true",
                    schema = @Schema(type = "string", example = "true")),
            content = @Content(schema = @Schema(implementation = SettlementResponse.class)))
    @ApiResponse(responseCode = "400",
            description = "Idempotency-Key ausente ou fora do formato UUID, ou campo do corpo ausente/inválido",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Sem chave", value = Examples.MISSING_KEY)))
    @ApiResponse(responseCode = "404", description = "Recebível inexistente",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Recebível inexistente", value = Examples.RECEIVABLE_NOT_FOUND)))
    @ApiResponse(responseCode = "409", description = "Recebível já liquidado (por outra chave ou outra requisição)",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Já liquidado", value = Examples.ALREADY_SETTLED)))
    @ApiResponse(responseCode = "422",
            description = "Chave já usada em outro pedido, ou recebível vencido (vencimento hoje ou no passado)",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Chave reutilizada", value = Examples.KEY_REUSED)))
    @ApiResponse(responseCode = "503",
            description = "Pagamento em USD sem cotação válida. Nada é gravado: repita com a mesma chave depois",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Sem cotação válida", value = Examples.FX_UNAVAILABLE)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<SettlementResponse> settle(
            @Parameter(description = "UUID gerado pelo cliente para este pedido; o mesmo em cada retry",
                    example = "3f2b8c1e-9d4a-4f6b-8e2a-1c5d7e9f0a3b")
            @RequestHeader(IDEMPOTENCY_KEY) UUID idempotencyKey,
            @RequestBody SettleRequest request);

    @Operation(summary = "Liquida um lote de recebíveis, item a item",
            description = """
                    Cada item passa pela mesma liquidação unitária, na sua própria transação: um item recusado não \
                    desfaz nem bloqueia os outros. A chave de cada item é derivada da Idempotency-Key do lote e do \
                    recebível, então reenviar o mesmo lote devolve as liquidações já feitas (status 200 no item) e \
                    tenta de novo só os itens que falharam. Responde 200 se todos os itens deram certo e 207 se \
                    algum foi recusado; cada item traz o próprio status.""")
    @ApiResponse(responseCode = "200", description = "Todos os itens liquidados (agora ou por repetição)",
            content = @Content(schema = @Schema(implementation = BatchSettlementResponse.class)))
    @ApiResponse(responseCode = "207", description = "Ao menos um item recusado; veja o status de cada item",
            content = @Content(schema = @Schema(implementation = BatchSettlementResponse.class)))
    @ApiResponse(responseCode = "400",
            description = "Idempotency-Key ausente ou inválida, lote vazio ou com mais de 100 itens, recebível "
                    + "repetido ou item inválido. Nada é liquidado",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Recebível repetido", value = Examples.INVALID_BATCH)))
    @PostMapping(path = "/batch", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<BatchSettlementResponse> settleBatch(
            @Parameter(description = "UUID gerado pelo cliente para este lote; o mesmo em cada reenvio",
                    example = "8a1f3c2e-5b7d-4e9a-a1c3-2d4f6b8e0a1c")
            @RequestHeader(IDEMPOTENCY_KEY) UUID idempotencyKey,
            @RequestBody BatchSettleRequest request);

    @Operation(summary = "Consulta uma liquidação")
    @ApiResponse(responseCode = "200", description = "Liquidação",
            content = @Content(schema = @Schema(implementation = SettlementResponse.class)))
    @ApiResponse(responseCode = "404", description = "Liquidação inexistente",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Inexistente", value = Examples.SETTLEMENT_NOT_FOUND)))
    @GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    SettlementResponse find(@Parameter(description = "Id da liquidação") @PathVariable UUID id);

    @Operation(summary = "Extrato de liquidações, mais recentes primeiro",
            description = """
                    Filtros opcionais e combináveis: período (datas de Brasília, inclusivas nas duas pontas), \
                    cedente e moeda de pagamento. Paginação no servidor. Um cedente inexistente devolve a página \
                    vazia, porque é um filtro e não a busca de um recurso.""")
    @ApiResponse(responseCode = "200", description = "Uma página do extrato")
    @ApiResponse(responseCode = "400",
            description = "Data, cedente ou moeda em formato inválido, período invertido (from depois de to), "
                    + "página negativa ou tamanho fora de 1 a 100",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Período invertido", value = Examples.INVERTED_PERIOD)))
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    PageResponse<SettlementResponse> list(
            @ParameterObject @ModelAttribute SettlementStatementParams params);

    /** Exemplos de erro, conferidos pelo {@code ApiProblemContractTest} (campos e status, não o texto). */
    final class Examples {

        static final String MISSING_KEY = """
                {"title": "Cabeçalho obrigatório ausente", "status": 400, "detail": "Informe o cabeçalho \
                Idempotency-Key"}""";

        static final String RECEIVABLE_NOT_FOUND = """
                {"title": "Recebível não encontrado", "status": 404, "detail": "Recebível \
                7c9e6679-7425-40de-944b-e07fc1f90ae7 não encontrado"}""";

        static final String ALREADY_SETTLED = """
                {"title": "Recebível já liquidado", "status": 409, "detail": "O recebível \
                7c9e6679-7425-40de-944b-e07fc1f90ae7 já foi liquidado"}""";

        static final String KEY_REUSED = """
                {"title": "Chave de idempotência reutilizada", "status": 422, "detail": "A chave de idempotência \
                3f2b8c1e-9d4a-4f6b-8e2a-1c5d7e9f0a3b já foi usada em outro pedido de liquidação. Gere uma nova \
                chave para cada liquidação"}""";

        static final String FX_UNAVAILABLE = """
                {"title": "Câmbio indisponível", "status": 503, "detail": "Sem cotação USD/BRL válida: o provedor \
                de câmbio está indisponível e a última cotação é de 2026-11-30T14:00:00 (validade de 4 h). Informe \
                uma cotação manual ou tente mais tarde"}""";

        static final String INVALID_BATCH = """
                {"title": "Lote inválido", "status": 400, "detail": "O recebível \
                7c9e6679-7425-40de-944b-e07fc1f90ae7 aparece mais de uma vez no lote"}""";

        static final String SETTLEMENT_NOT_FOUND = """
                {"title": "Liquidação não encontrada", "status": 404, "detail": "Liquidação \
                9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d não encontrada"}""";

        static final String INVERTED_PERIOD = """
                {"title": "Dados inválidos", "status": 400, "detail": "Um ou mais campos estão ausentes ou em \
                formato inválido", "errors": [{"field": "period", "messages": ["a data final (to) deve ser igual \
                ou posterior à inicial (from)"]}]}""";

        private Examples() {
        }
    }
}
