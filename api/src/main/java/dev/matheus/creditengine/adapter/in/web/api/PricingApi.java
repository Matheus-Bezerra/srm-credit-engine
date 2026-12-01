package dev.matheus.creditengine.adapter.in.web.api;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

import dev.matheus.creditengine.adapter.in.web.dto.error.ApiProblem;
import dev.matheus.creditengine.adapter.in.web.dto.pricing.SimulationRequest;
import dev.matheus.creditengine.adapter.in.web.dto.pricing.SimulationResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Precificação", description = "Simulação do valor pago ao cedente")
@RequestMapping("/pricing")
public interface PricingApi {

    @Operation(summary = "Simula a liquidação de um recebível agora",
            description = """
                    Calcula VP = face / (1 + taxa base + spread)^(dias/30) com a data de hoje (America/Sao_Paulo), \
                    a taxa base vigente e, se o pagamento for em USD, a cotação USD/BRL vigente. Não grava \
                    liquidação: é um cálculo, por isso responde 200 e não 201. É POST porque recebe um corpo.""")
    @ApiResponse(responseCode = "200", description = "Simulação calculada",
            content = @Content(schema = @Schema(implementation = SimulationResponse.class)))
    @ApiResponse(responseCode = "400",
            description = "Campo ausente, em formato inválido ou valor de face ≤ 0; ou corpo que não é um JSON válido",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Campo inválido", value = Examples.VALIDATION)))
    @ApiResponse(responseCode = "422",
            description = "Vencimento hoje ou no passado, ou valor de face tão pequeno que o valor pago arredonda a zero",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Vencimento no passado", value = Examples.TERM)))
    @ApiResponse(responseCode = "503",
            description = "Pagamento em USD sem cotação válida (provedor fora e última cotação com mais de 4 h)",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(name = "Sem cotação válida", value = Examples.FX_UNAVAILABLE)))
    @PostMapping(path = "/simulations", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    SimulationResponse simulate(@RequestBody SimulationRequest request);

    /**
     * Exemplos de erro deste endpoint, como a API responde de verdade. O {@code ApiProblemContractTest} confere que
     * cada um tem os campos do {@link ApiProblem} e o status da resposta onde aparece (o texto da mensagem não é
     * conferido: se a mensagem mudar, atualize aqui).
     */
    final class Examples {

        static final String VALIDATION = """
                {"title": "Dados inválidos", "status": 400, "detail": "Um ou mais campos estão ausentes ou em \
                formato inválido", "errors": [{"field": "faceValue", "messages": ["deve ser maior que zero"]}]}""";

        static final String TERM = """
                {"title": "Prazo inválido", "status": 422, "detail": "O vencimento (2026-11-30) deve ser posterior \
                à data da liquidação (2026-11-30)"}""";

        static final String FX_UNAVAILABLE = """
                {"title": "Câmbio indisponível", "status": 503, "detail": "Sem cotação USD/BRL válida: o provedor \
                de câmbio está indisponível e a última cotação é de 2026-11-30T14:00:00 (validade de 4 h). Informe \
                uma cotação manual ou tente mais tarde"}""";

        private Examples() {
        }
    }
}
