package dev.matheus.creditengine.adapter.in.web.dto.error;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Descreve, para o Swagger, o corpo dos erros ({@code application/problem+json}, RFC 9457). Quem monta a resposta
 * de verdade é o {@code ApiExceptionHandler}, com o {@code ProblemDetail} do Spring; este tipo só documenta.
 * O {@code ApiProblemContractTest} garante que os dois não divergem.
 *
 * <p>No lote de liquidações ele também é serializado de verdade, como o problema de cada item recusado.
 *
 * <p>Existe porque o schema padrão do {@code ProblemDetail} no Swagger desenha um {@code properties} aninhado e
 * valores de mentira, e não mostra o {@code errors}, que na resposta real vem solto no nível de cima.
 */
@Schema(description = "Erro no formato RFC 9457 (Problem Details), com título e detalhe em português")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiProblem(
        @Schema(description = "Resumo curto do erro", example = "Dados inválidos") String title,
        @Schema(description = "Código HTTP, repetido no corpo", example = "400") int status,
        @Schema(description = "Explicação do que houve e, quando possível, o que fazer",
                example = "Um ou mais campos estão ausentes ou em formato inválido") String detail,
        @Schema(description = "Só nos erros de validação (400): um item por campo inválido, com todas as mensagens "
                + "dele", requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<FieldProblem> errors) {

    @Schema(description = "Campo inválido e o motivo")
    public record FieldProblem(
            @Schema(description = "Nome do campo no JSON da requisição", example = "faceValue") String field,
            @Schema(description = "Mensagens de validação do campo", example = "[\"deve ser maior que zero\"]")
            List<String> messages) {
    }
}
