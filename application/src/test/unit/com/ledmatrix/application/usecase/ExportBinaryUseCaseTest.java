package com.ledmatrix.application.usecase;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ledmatrix.application.port.BinaryFileWriterPort;
import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.BinaryRepresentation;
import com.ledmatrix.domain.HardwareAdaptedOutput;
import com.ledmatrix.domain.OtherPanelAdapter;
import com.ledmatrix.domain.SingleEpromPanelAdapter;
import com.ledmatrix.domain.TwoEpromPanelAdapter;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * TC-29, TC-38, TC-40, TC-50 : ExportBinaryUseCase avec un FAUX port d'écriture (aucun accès disque).
 * Depuis le 15 déc. (décision de l'utilisatrice), l'export produit les deux fichiers du montage
 * de l'équipe (U4 et U5) au lieu du .bin logique du SDD.
 */
class ExportBinaryUseCaseTest {

    /** Faux port : il mémorise ce qu'on lui demande d'écrire, ou simule une panne. */
    private static final class FakeWriter implements BinaryFileWriterPort {
        final List<Path> destinations = new ArrayList<>();
        final List<byte[]> written = new ArrayList<>();
        OperationException failure;
        int failOnCall = -1;

        @Override
        public void write(Path destination, byte[] data) {
            if (failure != null && (failOnCall < 0 || failOnCall == destinations.size())) {
                throw failure;
            }
            destinations.add(destination);
            written.add(data.clone());
        }
    }

    private static final Path FOLDER = Path.of("sortie");
    private final FakeWriter writer = new FakeWriter();
    private final ExportBinaryUseCase useCase = new ExportBinaryUseCase(writer, new TwoEpromPanelAdapter());

    /** Vecteur du SDD 3 × 5 « 11001 / 01100 / 10111 » (C8 60 B8). */
    private static BinaryRepresentation sdd() {
        return new BinaryRepresentation(new byte[] {(byte) 0xC8, 0x60, (byte) 0xB8}, 3, 5, 1);
    }

    @Test
    @DisplayName("TC-50 : deux fichiers « nom_U4.bin » et « nom_U5.bin » dans le dossier choisi")
    void deuxFichiers() {
        ExportedFiles files = useCase.execute(sdd(), FOLDER, "croix");
        assertEquals(List.of(FOLDER.resolve("croix_U4.bin"), FOLDER.resolve("croix_U5.bin")), writer.destinations);
        assertEquals(writer.destinations, files.paths());
        assertEquals(8192, files.bytesPerFile());
    }

    @Test
    @DisplayName("TC-40 : les octets écrits sont ceux de l'adaptation au montage, sans transformation")
    void octetsTransmis() {
        HardwareAdaptedOutput expected = useCase.prepare(sdd());
        useCase.execute(sdd(), FOLDER, "croix");
        assertArrayEquals(expected.memory(0), writer.written.get(0));
        assertArrayEquals(expected.memory(1), writer.written.get(1));
        assertEquals(0x05, writer.written.get(0)[0]);   // colonne 1 : lignes 1 et 3 allumées
    }

    @Test
    @DisplayName("Les noms prévus sont donnés avant l'export (pour demander la confirmation de remplacement)")
    void ciblesConnuesAvant() {
        assertEquals(List.of(FOLDER.resolve("a_U4.bin"), FOLDER.resolve("a_U5.bin")), useCase.targets(FOLDER, "a"));
    }

    @Test
    @DisplayName("TC-38 (R-11) : bits de remplissage non nuls → PADDING_BITS_NOT_ZERO, rien n'est écrit")
    void remplissageNonNulRefuse() {
        OperationException e = assertThrows(OperationException.class,
                () -> useCase.execute(new BinaryRepresentation(new byte[] {(byte) 0xC8, 0x60, (byte) 0xBF}, 3, 5, 1), FOLDER, "x"));
        assertEquals(ErrorCode.PADDING_BITS_NOT_ZERO, e.code());
        assertTrue(writer.written.isEmpty());
    }

    @Test
    @DisplayName("TC-30 : taille incohérente → ENGINE_RESULT_INCONSISTENT, rien n'est écrit")
    void tailleIncoherenteRefusee() {
        OperationException e = assertThrows(OperationException.class,
                () -> useCase.execute(new BinaryRepresentation(new byte[] {1}, 3, 5, 1), FOLDER, "x"));
        assertEquals(ErrorCode.ENGINE_RESULT_INCONSISTENT, e.code());
        assertTrue(writer.written.isEmpty());
    }

    @Test
    @DisplayName("TC-51 : plus de 16 lignes → CIRCUIT_TOO_TALL avec les nombres, rien n'est écrit")
    void tropHaut() {
        OperationException e = assertThrows(OperationException.class,
                () -> useCase.execute(new BinaryRepresentation(new byte[17], 17, 8, 1), FOLDER, "x"));
        assertEquals(ErrorCode.CIRCUIT_TOO_TALL, e.code());
        assertEquals(17, e.error().detail("rows"));
        assertEquals(16, e.error().detail("max"));
        assertTrue(writer.written.isEmpty());
    }

    @Test
    @DisplayName("TC-51 : plus de 240 colonnes → CIRCUIT_TOO_LONG, rien n'est écrit")
    void tropLong() {
        OperationException e = assertThrows(OperationException.class,
                () -> useCase.execute(new BinaryRepresentation(new byte[31], 1, 241, 31), FOLDER, "x"));
        assertEquals(ErrorCode.CIRCUIT_TOO_LONG, e.code());
        assertEquals(241, e.error().detail("columns"));
        assertEquals(240, e.error().detail("max"));
        assertTrue(writer.written.isEmpty());
    }

    @Test
    @DisplayName("Une panne du port (disque plein) remonte telle quelle à l'interface")
    void panneDuPortRemonte() {
        writer.failure = new OperationException(OperationError.of(ErrorCode.DISK_FULL, "name", "croix_U4.bin"));
        OperationException e = assertThrows(OperationException.class, () -> useCase.execute(sdd(), FOLDER, "croix"));
        assertEquals(ErrorCode.DISK_FULL, e.code());
    }

    @Test
    @DisplayName("Panne sur le 2e fichier : l'erreur remonte (U4 déjà écrit, à réexporter)")
    void panneSurU5() {
        writer.failure = new OperationException(OperationError.of(ErrorCode.WRITE_INTERRUPTED, "name", "croix_U5.bin"));
        writer.failOnCall = 1;
        OperationException e = assertThrows(OperationException.class, () -> useCase.execute(sdd(), FOLDER, "croix"));
        assertEquals(ErrorCode.WRITE_INTERRUPTED, e.code());
        assertEquals(List.of(FOLDER.resolve("croix_U4.bin")), writer.destinations);
    }

    @Test
    @DisplayName("TC-29 : motif tout éteint → avertissement PATTERN_ALL_OFF (MSG-12), l'export reste possible")
    void avertissementMotifEteint() {
        BinaryRepresentation allOff = new BinaryRepresentation(new byte[] {0, 0, 0}, 3, 5, 1);
        List<OperationError> warnings = useCase.warnings(allOff);
        assertEquals(1, warnings.size());
        assertEquals(ErrorCode.PATTERN_ALL_OFF, warnings.get(0).code());
        useCase.execute(allOff, FOLDER, "vide");
        assertEquals(2, writer.written.size());
    }

    @Test
    @DisplayName("Motif avec au moins une LED allumée : aucun avertissement")
    void pasDAvertissement() {
        assertEquals(List.of(), useCase.warnings(new BinaryRepresentation(new byte[] {0, 0x60, 0}, 3, 5, 1)));
    }

    @Test
    @DisplayName("Dossier ou nom absent : NullPointerException ; nom vide : IllegalArgumentException ; rien n'est écrit")
    void argumentsAbsents() {
        assertThrows(NullPointerException.class, () -> useCase.execute(sdd(), null, "x"));
        assertThrows(NullPointerException.class, () -> useCase.execute(sdd(), FOLDER, null));
        assertThrows(IllegalArgumentException.class, () -> useCase.execute(sdd(), FOLDER, "  "));
        assertTrue(writer.written.isEmpty());
    }

    @Test
    @DisplayName("TC-52 : un autre montage (8 × 32, une mémoire) s'exporte sans changer le cas d'utilisation")
    void autreMontage() {
        ExportBinaryUseCase other = new ExportBinaryUseCase(writer, new OtherPanelAdapter());
        assertEquals(List.of(FOLDER.resolve("croix_ROM.bin")), other.targets(FOLDER, "croix"));
        ExportedFiles files = other.execute(sdd(), FOLDER, "croix");
        assertEquals(List.of(FOLDER.resolve("croix_ROM.bin")), writer.destinations);
        assertEquals(64, files.bytesPerFile());
        byte[] rom = writer.written.getFirst();
        assertEquals((byte) 0xC8, rom[0]);
        assertEquals((byte) 0x60, rom[4]);
        assertEquals((byte) 0xB8, rom[8]);
    }

    @Test
    @DisplayName("TC-52 : les limites viennent du montage choisi (8 lignes et 32 colonnes ici, et non 16 et 240)")
    void limitesDeLAutreMontage() {
        ExportBinaryUseCase other = new ExportBinaryUseCase(writer, new OtherPanelAdapter());
        OperationException tall = assertThrows(OperationException.class,
                () -> other.prepare(new BinaryRepresentation(new byte[9], 9, 8, 1)));
        assertEquals(ErrorCode.CIRCUIT_TOO_TALL, tall.code());
        assertEquals(8, tall.error().detail("max"));
        OperationException longer = assertThrows(OperationException.class,
                () -> other.prepare(new BinaryRepresentation(new byte[5], 1, 33, 5)));
        assertEquals(ErrorCode.CIRCUIT_TOO_LONG, longer.code());
        assertEquals(32, longer.error().detail("max"));
        assertTrue(writer.written.isEmpty());
    }

    @Test
    @DisplayName("Plusieurs montages : le premier est choisi au départ, select() change les fichiers produits")
    void choixDuMontage() {
        ExportBinaryUseCase both = new ExportBinaryUseCase(writer,
                List.of(new SingleEpromPanelAdapter(), new TwoEpromPanelAdapter()));
        assertEquals(2, both.profiles().size());
        assertEquals(0, both.selectedIndex());
        assertEquals(List.of(FOLDER.resolve("croix_U7.bin")), both.execute(sdd(), FOLDER, "croix").paths());

        both.select(1);
        assertEquals(1, both.selectedIndex());
        assertEquals(both.profiles().get(1), both.profile());
        assertEquals(List.of(FOLDER.resolve("croix_U4.bin"), FOLDER.resolve("croix_U5.bin")),
                both.execute(sdd(), FOLDER, "croix").paths());
    }

    @Test
    @DisplayName("Montage inexistant refusé, le montage choisi ne change pas")
    void indiceHorsListe() {
        ExportBinaryUseCase both = new ExportBinaryUseCase(writer,
                List.of(new SingleEpromPanelAdapter(), new TwoEpromPanelAdapter()));
        assertThrows(IndexOutOfBoundsException.class, () -> both.select(2));
        assertThrows(IndexOutOfBoundsException.class, () -> both.select(-1));
        assertEquals(0, both.selectedIndex());
    }

    @Test
    @DisplayName("Liste de montages vide, ou deux montages de même nom : refus à la construction")
    void listeIncoherente() {
        assertThrows(IllegalArgumentException.class, () -> new ExportBinaryUseCase(writer, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new ExportBinaryUseCase(writer,
                List.of(new TwoEpromPanelAdapter(), new TwoEpromPanelAdapter())));
    }

    /** Image pleine de 16 × columns (toutes les LED allumées), encodée MSB d'abord. */
    private static BinaryRepresentation full(int columns) {
        int bytesPerRow = (columns + 7) / 8;
        byte[] payload = new byte[16 * bytesPerRow];
        for (int r = 0; r < 16; r++) {
            for (int c = 0; c < columns; c++) {
                payload[r * bytesPerRow + c / 8] |= (byte) (0x80 >>> (c % 8));
            }
        }
        return new BinaryRepresentation(payload, 16, columns, bytesPerRow);
    }

    @Test
    @DisplayName("Animation : une seule image en vitesse automatique donne exactement l'export habituel")
    void animationUneImage() {
        HardwareAdaptedOutput usual = useCase.prepare(full(16));
        HardwareAdaptedOutput same = useCase.prepare(List.of(full(16)), 0);
        assertArrayEquals(usual.memory(0), same.memory(0));
        assertArrayEquals(usual.memory(1), same.memory(1));
    }

    @Test
    @DisplayName("Animation trop longue pour les 256 images lues : ANIMATION_TOO_LONG, rien n'est écrit")
    void animationTropLongue() {
        OperationException e = assertThrows(OperationException.class,
                () -> useCase.execute(List.of(full(16), full(16)), 200, FOLDER, "anim"));
        assertEquals(ErrorCode.ANIMATION_TOO_LONG, e.error().code());
        assertEquals(400L, e.error().detail("images"));
        assertTrue(writer.written.isEmpty());
    }

    @Test
    @DisplayName("Image d'animation plus large que le panneau : ANIMATION_FRAME_TOO_WIDE (image 2)")
    void imageTropLarge() {
        OperationException e = assertThrows(OperationException.class,
                () -> useCase.prepare(List.of(full(16), full(20)), 1));
        assertEquals(ErrorCode.ANIMATION_FRAME_TOO_WIDE, e.error().code());
        assertEquals(2, e.error().detail("frame"));
    }

    @Test
    @DisplayName("Défilement ralenti : 2 images par position, cycle de 2 × (colonnes + 16) images")
    void defilementRalenti() {
        HardwareAdaptedOutput out = useCase.prepare(List.of(full(40)), 2);
        assertEquals(2 * (40 + 16), out.cycleImages());
        assertEquals(40 + 16, out.steps());
    }

    @Test
    @DisplayName("Avertissement MSG-12 pour une animation : seulement si toutes les images sont éteintes")
    void avertissementAnimation() {
        BinaryRepresentation off = new BinaryRepresentation(new byte[32], 16, 16, 2);
        assertEquals(1, useCase.warnings(List.of(off, off)).size());
        assertTrue(useCase.warnings(List.of(off, full(16))).isEmpty());
    }
}
