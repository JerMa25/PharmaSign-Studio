package com.ledmatrix.infrastructure;

import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Objects;

/**
 * Écriture sûre d'un fichier, commune au .ledproj et au .bin (SDD § 8 « Écriture sûre »,
 * § 5.2.2.2 : « écriture temporaire puis remplacement ; temporaire supprimé après succès ou échec »).
 *
 * 1. On écrit dans un fichier temporaire du MÊME dossier (.tmp_xxx.part).
 * 2. On force l'écriture sur le disque (sync).
 * 3. On renomme le temporaire à la place de la cible, en une seule opération.
 * Si une étape échoue, la cible n'a jamais été touchée et le temporaire est effacé.
 */
final class AtomicFileWriter {

    /** La façon d'écrire les octets dans le flux ; remplaçable dans les tests pour simuler une panne. */
    @FunctionalInterface
    interface Sink {
        void write(OutputStream out, byte[] data) throws IOException;
    }

    private final Sink sink;

    AtomicFileWriter() {
        this(OutputStream::write);
    }

    AtomicFileWriter(Sink sink) {
        this.sink = Objects.requireNonNull(sink);
    }

    void write(Path destination, byte[] data) {
        Objects.requireNonNull(destination, "destination");
        Objects.requireNonNull(data, "data");
        Path target = destination.toAbsolutePath();
        if (Files.isDirectory(target)) {
            throw failure(ErrorCode.WRITE_FAILED, target, null);
        }
        Path temporary;
        try {
            temporary = Files.createTempFile(target.getParent(), ".tmp_", ".part");
        } catch (IOException e) {
            // Rien n'a commencé : dossier absent, droits refusés… → MSG-06 (ou MSG-07 si disque plein)
            throw failure(translate(e, ErrorCode.WRITE_FAILED), target, e);
        }
        try {
            try (FileOutputStream out = new FileOutputStream(temporary.toFile())) {
                sink.write(out, data);
                out.flush();
                out.getFD().sync();
            }
            moveInPlace(temporary, target);
            temporary = null;
        } catch (IOException e) {
            // L'écriture avait commencé : la cible n'a pas été touchée → MSG-18 (ou MSG-07 si disque plein)
            throw failure(translate(e, ErrorCode.WRITE_INTERRUPTED), target, e);
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    // on garde l'erreur d'origine, plus utile que celle du nettoyage
                }
            }
        }
    }

    private static void moveInPlace(Path temporary, Path target) throws IOException {
        try {
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException notSupported) {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * Java ne donne pas de type d'exception pour « disque plein » : on reconnaît le message
     * du système (Linux/macOS : « No space left on device » ; Windows : « not enough space »).
     * Sinon, le code dépend du moment de la panne : WRITE_FAILED (MSG-06) si l'écriture n'a pas
     * pu commencer, WRITE_INTERRUPTED (MSG-18) si elle a été interrompue en cours de route.
     */
    static ErrorCode translate(IOException e, ErrorCode otherwise) {
        String message = String.valueOf(e.getMessage()).toLowerCase(Locale.ROOT);
        if (message.contains("no space left") || message.contains("not enough space")) {
            return ErrorCode.DISK_FULL;
        }
        return otherwise;
    }

    private static OperationException failure(ErrorCode code, Path target, Throwable cause) {
        Path name = target.getFileName();
        return new OperationException(OperationError.of(code, "name", name == null ? target.toString() : name.toString()), cause);
    }
}
