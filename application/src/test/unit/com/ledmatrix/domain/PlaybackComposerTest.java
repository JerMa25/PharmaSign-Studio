package com.ledmatrix.domain;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Animations et vitesse : même rangement des octets que les adaptateurs, cycles et limites. */
class PlaybackComposerTest {

    private static final LogicalBinaryEncoder ENCODER = new LogicalBinaryEncoderImpl();

    /** Motif de rows × columns dont la case (r, c) est allumée si lit(r, c). */
    private static BinaryRepresentation pattern(int rows, int columns, java.util.function.BiPredicate<Integer, Integer> lit) {
        Pattern p = new Pattern(UUID.randomUUID(), "essai", PatternOrigin.GRAPHICAL, new MatrixConfiguration(rows, columns), null);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < columns; c++) {
                if (lit.test(r, c)) {
                    p.setCellState(r, c, CellState.ON);
                }
            }
        }
        return ENCODER.encode(p);
    }

    private static byte[] image(HardwareAdaptedOutput out, int memory, int image) {
        int size = out.profile().bytesPerImage();
        return Arrays.copyOfRange(out.memory(memory), image * size, (image + 1) * size);
    }

    @Test
    @DisplayName("Défilement à une image par position : identique, octet par octet, à celui de TwoEpromPanelAdapter")
    void memeDefilementQueLAdaptateur() {
        HardwareAdapter two = new TwoEpromPanelAdapter();
        BinaryRepresentation band = pattern(16, 40, (r, c) -> (r * 7 + c * 3) % 5 == 0);
        HardwareAdaptedOutput reference = two.adapt(band);
        HardwareAdaptedOutput composed = PlaybackComposer.compose(two, PlaybackComposer.scrollSteps(band, 16), 1);
        assertArrayEquals(reference.memory(0), composed.memory(0), "U4");
        assertArrayEquals(reference.memory(1), composed.memory(1), "U5");
        assertEquals(reference.cycleImages(), composed.cycleImages());
        assertEquals(reference.repetitions(), composed.repetitions());
    }

    @Test
    @DisplayName("Image fixe en vitesse automatique : identique à l'image fixe de chaque montage")
    void imageFixe() {
        BinaryRepresentation cross = pattern(16, 16, (r, c) -> r == 7 || c == 7);
        for (HardwareAdapter adapter : List.of(new TwoEpromPanelAdapter(), new SingleEpromPanelAdapter())) {
            int hold = PlaybackComposer.automaticImagesPerStep(adapter.profile(), 1);
            HardwareAdaptedOutput composed = PlaybackComposer.compose(adapter, List.of(cross), hold);
            HardwareAdaptedOutput reference = adapter.adapt(cross);
            for (int m = 0; m < reference.profile().memories().size(); m++) {
                assertArrayEquals(reference.memory(m), composed.memory(m), adapter.profile().name());
            }
        }
    }

    @Test
    @DisplayName("Animation de 2 images tenues 3 images : 0,0,0,1,1,1 puis on recommence ; le reste est éteint")
    void animation() {
        HardwareAdapter two = new TwoEpromPanelAdapter();
        BinaryRepresentation a = pattern(16, 16, (r, c) -> c == 0);
        BinaryRepresentation b = pattern(16, 16, (r, c) -> c == 15);
        HardwareAdaptedOutput out = PlaybackComposer.compose(two, List.of(a, b), 3);
        assertEquals(6, out.cycleImages());
        assertEquals(256 / 6, out.repetitions());
        assertEquals(2, out.steps());
        byte[] imageA = image(two.adapt(a), 0, 0), imageB = image(two.adapt(b), 1, 0);
        for (int i = 0; i < 252; i++) {
            boolean first = (i % 6) < 3;
            assertArrayEquals(first ? imageA : new byte[16], image(out, 0, i), "U4, image " + i);
            assertArrayEquals(first ? new byte[16] : imageB, image(out, 1, i), "U5, image " + i);
        }
        for (int i = 252; i < 256; i++) {   // 256 = 42 cycles de 6 + 4 images éteintes
            assertArrayEquals(new byte[16], image(out, 0, i));
        }
        // Au-delà des 256 images lues (4 096 octets), la mémoire répète le début.
        assertArrayEquals(Arrays.copyOfRange(out.memory(0), 0, 4096), Arrays.copyOfRange(out.memory(0), 4096, 8192));
    }

    @Test
    @DisplayName("Fenêtre : le texte entre par la droite (position 0 : panneau vide, dernière : dernière colonne à gauche)")
    void fenetres() {
        BinaryRepresentation band = pattern(8, 20, (r, c) -> c == 0 || c == 19);
        List<BinaryRepresentation> steps = PlaybackComposer.scrollSteps(band, 16);
        assertEquals(36, steps.size());
        assertTrue(Arrays.equals(new byte[16], steps.getFirst().payload()), "panneau vide au départ");
        BinaryRepresentation entering = steps.get(1);   // colonne 0 de la bande en x = 15
        assertEquals(0x01, entering.payload()[1] & 0xFF);
        BinaryRepresentation last = steps.getLast();    // colonne 19 en x = 0
        assertEquals(0x80, last.payload()[0] & 0xFF);
        assertEquals(16, last.columns());
    }

    @Test
    @DisplayName("Cycle plus long que les images lues, étape plus large que le panneau : refusés")
    void limites() {
        HardwareAdapter single = new SingleEpromPanelAdapter();
        BinaryRepresentation small = pattern(16, 16, (r, c) -> true);
        assertThrows(IllegalArgumentException.class, () -> PlaybackComposer.compose(single, List.of(small, small), 65));
        assertThrows(IllegalArgumentException.class,
                () -> PlaybackComposer.compose(single, List.of(pattern(16, 17, (r, c) -> true)), 1));
        assertEquals(64, PlaybackComposer.automaticImagesPerStep(single.profile(), 2));
        assertEquals(42, PlaybackComposer.maxSteps(single.profile(), 3));
    }

    @Test
    @DisplayName("Durée d'une image : connue pour U4 et U5 (50,87 ms sur le schéma de l'équipe), inconnue pour U7")
    void dureeDUneImage() {
        assertEquals(java.time.Duration.ofNanos(50_874_404), new TwoEpromPanelAdapter().profile().imageDuration().orElseThrow());
        assertTrue(new SingleEpromPanelAdapter().profile().imageDuration().isEmpty());
    }

    @Test
    @DisplayName("Vitesse automatique : jamais plus de 3 changements par seconde tant que les images tiennent en mémoire")
    void vitesseAutomatiqueSansFlash() {
        HardwareProfile panel = new TwoEpromPanelAdapter().profile();
        java.time.Duration image = panel.imageDuration().orElseThrow();
        for (int steps = 2; steps <= panel.imagesRead(); steps++) {
            int hold = PlaybackComposer.automaticImagesPerStep(panel, steps);
            assertTrue(hold >= 1 && hold * steps <= panel.imagesRead(), steps + " étapes");
            java.time.Duration step = image.multipliedBy(hold);
            if (panel.imagesRead() / steps >= 7) {           // 7 × 50,87 ms = 356 ms : le plancher peut être tenu
                assertTrue(step.compareTo(PlaybackComposer.MIN_AUTOMATIC_STEP) >= 0, steps + " étapes : " + step);
                assertTrue(step.compareTo(PlaybackComposer.MAX_AUTOMATIC_STEP) <= 0, steps + " étapes : " + step);
            } else {                                         // trop d'images : la vitesse la plus lente possible
                assertEquals(panel.imagesRead() / steps, hold);
            }
        }
    }
}
