package com.ledmatrix.application.usecase;

import java.nio.file.Path;
import java.util.List;

/**
 * Résultat d'un export : les fichiers écrits, un par mémoire du montage et dans le même ordre que
 * {@code HardwareProfile.memories()}.
 */
public record ExportedFiles(List<Path> paths, int bytesPerFile) {

    public ExportedFiles {
        paths = List.copyOf(paths);
    }
}
