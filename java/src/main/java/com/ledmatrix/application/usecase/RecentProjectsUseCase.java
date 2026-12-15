package com.ledmatrix.application.usecase;

import com.ledmatrix.application.port.RecentProject;
import com.ledmatrix.application.port.RecentProjectsPort;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Projets récents (UXD D-19 : « dix au plus » ; SCR-01 ; MSG-09). PROPOSITION hors SDD F-2.
 * Un projet ouvert ou enregistré passe en tête ; un projet introuvable peut être retiré de la liste.
 */
public final class RecentProjectsUseCase {

    public static final int MAX = 10;

    private final RecentProjectsPort port;
    private final Clock clock;

    public RecentProjectsUseCase(RecentProjectsPort port) {
        this(port, Clock.systemUTC());
    }

    public RecentProjectsUseCase(RecentProjectsPort port, Clock clock) {
        this.port = Objects.requireNonNull(port);
        this.clock = Objects.requireNonNull(clock);
    }

    public List<RecentProject> list() {
        return List.copyOf(port.load());
    }

    public void record(Path file, int rows, int columns) {
        Path key = normalize(file);
        List<RecentProject> list = new ArrayList<>(port.load());
        list.removeIf(p -> normalize(p.path()).equals(key));
        list.addFirst(new RecentProject(key, rows, columns, clock.instant()));
        while (list.size() > MAX) {
            list.removeLast();
        }
        port.store(list);
    }

    public void forget(Path file) {
        Path key = normalize(file);
        List<RecentProject> list = new ArrayList<>(port.load());
        if (list.removeIf(p -> normalize(p.path()).equals(key))) {
            port.store(list);
        }
    }

    private static Path normalize(Path p) {
        return Objects.requireNonNull(p).toAbsolutePath().normalize();
    }
}
