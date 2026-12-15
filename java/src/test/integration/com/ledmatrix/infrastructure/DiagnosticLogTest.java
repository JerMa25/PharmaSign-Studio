package com.ledmatrix.infrastructure;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Journal de diagnostic (SDD § 4.3 « Journalisation » : informations utiles au diagnostic). */
class DiagnosticLogTest {

    @TempDir
    Path dir;

    @Test
    @DisplayName("Une erreur journalisée arrive dans erreurs-0.log, avec sa trace")
    void ecritLaTrace() throws IOException {
        Optional<DiagnosticLog> log = DiagnosticLog.install(dir);
        assertTrue(log.isPresent());
        try {
            System.getLogger("com.ledmatrix.test").log(System.Logger.Level.ERROR, "Erreur inattendue",
                    new IllegalStateException("panne simulée"));
        } finally {
            log.get().close();
        }
        String text = Files.readString(dir.resolve("erreurs-0.log"), StandardCharsets.UTF_8);
        assertTrue(text.contains("Erreur inattendue"), text);
        assertTrue(text.contains("IllegalStateException") && text.contains("panne simulée"), text);
    }

    @Test
    @DisplayName("Les informations ordinaires (INFO) ne remplissent pas le journal")
    void ignoreInfo() throws IOException {
        DiagnosticLog log = DiagnosticLog.install(dir).orElseThrow();
        try {
            System.getLogger("com.ledmatrix.test").log(System.Logger.Level.INFO, "bavardage");
        } finally {
            log.close();
        }
        assertTrue(!Files.readString(dir.resolve("erreurs-0.log")).contains("bavardage"));
    }

    @Test
    @DisplayName("Dossier inutilisable (c'est un fichier) → pas de journal, mais aucune exception")
    void dossierInutilisable() throws IOException {
        Path notADir = Files.writeString(dir.resolve("fichier"), "x");
        assertDoesNotThrow(() -> assertTrue(DiagnosticLog.install(notADir.resolve("sous-dossier")).isEmpty()));
    }
}
