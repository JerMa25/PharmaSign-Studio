package com.ledmatrix.domain;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * TC-53 : montage à UNE EPROM (U7) du membre 4. Les octets attendus sont RECOPIÉS de fichiers qui
 * fonctionnent sur ce montage (8_croix_tournante, 7_coeur_croix, test_une_led, 11 déc. 2026).
 */
class SingleEpromPanelAdapterTest {

    private final HardwareAdapter adapter = new SingleEpromPanelAdapter();

    private static BinaryRepresentation logical(String... lines) {
        Pattern p = new Pattern(UUID.randomUUID(), "test", PatternOrigin.GRAPHICAL,
                new MatrixConfiguration(lines.length, lines[0].length()), null);
        for (int r = 0; r < lines.length; r++) {
            for (int c = 0; c < lines[r].length(); c++) {
                if (lines[r].charAt(c) == '1') {
                    p.setCellState(r, c, CellState.ON);
                }
            }
        }
        return new LogicalBinaryEncoderImpl().encode(p);
    }

    private static String hex(HardwareAdaptedOutput out, int screen) {
        return HexFormat.ofDelimiter(" ").withUpperCase().formatHex(out.memory(0), screen * 32, screen * 32 + 32);
    }

    /** Relit l'écran comme le circuit : A0-A2 = ligne du module, A3-A4 = module, bit = colonne. */
    private static boolean isOn(HardwareAdaptedOutput out, int screen, int row, int column) {
        int module = (row >= 8 ? 2 : 0) + (column >= 8 ? 1 : 0);
        return ((out.byteAt(0, screen * 32 + module * 8 + row % 8) >> (column % 8)) & 1) == 1;
    }

    /** Une image de 8_croix_tournante (bras droit) : asymétrique, elle révèle toute inversion gauche / droite. */
    private static final String[] BRAS_DROIT = {
            "0000000000000000",
            "0000000000000000",
            "0000000000000000",
            "0000000000000000",
            "0000000000000000",
            "0000000000000000",
            "0000001111111111",
            "0000001111111111",
            "0000001111111111",
            "0000001111111111",
            "0000000000000000",
            "0000000000000000",
            "0000000000000000",
            "0000000000000000",
            "0000000000000000",
            "0000000000000000"};

    private static final String[] COEUR = {
            "0000000000000000",
            "0011110000111100",
            "0111111001111110",
            "1111111111111111",
            "1111111111111111",
            "1111111111111111",
            "1111111111111111",
            "0111111111111110",
            "0011111111111100",
            "0001111111111000",
            "0000111111110000",
            "0000011111100000",
            "0000001111000000",
            "0000000110000000",
            "0000000000000000",
            "0000000000000000"};

    @Test
    @DisplayName("Reproduit octet par octet une image de 8_croix_tournante et le cœur de 7_coeur_croix")
    void imagesDeReference() {
        assertEquals("00 00 00 00 00 00 C0 C0 00 00 00 00 00 00 FF FF "
                + "C0 C0 00 00 00 00 00 00 FF FF 00 00 00 00 00 00",
                hex(adapter.adapt(logical(BRAS_DROIT)), 0));
        assertEquals("00 3C 7E FF FF FF FF FE 00 3C 7E FF FF FF FF 7F "
                + "FC F8 F0 E0 C0 80 00 00 3F 1F 0F 07 03 01 00 00",
                hex(adapter.adapt(logical(COEUR)), 0));
    }

    @Test
    @DisplayName("test_une_led : la LED en haut à gauche est le bit 0 du premier octet")
    void uneLed() {
        byte[] u7 = adapter.adapt(logical("1")).memory(0);
        assertEquals(1, u7[0]);
        for (int a = 1; a < 32; a++) {
            assertEquals(0, u7[a], "adresse " + a);
        }
    }

    @Test
    @DisplayName("Image fixe (16 colonnes au plus) : la même dans les 256 écrans")
    void imageFixe() {
        HardwareAdaptedOutput out = adapter.adapt(logical(COEUR));
        assertFalse(out.scrolling());
        for (int s = 0; s < 256; s++) {
            assertEquals(hex(out, 0), hex(out, s), "écran " + s);
        }
    }

    /** Colonnes toutes différentes deux à deux : la colonne c (à partir de 1) s'écrit c en binaire. */
    private static String[] band(int columns) {
        String[] lines = new String[8];
        for (int r = 0; r < 8; r++) {
            StringBuilder b = new StringBuilder();
            for (int c = 1; c <= columns; c++) {
                b.append((c >> r) & 1);
            }
            lines[r] = b.toString();
        }
        return lines;
    }

    /** Position du défilement : numéro de la colonne du motif visible à droite du panneau (0 = aucune). */
    private static int rightmost(HardwareAdaptedOutput out, int screen) {
        int value = 0;
        for (int r = 0; r < 8; r++) {
            value |= (isOn(out, screen, r, 15) ? 1 : 0) << r;
        }
        return value;
    }

    @Test
    @DisplayName("Défilement : un seul passage étalé sur les 128 écrans lus, chaque position tenue le plus longtemps possible")
    void defilementEtale() {
        HardwareAdaptedOutput out = adapter.adapt(logical(band(35)));   // « ouvert » : 35 colonnes
        assertTrue(out.scrolling());
        assertEquals(128, out.cycleImages());
        assertEquals(1, out.repetitions());
        assertEquals(51, out.steps());
        int[] held = new int[36];
        int previous = 0;
        for (int s = 0; s < 128; s++) {
            int now = rightmost(out, s);
            if (now != 0) {
                assertTrue(now == previous || now == previous + 1, "écran " + s + " : saut de " + previous + " à " + now);
                held[now]++;
                previous = now;
            }
        }
        assertEquals(35, previous);
        for (int c = 1; c <= 35; c++) {
            assertTrue(held[c] == 2 || held[c] == 3, "colonne " + c + " tenue " + held[c] + " écrans");
        }
    }

    @Test
    @DisplayName("Le texte entre par la droite, sort par la gauche, et avance d'une colonne à chaque position")
    void sensDuDefilement() {
        HardwareAdaptedOutput out = adapter.adapt(logical(band(112)));   // 128 positions : un écran chacune
        assertEquals("00 ".repeat(32).strip(), hex(out, 0));
        for (int s = 0; s < 127; s++) {
            for (int r = 0; r < 16; r++) {
                for (int c = 1; c < 16; c++) {
                    assertEquals(isOn(out, s, r, c), isOn(out, s + 1, r, c - 1), "écran " + s);
                }
            }
        }
        assertEquals(1, rightmost(out, 1));
    }

    @Test
    @DisplayName("La moitié non lue (A12 à la masse) recopie la première")
    void deuxiemeMoitie() {
        byte[] u7 = adapter.adapt(logical(band(35))).memory(0);
        assertArrayEquals(Arrays.copyOfRange(u7, 0, 4096), Arrays.copyOfRange(u7, 4096, 8192));
    }

    @Test
    @DisplayName("Limites : 16 lignes et 112 colonnes (128 écrans moins la largeur du panneau)")
    void limites() {
        assertEquals(128, adapter.adapt(logical("1".repeat(112))).steps());
        assertThrows(IllegalArgumentException.class, () -> adapter.adapt(logical("1".repeat(113))));
        String[] tall = new String[17];
        Arrays.fill(tall, "1");
        assertThrows(IllegalArgumentException.class, () -> adapter.adapt(logical(tall)));
    }

    @Test
    @DisplayName("Le profil décrit le schéma : une 27C64 (U7), 32 octets par écran, 128 écrans lus")
    void profil() {
        HardwareProfile p = adapter.profile();
        assertEquals(List.of(new HardwareMemory("U7", "C1-C16", "EPROM U7")), p.memories());
        assertEquals(32, p.bytesPerImage());
        assertEquals(128, p.imagesRead());
        assertEquals(8192, p.bytesPerMemory());
        assertEquals(112, p.maxColumns());
        assertEquals("L1, C1-C8", p.ledsByAddress().get(0));
        assertEquals("L1, C9-C16", p.ledsByAddress().get(8));
        assertEquals("L9, C1-C8", p.ledsByAddress().get(16));
        assertEquals("L16, C9-C16", p.ledsByAddress().get(31));
    }
}
