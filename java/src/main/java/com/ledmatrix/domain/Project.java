// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
package com.ledmatrix.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Projet natif du MVP : un motif (F-1, « MVP assumption »). Ajout du 17 déc. 2026, à valider par l'équipe : l'effet
 * de ce motif et, s'il y en a, les autres animations jouées avec lui.
 */
public final class Project {
    public static final int CURRENT_SCHEMA_VERSION = 1;

    private final UUID id;
    private final String name;
    private final int schemaVersion;
    private final Instant createdAt;
    private Instant modifiedAt;
    private final Pattern pattern;
    private final List<AnimatedPattern> animations;
    private final int current;

    public Project(UUID id, String name, int schemaVersion, Instant createdAt, Instant modifiedAt, Pattern pattern) {
        this(id, name, schemaVersion, createdAt, modifiedAt, List.of(new AnimatedPattern(pattern, AnimationEffect.NONE)), 0);
    }

    /**
     * @param animations toutes les animations, dans l'ordre où elles sont jouées ; au moins une
     * @param current numéro de celle dont le motif est « le » motif du projet, au sens du SDD
     */
    public Project(UUID id, String name, int schemaVersion, Instant createdAt, Instant modifiedAt,
                   List<AnimatedPattern> animations, int current) {
        this.id = Objects.requireNonNull(id);
        this.name = Objects.requireNonNull(name);
        this.schemaVersion = schemaVersion;
        this.createdAt = Objects.requireNonNull(createdAt);
        this.modifiedAt = Objects.requireNonNull(modifiedAt);
        this.animations = List.copyOf(animations);
        this.current = Objects.checkIndex(current, this.animations.size());
        this.pattern = this.animations.get(current).pattern();
    }

    public UUID id() { return id; }
    public String name() { return name; }
    public int schemaVersion() { return schemaVersion; }
    public Instant createdAt() { return createdAt; }
    public Instant modifiedAt() { return modifiedAt; }
    public Pattern pattern() { return pattern; }
    public List<AnimatedPattern> animations() { return animations; }
    public int current() { return current; }

    public void markModified() {
        modifiedAt = Instant.now();
    }

    public boolean isValid() {
        return !name.isBlank() && animations.stream().allMatch(a -> a.pattern().isDimensionallyValid()) && !modifiedAt.isBefore(createdAt);
    }
}
