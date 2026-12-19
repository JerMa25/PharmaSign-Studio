package com.ledmatrix.infrastructure;

import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.OperationException;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** TC-25, TC-26, TC-31 : écriture du .bin sur un vrai disque (dossier temporaire de JUnit). */
class LocalBinaryFileWriterTest {

    private static final byte[] SDD_3X5 = {(byte) 0xC8, 0x60, (byte) 0xB8};   // SDD § 5.2.2.2 B

    @TempDir
    Path dir;

    private final LocalBinaryFileWriter writer = new LocalBinaryFileWriter();

    @Test
    @DisplayName("Les octets sont écrits tels quels, sans en-tête ni métadonnées (SDD § 9.2.3)")
    void ecritLesOctetsBruts() throws IOException {
        Path target = dir.resolve("croix.bin");
        writer.write(target, SDD_3X5);
        assertArrayEquals(SDD_3X5, Files.readAllBytes(target));
    }

    @Test
    @DisplayName("Un fichier existant est remplacé (la confirmation est faite avant, par l'interface)")
    void remplaceUnFichierExistant() throws IOException {
        Path target = dir.resolve("motif.bin");
        Files.write(target, new byte[] {1, 2, 3, 4, 5, 6, 7, 8});
        writer.write(target, SDD_3X5);
        assertArrayEquals(SDD_3X5, Files.readAllBytes(target));
    }

    @Test
    @DisplayName("Après succès, il ne reste aucun fichier temporaire dans le dossier")
    void aucunTemporaireApresSucces() throws IOException {
        writer.write(dir.resolve("a.bin"), SDD_3X5);
        assertEquals(List.of("a.bin"), fileNames());
    }

    @Test
    @DisplayName("TC-25 / TC-31 : dossier de destination inexistant → WRITE_FAILED (MSG-06)")
    void dossierInexistant() {
        OperationException e = assertThrows(OperationException.class,
                () -> writer.write(dir.resolve("absent").resolve("a.bin"), SDD_3X5));
        assertEquals(ErrorCode.WRITE_FAILED, e.code());
    }

    @Test
    @DisplayName("TC-25 : dossier en lecture seule → WRITE_FAILED (MSG-06)")
    void droitsRefuses() throws IOException {
        assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"), "système non POSIX");
        Path locked = Files.createDirectory(dir.resolve("verrouille"));
        Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("r-xr-xr-x"));
        try {
            assumeTrue(!Files.isWritable(locked), "exécuté en administrateur : les droits ne s'appliquent pas");
            OperationException e = assertThrows(OperationException.class,
                    () -> writer.write(locked.resolve("a.bin"), SDD_3X5));
            assertEquals(ErrorCode.WRITE_FAILED, e.code());
        } finally {
            Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("rwxr-xr-x"));
        }
    }

    @Test
    @DisplayName("La destination est un dossier → WRITE_FAILED, et le dossier n'est pas remplacé")
    void destinationEstUnDossier() throws IOException {
        Path folder = Files.createDirectory(dir.resolve("export.bin"));
        OperationException e = assertThrows(OperationException.class, () -> writer.write(folder, SDD_3X5));
        assertEquals(ErrorCode.WRITE_FAILED, e.code());
        assertTrue(Files.isDirectory(folder));
    }

    @Test
    @DisplayName("TC-26 / TC-31 : disque plein pendant l'écriture → DISK_FULL, ancien fichier intact, aucun temporaire")
    void disquePleinNeDetruitPasLAncienFichier() throws IOException {
        Path target = dir.resolve("motif.bin");
        byte[] old = {9, 9, 9};
        Files.write(target, old);
        // Faux « disque » : écrit un octet puis échoue comme le ferait un disque plein.
        AtomicFileWriter fullDisk = new AtomicFileWriter((out, data) -> {
            out.write(data, 0, 1);
            throw new IOException("No space left on device");
        });
        LocalBinaryFileWriter failing = new LocalBinaryFileWriter(fullDisk);

        OperationException e = assertThrows(OperationException.class, () -> failing.write(target, SDD_3X5));

        assertEquals(ErrorCode.DISK_FULL, e.code());
        assertArrayEquals(old, Files.readAllBytes(target));
        assertEquals(List.of("motif.bin"), fileNames());
    }

    @Test
    @DisplayName("Panne pendant l'écriture (après le début) → WRITE_INTERRUPTED (MSG-18), aucun temporaire")
    void autreErreurDEcriture() throws IOException {
        AtomicFileWriter broken = new AtomicFileWriter((out, data) -> {
            throw new IOException("Input/output error");
        });
        OperationException e = assertThrows(OperationException.class,
                () -> new LocalBinaryFileWriter(broken).write(dir.resolve("a.bin"), SDD_3X5));
        assertEquals(ErrorCode.WRITE_INTERRUPTED, e.code());
        assertEquals("a.bin", e.error().detail("name"));
        assertEquals(List.of(), fileNames());
    }

    @Test
    @DisplayName("TC-26 : panne pendant le remplacement d'un fichier existant → WRITE_INTERRUPTED, ancien fichier intact")
    void interruptionGardeLAncienFichier() throws IOException {
        Path target = dir.resolve("motif.bin");
        byte[] old = {9, 9, 9};
        Files.write(target, old);
        AtomicFileWriter broken = new AtomicFileWriter((out, data) -> {
            out.write(data, 0, 2);
            throw new IOException("Input/output error");
        });
        OperationException e = assertThrows(OperationException.class,
                () -> new LocalBinaryFileWriter(broken).write(target, SDD_3X5));
        assertEquals(ErrorCode.WRITE_INTERRUPTED, e.code());
        assertArrayEquals(old, Files.readAllBytes(target));
        assertEquals(List.of("motif.bin"), fileNames());
    }

    @Test
    @DisplayName("Un tableau vide est refusé : le SDD n'a jamais de .bin de 0 octet (1 x 1 = 1 octet)")
    void tableauVideRefuse() {
        assertThrows(IllegalArgumentException.class, () -> writer.write(dir.resolve("a.bin"), new byte[0]));
    }

    private List<String> fileNames() throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(p -> p.getFileName().toString()).sorted().toList();
        }
    }
}
