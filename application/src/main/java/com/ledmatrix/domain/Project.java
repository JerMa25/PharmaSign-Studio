// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
package com.ledmatrix.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Projet natif du MVP : un seul motif (F-1, « MVP assumption »). */
public final class Project {
    public static final int CURRENT_SCHEMA_VERSION = 1;
    /** Schéma d'un projet animé (plusieurs images ou vitesse choisie), complément au SDD. */
    public static final int ANIMATED_SCHEMA_VERSION = 2;

    private final UUID id;
    private final String name;
    private final int schemaVersion;
    private final Instant createdAt;
    private Instant modifiedAt;
    private final Pattern pattern;
    /** Toutes les images, la première étant {@link #pattern()} (une seule hors animation). */
    private final List<Pattern> frames;
    /** Images du circuit par étape ; 0 = vitesse automatique (comportement du montage). */
    private final int imagesPerStep;

    public Project(UUID id, String name, int schemaVersion, Instant createdAt, Instant modifiedAt, Pattern pattern) {
        this(id, name, schemaVersion, createdAt, modifiedAt, List.of(pattern), 0);
    }

    /**
     * Projet animé (complément au SDD) : plusieurs images de mêmes dimensions, et la vitesse.
     *
     * @throws IllegalArgumentException si la liste est vide, si les images n'ont pas toutes les
     *         dimensions de la première, ou si la vitesse est négative
     */
    public Project(UUID id, String name, int schemaVersion, Instant createdAt, Instant modifiedAt,
                   List<Pattern> frames, int imagesPerStep) {
        this.id = Objects.requireNonNull(id);
        this.name = Objects.requireNonNull(name);
        this.schemaVersion = schemaVersion;
        this.createdAt = Objects.requireNonNull(createdAt);
        this.modifiedAt = Objects.requireNonNull(modifiedAt);
        this.frames = List.copyOf(frames);
        if (this.frames.isEmpty() || imagesPerStep < 0) {
            throw new IllegalArgumentException("au moins une image, et une vitesse positive ou nulle");
        }
        this.pattern = this.frames.getFirst();
        MatrixConfiguration size = pattern.matrixConfiguration();
        for (Pattern frame : this.frames) {
            if (frame.matrixConfiguration().rows() != size.rows() || frame.matrixConfiguration().columns() != size.columns()) {
                throw new IllegalArgumentException("toutes les images d'une animation ont les mêmes dimensions");
            }
        }
        this.imagesPerStep = imagesPerStep;
    }

    public UUID id() { return id; }
    public String name() { return name; }
    public int schemaVersion() { return schemaVersion; }
    public Instant createdAt() { return createdAt; }
    public Instant modifiedAt() { return modifiedAt; }
    public Pattern pattern() { return pattern; }
    public List<Pattern> frames() { return frames; }
    public int imagesPerStep() { return imagesPerStep; }
    /** Vrai pour une animation ou une vitesse choisie : le fichier demande alors le schéma 2. */
    public boolean isAnimated() { return frames.size() > 1 || imagesPerStep > 0; }

    public void markModified() {
        modifiedAt = Instant.now();
    }

    public boolean isValid() {
        return !name.isBlank() && frames.stream().allMatch(Pattern::isDimensionallyValid) && !modifiedAt.isBefore(createdAt);
    }
}
