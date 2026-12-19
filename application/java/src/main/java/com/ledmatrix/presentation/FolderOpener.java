package com.ledmatrix.presentation;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * « Ouvrir le dossier » après l'export (maquette 10) : lance le gestionnaire de fichiers du système
 * (D-13 : Windows et Linux ; macOS en plus). Plus fiable que HostServices de JavaFX, qui cherche un
 * navigateur web sous Linux.
 */
final class FolderOpener {

    private FolderOpener() {
    }

    static List<String> command(String osName, Path folder) {
        String os = osName.toLowerCase(Locale.ROOT);
        String program = os.contains("win") ? "explorer" : os.contains("mac") ? "open" : "xdg-open";
        return List.of(program, folder.toString());
    }

    /** Lance la commande sans attendre ; lève IOException si le programme est introuvable. */
    static void open(Path folder) throws IOException {
        new ProcessBuilder(command(System.getProperty("os.name", ""), folder)).inheritIO().start();
    }
}
