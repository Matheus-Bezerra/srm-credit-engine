package dev.matheus.creditengine.adapter.in.web.api;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import dev.matheus.creditengine.adapter.in.web.dto.assignor.AssignorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Cedentes", description = "Empresas que vendem recebíveis ao fundo")
@RequestMapping("/assignors")
public interface AssignorApi {

    @Operation(summary = "Lista os cedentes",
            description = "Cedentes cadastrados por seed, em ordem de nome. Sem paginação: são poucos.")
    @ApiResponse(responseCode = "200", description = "Cedentes")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    List<AssignorResponse> list();
}
