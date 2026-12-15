// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
package com.ledmatrix.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Projet natif du MVP : un seul motif (F-1, « MVP assumption »). */
public final class Project {
    public static final int CURRENT_SCHEMA_VERSION = 1;

    private final UUID id;
    private final String name;
    private final int schemaVersion;
    private final Instant createdAt;
    private Instant modifiedAt;
    private final Pattern pattern;

    public Project(UUID id, String name, int schemaVersion, Instant createdAt, Instant modifiedAt, Pattern pattern) {
        this.id = Objects.requireNonNull(id);
        this.name = Objects.requireNonNull(name);
        this.schemaVersion = schemaVersion;
        this.createdAt = Objects.requireNonNull(createdAt);
        this.modifiedAt = Objects.requireNonNull(modifiedAt);
        this.pattern = Objects.requireNonNull(pattern);
    }

    public UUID id() { return id; }
    public String name() { return name; }
    public int schemaVersion() { return schemaVersion; }
    public Instant createdAt() { return createdAt; }
    public Instant modifiedAt() { return modifiedAt; }
    public Pattern pattern() { return pattern; }

    public void markModified() {
        modifiedAt = Instant.now();
    }

    public boolean isValid() {
        return !name.isBlank() && pattern.isDimensionallyValid() && !modifiedAt.isBefore(createdAt);
    }
}
