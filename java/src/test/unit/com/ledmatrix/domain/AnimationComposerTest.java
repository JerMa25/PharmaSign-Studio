package com.ledmatrix.domain;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Animations sur les montages : chaque écran contient exactement l'image fixe attendue à ce moment. */
class AnimationComposerTest {

    private static BinaryRepresentation frame(int value) {
        byte[] b = new byte[32];
        Arrays.fill(b, (byte) value);
        b[0] = (byte) 0x80;   // coin haut gauche : repère d'orientation
        return new BinaryRepresentation(b, 16, 16, 2);
    }

    private static void check(HardwareAdapter adapter) {
        List<BinaryRepresentation> frames = List.of(frame(0xFF), frame(0x18), frame(0x00));
        HardwareAdaptedOutput out = new AnimationComposer(adapter).compose(frames);
        HardwareProfile p = adapter.profile();
        int size = p.bytesPerImage(), screens = p.imagesRead();
        for (int m = 0; m < p.memories().size(); m++) {
            byte[] content = out.memory(m);
            for (int s = 0; s < screens; s++) {
                byte[] still = adapter.adapt(frames.get(s * 3 / screens)).memory(m);
                assertArrayEquals(Arrays.copyOf(still, size), Arrays.copyOfRange(content, s * size, (s + 1) * size), "écran " + s);
            }
            int read = screens * size;
            assertArrayEquals(Arrays.copyOf(content, read), Arrays.copyOfRange(content, read, 2 * read), "2e moitié = 1re");
        }
        assertEquals(3, out.steps());
        assertEquals(screens, out.cycleImages());
    }

    @Test
    @DisplayName("EPROM U7 : 128 écrans partagés entre les images, octets de l'adaptateur inchangés")
    void uneEprom() {
        check(new SingleEpromPanelAdapter());
    }

    @Test
    @DisplayName("Montage de l'équipe (U4 + U5) : fonctionne sans code particulier")
    void deuxEproms() {
        check(new TwoEpromPanelAdapter());
    }

    @Test
    @DisplayName("Aucune, trop d'images, ou image plus large que le panneau : refus")
    void refus() {
        AnimationComposer composer = new AnimationComposer(new SingleEpromPanelAdapter());
        assertThrows(IllegalArgumentException.class, () -> composer.compose(List.of()));
        assertThrows(IllegalArgumentException.class, () -> composer.compose(Collections.nCopies(129, frame(0))));
        var wide = new BinaryRepresentation(new byte[3], 1, 17, 3);
        assertThrows(IllegalArgumentException.class, () -> composer.compose(List.of(wide, wide)));
    }
}
