package com.ledmatrix.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ledmatrix.application.port.RecentProject;
import com.ledmatrix.application.port.RecentProjectsPort;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Projets récents (UXD D-19, SCR-01, MSG-09) : proposition hors SDD. */
class RecentProjectsUseCaseTest {

    private static final class InMemory implements RecentProjectsPort {
        List<RecentProject> stored = new ArrayList<>();

        @Override public List<RecentProject> load() { return stored; }
        @Override public void store(List<RecentProject> projects) { stored = new ArrayList<>(projects); }
    }

    private final InMemory port = new InMemory();
    private final RecentProjectsUseCase useCase = new RecentProjectsUseCase(port,
            Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"), ZoneOffset.UTC));

    private List<String> names() {
        return useCase.list().stream().map(p -> p.path().getFileName().toString()).toList();
    }

    @Test
    @DisplayName("Le dernier projet ouvert passe en tête, sans doublon")
    void enTete() {
        useCase.record(Path.of("a.ledproj"), 8, 8);
        useCase.record(Path.of("b.ledproj"), 16, 16);
        useCase.record(Path.of("./a.ledproj"), 8, 32);
        assertEquals(List.of("a.ledproj", "b.ledproj"), names());
        assertEquals(32, useCase.list().getFirst().columns());
        assertEquals(Instant.parse("2026-12-15T10:00:00Z"), useCase.list().getFirst().openedAt());
    }

    @Test
    @DisplayName("Dix projets au plus (D-19)")
    void dixAuPlus() {
        for (int i = 0; i < 12; i++) {
            useCase.record(Path.of("p" + i + ".ledproj"), 8, 8);
        }
        assertEquals(10, useCase.list().size());
        assertEquals("p11.ledproj", names().getFirst());
    }

    @Test
    @DisplayName("Retirer un projet introuvable (MSG-09 : « Le retirer de la liste ? »)")
    void retirer() {
        useCase.record(Path.of("a.ledproj"), 8, 8);
        useCase.record(Path.of("b.ledproj"), 8, 8);
        useCase.forget(Path.of("a.ledproj"));
        assertEquals(List.of("b.ledproj"), names());
        useCase.forget(Path.of("absent.ledproj"));
        assertEquals(1, useCase.list().size());
    }

    @Test
    @DisplayName("Les chemins sont enregistrés en absolu")
    void absolu() {
        useCase.record(Path.of("a.ledproj"), 8, 8);
        assertTrue(useCase.list().getFirst().path().isAbsolute());
    }
}
