package com.ledmatrix.application.port;

import java.nio.file.Path;

/**
 * Port d'écriture du .bin (SDD F-2). Implémenté par LocalBinaryFileWriter.
 * Il reçoit des octets déjà générés : il n'encode ni ne transforme rien (note de F-2).
 * En cas d'échec, lève une OperationException (C12) : WRITE_FAILED, WRITE_INTERRUPTED ou DISK_FULL.
 */
public interface BinaryFileWriterPort {
    void write(Path destination, byte[] data);
}
