package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** « Ouvrir le dossier » après l'export (maquette 10) : la commande du gestionnaire de fichiers de chaque système (D-13). */
class FolderOpenerTest {

    private final Path folder = Path.of("/tmp/exports");

    @Test
    @DisplayName("Windows : explorer")
    void windows() {
        assertEquals(List.of("explorer", folder.toString()), FolderOpener.command("Windows 11", folder));
    }

    @Test
    @DisplayName("macOS : open")
    void mac() {
        assertEquals(List.of("open", folder.toString()), FolderOpener.command("Mac OS X", folder));
    }

    @Test
    @DisplayName("Linux et autres : xdg-open")
    void linux() {
        assertEquals(List.of("xdg-open", folder.toString()), FolderOpener.command("Linux", folder));
    }
}
