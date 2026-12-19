package com.ledmatrix.application.port;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Objects;

/** Un projet récent (SCR-01, maquette 1) : chemin, dimensions affichées en badge, date d'ouverture. */
public record RecentProject(Path path, int rows, int columns, Instant openedAt) {
    public RecentProject {
        Objects.requireNonNull(path);
        Objects.requireNonNull(openedAt);
    }
}
