package dev.matheus.creditengine.adapter.in.web;

import org.junit.jupiter.api.Test;

import dev.matheus.creditengine.ApiIntegrationTest;

/** O painel monta o cadastro de recebível a partir desta lista: os três cedentes do seed, em ordem de nome. */
class AssignorApiTest extends ApiIntegrationTest {

    @Test
    void listsSeededAssignorsByName() {
        http.get().uri("/assignors").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(3)
                .jsonPath("$[0].name").isEqualTo("Alfa Distribuidora de Alimentos Ltda")
                .jsonPath("$[0].cnpj").isEqualTo("11222333000181")
                .jsonPath("$[0].id").isEqualTo("a5519000-0000-4000-8000-000000000001")
                .jsonPath("$[2].name").isEqualTo("Gama Comércio de Têxteis Ltda");
    }
}
