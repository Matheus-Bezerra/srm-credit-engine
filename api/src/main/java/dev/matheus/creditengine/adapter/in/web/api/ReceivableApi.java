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
import org.springframework.web.bind.annotation.RequestMapping;

import dev.matheus.creditengine.adapter.in.web.dto.PageResponse;
import dev.matheus.creditengine.adapter.in.web.dto.error.ApiProblem;
import dev.matheus.creditengine.adapter.in.web.dto.receivable.ReceivableQuery;
import dev.matheus.creditengine.adapter.in.web.dto.receivable.ReceivableResponse;
import dev.matheus.creditengine.adapter.in.web.dto.receivable.RegisterReceivableRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Recebíveis", description = "Cadastro e consulta dos títulos comprados dos cedentes")
@RequestMapping("/receivables")
public interface ReceivableApi {

    @Operation(summary = "Cadastra um recebível",
            description = "O título entra pendente (PENDING) e é liquidado depois, em POST /settlements. O valor de "
                    + "face é sempre em BRL; a moeda de pagamento só é escolhida na liquidação.")
    @ApiResponse(responseCode = "201", description = "Recebível cadastrado",
            headers = @Header(name = "Location", description = "URL do recebível criado"),
            content = @Content(schema = @Schema(implementation = ReceivableResponse.class)))
    @ApiResponse(responseCode = "400", description = "Campo ausente ou em formato inválido, ou valor de face ≤ 0",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Campo inválido", value = Examples.VALIDATION)))
    @ApiResponse(responseCode = "422", description = "Cedente não cadastrado, ou vencimento hoje ou no passado",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = {
                            @ExampleObject(name = "Cedente inexistente", value = Examples.UNKNOWN_ASSIGNOR),
                            @ExampleObject(name = "Vencimento no passado", value = Examples.TERM)}))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ReceivableResponse> register(@RequestBody RegisterReceivableRequest request);

    @Operation(summary = "Consulta um recebível")
    @ApiResponse(responseCode = "200", description = "Recebível",
            content = @Content(schema = @Schema(implementation = ReceivableResponse.class)))
    @ApiResponse(responseCode = "404", description = "Recebível inexistente",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Inexistente", value = Examples.NOT_FOUND)))
    @GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    ReceivableResponse find(@Parameter(description = "Id do recebível") @PathVariable UUID id);

    @Operation(summary = "Lista recebíveis, mais recentes primeiro",
            description = "Paginação no servidor. Com status=PENDING, são os títulos que o painel pode liquidar.")
    @ApiResponse(responseCode = "200", description = "Uma página de recebíveis")
    @ApiResponse(responseCode = "400", description = "Status desconhecido, página negativa ou tamanho fora de 1 a 100",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Tamanho inválido", value = Examples.PAGE)))
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    PageResponse<ReceivableResponse> list(@ParameterObject @ModelAttribute ReceivableQuery query);

    /** Exemplos de erro, conferidos pelo {@code ApiProblemContractTest} (campos e status, não o texto). */
    final class Examples {

        static final String VALIDATION = """
                {"title": "Dados inválidos", "status": 400, "detail": "Um ou mais campos estão ausentes ou em \
                formato inválido", "errors": [{"field": "assignorId", "messages": ["é obrigatório"]}]}""";

        static final String UNKNOWN_ASSIGNOR = """
                {"title": "Cedente inexistente", "status": 422, "detail": "Cedente \
                a5519000-0000-4000-8000-000000000009 não cadastrado"}""";

        static final String TERM = """
                {"title": "Prazo inválido", "status": 422, "detail": "O vencimento (2026-11-30) deve ser posterior \
                à data da liquidação (2026-11-30)"}""";

        static final String NOT_FOUND = """
                {"title": "Recebível não encontrado", "status": 404, "detail": "Recebível \
                7c9e6679-7425-40de-944b-e07fc1f90ae7 não encontrado"}""";

        static final String PAGE = """
                {"title": "Dados inválidos", "status": 400, "detail": "Um ou mais campos estão ausentes ou em \
                formato inválido", "errors": [{"field": "size", "messages": ["deve estar entre 1 e 100"]}]}""";

        private Examples() {
        }
    }
}
