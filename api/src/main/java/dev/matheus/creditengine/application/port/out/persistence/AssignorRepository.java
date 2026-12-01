package dev.matheus.creditengine.application.port.out.persistence;

import java.util.List;
import java.util.UUID;

import dev.matheus.creditengine.domain.assignor.Assignor;

public interface AssignorRepository {

    /** Todos os cedentes, por nome. São poucos (seed), por isso sem paginação. */
    List<Assignor> findAll();

    boolean existsById(UUID id);
}
