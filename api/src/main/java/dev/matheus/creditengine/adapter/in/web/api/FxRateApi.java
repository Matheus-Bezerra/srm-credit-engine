package dev.matheus.creditengine.adapter.in.web.api;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import dev.matheus.creditengine.adapter.in.web.dto.error.ApiProblem;
import dev.matheus.creditengine.adapter.in.web.dto.fx.FxRateResponse;
import dev.matheus.creditengine.adapter.in.web.dto.fx.ManualFxRateRequest;
import dev.matheus.creditengine.domain.Currency;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Câmbio", description = "Cotações com vigência: consulta da vigente e atualização manual")
@RequestMapping("/fx-rates")
public interface FxRateApi {

    @Operation(summary = "Consulta a cotação vigente",
            description = """
                    Consulta o provedor (com timeout, retry e circuit breaker) e grava o que ele publicou. Devolve \
                    a cotação de maior vigência até agora, que pode ser uma manual mais recente. Com o provedor \
                    fora, devolve a última gravada se tiver até 4 h.""")
    @ApiResponse(responseCode = "200", description = "Cotação vigente",
            content = @Content(schema = @Schema(implementation = FxRateResponse.class)))
    @ApiResponse(responseCode = "422", description = "Par de moedas não operado (só USD/BRL)",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(responseCode = "503",
            description = "Sem cotação válida (provedor fora e última cotação com mais de 4 h)",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Sem cotação válida", value = Examples.UNAVAILABLE)))
    @GetMapping(path = "/current", produces = MediaType.APPLICATION_JSON_VALUE)
    FxRateResponse current(
            @Parameter(description = "Moeda base", example = "USD") @RequestParam(defaultValue = "USD") Currency base,
            @Parameter(description = "Moeda cotada", example = "BRL") @RequestParam(defaultValue = "BRL") Currency quote);

    @Operation(summary = "Registra uma cotação manual",
            description = "Para quando o provedor estiver fora ou a mesa precisar corrigir a cotação. A cotação "
                    + "gravada nunca é alterada: uma correção é uma nova cotação com vigência posterior. O horário "
                    + "é o de Brasília, sem offset; um horário com offset ou Z é recusado.")
    @ApiResponse(responseCode = "201", description = "Cotação registrada",
            content = @Content(schema = @Schema(implementation = FxRateResponse.class)))
    @ApiResponse(responseCode = "400",
            description = "Campo ausente ou em formato inválido, ou horário com offset ou Z",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Cotação inválida", value = Examples.INVALID_RATE)))
    @ApiResponse(responseCode = "409", description = "Já existe cotação do par com a mesma vigência",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Vigência repetida", value = Examples.DUPLICATE)))
    @ApiResponse(responseCode = "422", description = "Par não operado (só USD/BRL) ou vigência no futuro",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Vigência no futuro", value = Examples.FUTURE)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    FxRateResponse registerManual(@RequestBody ManualFxRateRequest request);

    /**
     * Exemplos de erro deste endpoint, como a API responde de verdade. O {@code ApiProblemContractTest} confere que
     * cada um tem os campos do {@link ApiProblem} e o status da resposta onde aparece (o texto da mensagem não é
     * conferido: se a mensagem mudar, atualize aqui).
     */
    final class Examples {

        static final String INVALID_RATE = """
                {"title": "Dados inválidos", "status": 400, "detail": "Um ou mais campos estão ausentes ou em \
                formato inválido", "errors": [{"field": "rate", "messages": ["deve ser um valor decimal com até 10 \
                dígitos inteiros e 8 casas, ponto como separador"]}]}""";

        static final String DUPLICATE = """
                {"title": "Cotação já registrada", "status": 409, "detail": "Já existe cotação USD/BRL com vigência \
                a partir de 2026-11-30T22:23:07"}""";

        static final String FUTURE = """
                {"title": "Cotação recusada", "status": 422, "detail": "A vigência da cotação não pode estar no \
                futuro: 2026-12-01T10:00:00"}""";

        static final String UNAVAILABLE = """
                {"title": "Câmbio indisponível", "status": 503, "detail": "Sem cotação USD/BRL válida: o provedor \
                de câmbio está indisponível e a última cotação é de 2026-11-30T14:00:00 (validade de 4 h). Informe \
                uma cotação manual ou tente mais tarde"}""";

        private Examples() {
        }
    }
}
