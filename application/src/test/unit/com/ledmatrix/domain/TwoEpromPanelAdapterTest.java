package com.ledmatrix.domain;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HexFormat;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Adaptation au montage de l'équipe (docs/equipe/equipe_montage, 14 déc. 2026) : 2 EPROM 27C64,
 * U4 = colonnes 1 à 8 du panneau, U5 = colonnes 9 à 16. Les octets attendus sont RECOPIÉS des
 * fichiers qui fonctionnent sur ce montage (film_pharmacie_16 et pharmacie_de_la_gare) : ils ne
 * sont jamais recalculés par l'encodeur testé.
 */
class TwoEpromPanelAdapterTest {

    private final HardwareAdapter encoder = new TwoEpromPanelAdapter();

    /** Motif à partir de lignes « 0101… », passé par le moteur logique du SDD (chaîne réelle). */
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

    private static String hex(byte[] data, int image) {
        return HexFormat.ofDelimiter(" ").withUpperCase()
                .formatHex(Arrays.copyOfRange(data, image * 16, image * 16 + 16));
    }

    /** La LED (ligne, colonne) du panneau est-elle allumée à cette image ? (relecture comme le circuit) */
    private static boolean isOn(HardwareAdaptedOutput out, int image, int row, int column) {
        int address = image * 16 + column % 8 + (row >= 8 ? 8 : 0);
        return ((out.byteAt(column / 8, address) >> (row % 8)) & 1) == 1;
    }

    /** Image 120 de film_pharmacie_16 (une boîte de médicaments), redessinée en 16 × 16. */
    private static final String[] BOITE = {
        "0000000000000000",
        "0000000000000000",
        "0000111111100000",
        "0000100000110000",
        "0000100000111000",
        "0000100000001000",
        "0000101111101000",
        "0000100000001000",
        "0000101111101000",
        "0000100000001000",
        "0000101100001000",
        "0000100000001000",
        "0000100000001000",
        "0000111111111000",
        "0000000000000000",
        "0000000000000000",
    };

    /** Les 20 premières colonnes du texte de pharmacie_de_la_gare (« BIE… »). */
    private static final String[] DEBUT_TEXTE = {
        "00000000000000000000",
        "00000000000000000000",
        "00000000000000000000",
        "00000000000000000000",
        "11110011111011111010",
        "10001000100010000011",
        "10001000100010000010",
        "11110000100011110010",
        "10001000100010000010",
        "10001000100010000010",
        "11110011111011111010",
        "00000000000000000000",
        "00000000000000000000",
        "00000000000000000000",
        "00000000000000000000",
        "00000000000000000000",
    };

    @Nested
    @DisplayName("Image fixe (16 colonnes au plus)")
    class ImageFixe {

        @Test
        @DisplayName("Reproduit octet par octet l'image 120 de film_pharmacie_16 (U4 et U5)")
        void imageDeReference() {
            HardwareAdaptedOutput out = encoder.adapt(logical(BOITE));
            assertEquals("00 00 00 00 FC 04 44 44 00 00 00 00 3F 20 25 25", hex(out.memory(0), 0));
            assertEquals("44 44 5C 18 F0 00 00 00 21 21 21 20 3F 00 00 00", hex(out.memory(1), 0));
        }

        @Test
        @DisplayName("Deux fichiers de 8 192 octets (taille d'une 27C64), la même image dans les 512")
        void tailleEtRepetition() {
            HardwareAdaptedOutput out = encoder.adapt(logical(BOITE));
            assertEquals(8192, out.memory(0).length);
            assertEquals(8192, out.memory(1).length);
            for (int image = 1; image < 512; image++) {
                assertEquals(hex(out.memory(0), 0), hex(out.memory(0), image), "U4, image " + image);
                assertEquals(hex(out.memory(1), 0), hex(out.memory(1), image), "U5, image " + image);
            }
            assertFalse(out.scrolling());
            assertEquals(1, out.cycleImages());
        }

        @Test
        @DisplayName("Motif plus petit (3 × 5) : placé en haut à gauche du panneau, le reste éteint")
        void petitMotifEnHautAGauche() {
            HardwareAdaptedOutput out = encoder.adapt(logical("11001", "01100", "10111"));
            // Colonne 1 du panneau (adresse 0 de U4) : LED des lignes 1 et 3 → bits 0 et 2 → 0x05.
            assertEquals("05 03 06 04 05 00 00 00 00 00 00 00 00 00 00 00", hex(out.memory(0), 0));
            assertEquals("00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00", hex(out.memory(1), 0));
        }

        @Test
        @DisplayName("Une LED en ligne 9 : moitié basse du panneau, adresse 8, bit 0")
        void moitieBasse() {
            String[] lines = new String[16];
            Arrays.fill(lines, "0000000000000000");
            lines[8] = "0000000001000000";   // ligne 9, colonne 10 → U5, adresse 8 + 1, bit 0
            HardwareAdaptedOutput out = encoder.adapt(logical(lines));
            assertEquals(0x01, out.memory(1)[9]);
            assertEquals(1, Integer.bitCount(out.memory(1)[9] & 0xFF));
            for (int a = 0; a < 16; a++) {
                assertEquals(0, out.memory(0)[a], "U4 adresse " + a);
                if (a != 9) {
                    assertEquals(0, out.memory(1)[a], "U5 adresse " + a);
                }
            }
        }

        @Test
        @DisplayName("LED allumée = bit à 1 (le circuit ULN2803 inverse lui-même)")
        void polarite() {
            String[] lines = new String[16];
            Arrays.fill(lines, "1111111111111111");
            HardwareAdaptedOutput out = encoder.adapt(logical(lines));
            for (int a = 0; a < 16; a++) {
                assertEquals((byte) 0xFF, out.memory(0)[a]);
                assertEquals((byte) 0xFF, out.memory(1)[a]);
            }
        }
    }

    @Nested
    @DisplayName("Défilement (plus de 16 colonnes)")
    class Defilement {

        @Test
        @DisplayName("Reproduit les images 5, 10 et 20 de pharmacie_de_la_gare (texte qui entre par la droite)")
        void imagesDeReference() {
            HardwareAdaptedOutput out = encoder.adapt(logical(DEBUT_TEXTE));
            assertEquals("00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00", hex(out.memory(0), 5));
            assertEquals("00 00 00 F0 90 90 90 60 00 00 00 07 04 04 04 03", hex(out.memory(1), 5));
            assertEquals("00 00 00 00 00 00 F0 90 00 00 00 00 00 00 07 04", hex(out.memory(0), 10));
            assertEquals("90 90 60 00 10 10 F0 10 04 04 03 00 04 04 07 04", hex(out.memory(1), 10));
            assertEquals("60 00 10 10 F0 10 10 00 03 00 04 04 07 04 04 00", hex(out.memory(0), 20));
            assertEquals("F0 90 90 90 10 00 F0 20 07 04 04 04 04 00 07 00", hex(out.memory(1), 20));
        }

        @Test
        @DisplayName("Un cycle = colonnes + 16 images : le panneau part vide et finit vide")
        void cycle() {
            HardwareAdaptedOutput out = encoder.adapt(logical(DEBUT_TEXTE));
            assertTrue(out.scrolling());
            assertEquals(20 + 16, out.cycleImages());
            byte[] empty = new byte[16];
            assertArrayEquals(empty, Arrays.copyOfRange(out.memory(0), 0, 16));
            assertArrayEquals(empty, Arrays.copyOfRange(out.memory(1), 0, 16));
        }

        @Test
        @DisplayName("Le cycle est répété sans coupure dans les 256 premières images (A12 à la masse)")
        void repetitionSansCoupure() {
            HardwareAdaptedOutput out = encoder.adapt(logical(DEBUT_TEXTE));
            int cycle = out.cycleImages();
            int repeats = 256 / cycle;   // 7 cycles de 36 images = 252 images ; puis 4 images vides
            assertEquals(repeats, out.repetitions());
            for (int image = cycle; image < repeats * cycle; image++) {
                assertEquals(hex(out.memory(0), image % cycle), hex(out.memory(0), image), "image " + image);
                assertEquals(hex(out.memory(1), image % cycle), hex(out.memory(1), image), "image " + image);
            }
            for (int image = repeats * cycle; image < 256; image++) {
                assertEquals("00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00", hex(out.memory(0), image));
            }
        }

        @Test
        @DisplayName("Les 4 096 derniers octets recopient les 4 096 premiers (montage avec ou sans A12)")
        void deuxiemeMoitie() {
            HardwareAdaptedOutput out = encoder.adapt(logical(DEBUT_TEXTE));
            assertArrayEquals(Arrays.copyOfRange(out.memory(0), 0, 4096), Arrays.copyOfRange(out.memory(0), 4096, 8192));
            assertArrayEquals(Arrays.copyOfRange(out.memory(1), 0, 4096), Arrays.copyOfRange(out.memory(1), 4096, 8192));
        }

        @Test
        @DisplayName("Avance d'une colonne par image : l'image f+1 est l'image f décalée d'une colonne vers la gauche")
        void avanceDUneColonne() {
            HardwareAdaptedOutput out = encoder.adapt(logical(DEBUT_TEXTE));
            for (int f = 0; f < out.cycleImages() - 1; f++) {
                for (int row = 0; row < 16; row++) {
                    for (int col = 1; col < 16; col++) {
                        assertEquals(isOn(out, f, row, col), isOn(out, f + 1, row, col - 1), "image " + f);
                    }
                }
            }
        }
    }

    @Nested
    @DisplayName("Limites du montage")
    class Limites {

        @Test
        @DisplayName("Plus de 16 lignes : refusé (le contrôle avec message est fait par ExportBinaryUseCase)")
        void tropHaut() {
            String[] lines = new String[17];
            Arrays.fill(lines, "1");
            assertThrows(IllegalArgumentException.class, () -> encoder.adapt(logical(lines)));
        }

        @Test
        @DisplayName("Plus de 240 colonnes : refusé (un cycle ne tiendrait pas dans 256 images)")
        void tropLong() {
            assertThrows(IllegalArgumentException.class, () -> encoder.adapt(logical("1".repeat(241))));
        }

        @Test
        @DisplayName("240 colonnes : accepté, un seul cycle de 256 images")
        void longueurMaximale() {
            HardwareAdaptedOutput out = encoder.adapt(logical("1".repeat(240)));
            assertEquals(256, out.cycleImages());
            assertEquals(1, out.repetitions());
        }

        @Test
        @DisplayName("Le profil (C13) décrit le schéma de l'équipe")
        void profil() {
            HardwareProfile p = encoder.profile();
            assertEquals(16, p.panelRows());
            assertEquals(16, p.panelColumns());
            assertEquals(240, p.maxColumns());
            assertEquals(256, p.imagesRead());
            assertEquals(16, p.bytesPerImage());
            assertEquals(8192, p.bytesPerMemory());
            assertEquals(java.util.List.of(new HardwareMemory("U4", "C1-C8", "EPROM U4"),
                    new HardwareMemory("U5", "C9-C16", "EPROM U5")), p.memories());
            assertEquals("C1 et C9, L1-L8", p.ledsByAddress().getFirst());
            assertEquals("C8 et C16, L9-L16", p.ledsByAddress().getLast());
        }
    }
}
