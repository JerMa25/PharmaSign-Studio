package com.ledmatrix.domain;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Horloge d'un montage : durée d'une image, bornes, et montage dont l'horloge est corrigée. */
class HardwareClockTest {

    @Test
    @DisplayName("Durée d'une image : adresses × diviseur / fréquence")
    void dureeDUneImage() {
        assertEquals(Duration.ofNanos(50_874_404), new HardwareClock(2_516, 8).imagePeriod(16));
        assertEquals(Duration.ofMillis(50), new HardwareClock(5_120, 16).imagePeriod(16));
        assertEquals(Duration.ofNanos(102_400_000), new HardwareClock(2_500, 16).imagePeriod(16));
        assertEquals(Duration.ofMillis(32), new HardwareClock(1_000, 1).imagePeriod(32));
    }

    @Test
    @DisplayName("Valeurs refusées : fréquence nulle, négative, infinie ou non numérique, diviseur hors bornes")
    void bornes() {
        for (double f : new double[] {0, -1, Double.NaN, Double.POSITIVE_INFINITY, HardwareClock.MAX_FREQUENCY_HZ + 1}) {
            assertThrows(IllegalArgumentException.class, () -> new HardwareClock(f, 1), "fréquence " + f);
        }
        assertThrows(IllegalArgumentException.class, () -> new HardwareClock(1, 0));
        assertThrows(IllegalArgumentException.class, () -> new HardwareClock(1, HardwareClock.MAX_DIVIDER + 1));
        assertThrows(IllegalArgumentException.class, () -> new HardwareClock(1, 1).imagePeriod(0));
        assertTrue(new HardwareClock(HardwareClock.MAX_FREQUENCY_HZ, 1).imagePeriod(1).isPositive());
    }

    @Test
    @DisplayName("Corriger l'horloge ne change aucun octet : seule la durée d'une image suit")
    void horlogeCorrigee() {
        HardwareAdapter schematic = new TwoEpromPanelAdapter();
        HardwareAdapter corrected = new ClockedHardwareAdapter(schematic, new HardwareClock(5_120, 16));
        HardwareAdapter unknown = new ClockedHardwareAdapter(schematic, null);
        byte[] payload = new byte[32];
        for (int i = 0; i < payload.length; i++) {
            payload[i] = (byte) (37 * i + 11);
        }
        BinaryRepresentation image = new BinaryRepresentation(payload, 16, 16, 2);
        for (int memory = 0; memory < 2; memory++) {
            byte[] expected = schematic.adapt(image).memory(memory);
            assertArrayEquals(expected, corrected.adapt(image).memory(memory));
            assertArrayEquals(expected, unknown.adapt(image).memory(memory));
        }
        assertEquals(Duration.ofMillis(50), corrected.adapt(image).profile().imageDuration().orElseThrow());
        assertTrue(unknown.profile().imageDuration().isEmpty());
    }
}
