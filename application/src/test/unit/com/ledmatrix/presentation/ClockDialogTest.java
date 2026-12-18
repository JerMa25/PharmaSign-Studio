package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ledmatrix.domain.HardwareClock;
import java.util.Optional;
import java.util.prefs.Preferences;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Réglage de l'horloge : lecture de la saisie, affichage, enregistrement dans les préférences. */
class ClockDialogTest {

    @Test
    @DisplayName("Saisies acceptées : unités, virgule ou point, espaces des milliers")
    void saisiesAcceptees() {
        for (String text : new String[] {"2516", "2 516", "2\u202F516 Hz", "2,516 kHz", " 2.516 kHz ", "2516Hz"}) {
            assertEquals(2_516, ClockDialog.parse(text).orElseThrow(), 1e-9, text);
        }
        assertEquals(1e6, ClockDialog.parse("1 MHz").orElseThrow(), 1e-3);
    }

    @Test
    @DisplayName("Saisies refusées : vide, zéro, négatif, texte, hors bornes")
    void saisiesRefusees() {
        for (String text : new String[] {null, "", "  ", "0", "-5", "abc", "12 V", "1,2,3", "101 MHz"}) {
            assertTrue(ClockDialog.parse(text).isEmpty(), String.valueOf(text));
        }
    }

    @Test
    @DisplayName("Ce qui est affiché se relit à l'identique")
    void allerRetour() {
        for (double f : new double[] {2_516, 2_500.5, 5_120, 1, 1_000_000}) {
            assertEquals(f, ClockDialog.parse(ClockDialog.hertz(f)).orElseThrow(), 1e-9, ClockDialog.hertz(f));
        }
    }

    @Test
    @DisplayName("Préférences : réglage relu, « inconnue » distincte de « rien réglé », valeur illisible ignorée")
    void preferences() throws Exception {
        Preferences node = Preferences.userRoot().node("com/ledmatrix/essai-horloge-" + System.nanoTime());
        try {
            LocalPreferences preferences = new LocalPreferences(node);
            assertTrue(preferences.clock("M").isEmpty());
            ClockSetting setting = new ClockSetting(new HardwareClock(2_516, 8));
            preferences.clock("M", setting);
            assertEquals(Optional.of(setting), preferences.clock("M"));
            preferences.clock("M", ClockSetting.UNKNOWN);
            assertEquals(Optional.of(ClockSetting.UNKNOWN), preferences.clock("M"));
            preferences.forgetClock("M");
            assertTrue(preferences.clock("M").isEmpty());
            for (String key : new String[] {"abc", "1", "0;8", "2516;x"}) {
                preferences.clock("M", setting);
                node.put(node.keys()[0], key);
                assertTrue(preferences.clock("M").isEmpty(), key);
            }
        } finally {
            node.removeNode();
        }
    }
}
