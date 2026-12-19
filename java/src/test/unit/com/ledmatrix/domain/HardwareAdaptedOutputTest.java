package com.ledmatrix.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Les données communes à tous les montages (C13, C14) sont cohérentes et immuables. */
class HardwareAdaptedOutputTest {

    private static HardwareProfile profile(List<HardwareMemory> memories, List<String> leds) {
        return new HardwareProfile("essai", 1, 16, 16, memories, 2, 1, 1, leds, "convention");
    }

    private static final HardwareProfile ONE = profile(List.of(new HardwareMemory("ROM", "L1", "EPROM")), List.of("C1-C8", "C9-C16"));

    @Test
    @DisplayName("Autant de contenus que de mémoires, chacun à la taille de la mémoire ; sinon refusé")
    void contenusCoherents() {
        assertThrows(IllegalArgumentException.class, () -> new HardwareAdaptedOutput(ONE, List.of(), 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new HardwareAdaptedOutput(ONE, List.of(new byte[3]), 1, 1));
        assertEquals(2, new HardwareAdaptedOutput(ONE, List.of(new byte[2]), 1, 1).memory(0).length);
    }

    @Test
    @DisplayName("Immuable : modifier les octets donnés ou reçus ne change pas le résultat")
    void immuable() {
        byte[] given = {1, (byte) 0xFF};
        HardwareAdaptedOutput out = new HardwareAdaptedOutput(ONE, List.of(given), 1, 1);
        given[0] = 9;
        out.memory(0)[0] = 9;
        assertEquals(1, out.byteAt(0, 0));
        assertEquals(0xFF, out.byteAt(0, 1));   // octet non signé
    }

    @Test
    @DisplayName("Défilement = plus d'une image par cycle")
    void defilement() {
        assertFalse(new HardwareAdaptedOutput(ONE, List.of(new byte[2]), 1, 1).scrolling());
        assertTrue(new HardwareAdaptedOutput(ONE, List.of(new byte[2]), 2, 1).scrolling());
    }

    @Test
    @DisplayName("Profil incohérent refusé : aucune mémoire, deux mémoires du même nom, image plus grande que la mémoire")
    void profilIncoherent() {
        HardwareMemory rom = new HardwareMemory("ROM", "L1", "EPROM");
        assertThrows(IllegalArgumentException.class, () -> profile(List.of(), List.of("a")));
        assertThrows(IllegalArgumentException.class, () -> profile(List.of(rom, rom), List.of("a")));
        assertThrows(IllegalArgumentException.class, () -> profile(List.of(rom), List.of("a", "b", "c")));
    }

    @Test
    @DisplayName("Le profil garde sa propre copie des listes")
    void profilImmuable() {
        List<String> leds = new ArrayList<>(List.of("a"));
        HardwareProfile p = profile(List.of(new HardwareMemory("ROM", "L1", "EPROM")), leds);
        leds.add("b");
        assertEquals(1, p.bytesPerImage());
    }

    @Test
    @DisplayName("Durée de la boucle : 2,05 s avec U7 ; 13,0 s avec U4 + U5 (rapport de l'équipe, § 5.3) ; durée nulle refusée")
    void dureeDeLaBoucle() {
        assertEquals(2.048, new SingleEpromPanelAdapter().profile().loopSeconds(), 0.0001);
        assertEquals(13.02, new TwoEpromPanelAdapter().profile().loopSeconds(), 0.01);
        assertThrows(IllegalArgumentException.class,
                () -> new HardwareProfile("essai", 1, 16, 16, ONE.memories(), 2, 1, 0, List.of("C1-C8", "C9-C16"), "convention"));
    }
}
