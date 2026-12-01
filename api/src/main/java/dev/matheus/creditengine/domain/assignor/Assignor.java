package dev.matheus.creditengine.domain.assignor;

import java.util.Objects;
import java.util.UUID;

/** Cedente: a empresa que vende o recebível ao fundo. Cadastrado por seed nesta versão (ver DECISIONS.md). */
public record Assignor(UUID id, String cnpj, String name) {

    public Assignor {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(cnpj, "cnpj");
        Objects.requireNonNull(name, "name");
    }
}
