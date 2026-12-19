package com.ledmatrix.infrastructure;

import com.ledmatrix.application.port.BinaryFileWriterPort;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Adaptateur du port BinaryFileWriterPort (SDD F-2, composant C11).
 * Il écrit les octets reçus tels quels : pas d'en-tête, pas de transformation (SDD § 9.2.3).
 * La confirmation avant écrasement est faite AVANT, par l'interface (SDD § 5.2.2.2 B).
 */
public final class LocalBinaryFileWriter implements BinaryFileWriterPort {

    private final AtomicFileWriter files;

    public LocalBinaryFileWriter() {
        this(new AtomicFileWriter());
    }

    LocalBinaryFileWriter(AtomicFileWriter files) {
        this.files = Objects.requireNonNull(files);
    }

    @Override
    public void write(Path destination, byte[] data) {
        Objects.requireNonNull(data, "data");
        if (data.length == 0) {
            throw new IllegalArgumentException("aucun octet à écrire : un .bin a au moins 1 octet");
        }
        files.write(destination, data);
    }
}
