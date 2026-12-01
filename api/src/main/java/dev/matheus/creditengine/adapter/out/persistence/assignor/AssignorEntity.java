package dev.matheus.creditengine.adapter.out.persistence.assignor;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Só leitura: os cedentes vêm do seed (sem CRUD, ver DECISIONS.md). */
@Entity
@Table(name = "assignors")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class AssignorEntity {

    @Id
    private UUID id;

    @Column(nullable = false, length = 14, columnDefinition = "bpchar(14)")
    private String cnpj;

    @Column(nullable = false, length = 200)
    private String name;
}
