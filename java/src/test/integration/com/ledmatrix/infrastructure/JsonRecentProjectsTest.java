package com.ledmatrix.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ledmatrix.application.port.RecentProject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Préférences « projets récents » sur disque (D-19). */
class JsonRecentProjectsTest {

    @TempDir
    Path dir;

    @Test
    @DisplayName("Aller-retour : chemin, dimensions et date conservés, dossier créé au besoin")
    void allerRetour() {
        Path file = dir.resolve("prefs/recent-projects.json");
        var list = List.of(new RecentProject(dir.resolve("a.ledproj"), 8, 32, Instant.parse("2026-12-15T10:00:00Z")),
                new RecentProject(dir.resolve("b é.ledproj"), 16, 16, Instant.parse("2026-12-14T09:00:00Z")));
        new JsonRecentProjects(file).store(list);
        assertEquals(list, new JsonRecentProjects(file).load());
    }

    @Test
    @DisplayName("Passage au nom PharmaSign : la liste de l'ancien dossier est reprise une fois, sans l'effacer")
    void ancienDossier() {
        Path old = dir.resolve(".generateur-led/recent-projects.json");
        var list = List.of(new RecentProject(dir.resolve("a.ledproj"), 8, 8, Instant.parse("2026-12-15T10:00:00Z")));
        new JsonRecentProjects(old).store(list);
        assertEquals(list, JsonRecentProjects.in(dir).load());
        assertTrue(Files.exists(old));
        JsonRecentProjects.in(dir).store(List.of());
        assertTrue(JsonRecentProjects.in(dir).load().isEmpty());
    }

    @Test
    @DisplayName("Fichier absent ou abîmé : liste vide, sans erreur (une préférence n'est jamais critique)")
    void absentOuAbime() throws Exception {
        assertTrue(new JsonRecentProjects(dir.resolve("absent.json")).load().isEmpty());
        Path bad = dir.resolve("bad.json");
        Files.writeString(bad, "{ pas du json");
        assertTrue(new JsonRecentProjects(bad).load().isEmpty());
        Files.writeString(bad, "{\"recent\":[{\"path\":\"x\"}]}");
        assertTrue(new JsonRecentProjects(bad).load().isEmpty());
    }

    @Test
    @DisplayName("Écriture impossible : ignorée en silence")
    void ecritureImpossible() throws Exception {
        Path blocker = dir.resolve("fichier");
        Files.writeString(blocker, "x");
        new JsonRecentProjects(blocker.resolve("sous/recent.json"))
                .store(List.of(new RecentProject(dir, 1, 1, Instant.now())));
    }
}
