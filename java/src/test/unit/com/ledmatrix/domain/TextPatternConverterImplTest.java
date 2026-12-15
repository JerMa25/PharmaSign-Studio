package com.ledmatrix.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Conversion texte → motif (C06). Règles : police 5 × 7, une colonne vide entre deux caractères,
 * centrage vertical, alignement à gauche (UXD D-09) ; texte plus large que la matrice → bande
 * aux dimensions du texte (UXD D-02, R-01 tranché le 15 déc.) ; caractère absent → espace (D-10, MSG-03).
 */
class TextPatternConverterImplTest {

    /** Petit catalogue de test : « I » = colonne centrale pleine, « L », et l'espace. */
    private static final class FakeGlyphs implements GlyphCatalogPort {
        private final Map<Integer, Glyph> glyphs = new HashMap<>();

        FakeGlyphs() {
            put('I', "00100", "00100", "00100", "00100", "00100", "00100", "00100");
            put('L', "10000", "10000", "10000", "10000", "10000", "10000", "11111");
            put(' ', "00000", "00000", "00000", "00000", "00000", "00000", "00000");
        }

        private void put(int cp, String... rows) {
            boolean[][] px = new boolean[rows.length][rows[0].length()];
            for (int y = 0; y < rows.length; y++) {
                for (int x = 0; x < rows[y].length(); x++) {
                    px[y][x] = rows[y].charAt(x) == '1';
                }
            }
            glyphs.put(cp, new Glyph(cp, new GlyphBitmap(rows[0].length(), rows.length, px)));
        }

        @Override
        public Optional<Glyph> findGlyph(int codePoint) {
            return Optional.ofNullable(glyphs.get(codePoint));
        }
    }

    private final TextPatternConverter converter = new TextPatternConverterImpl(new FakeGlyphs());

    private static String rows(Pattern p) {
        StringBuilder s = new StringBuilder();
        MatrixConfiguration c = p.matrixConfiguration();
        for (int r = 0; r < c.rows(); r++) {
            if (r > 0) {
                s.append('/');
            }
            for (int col = 0; col < c.columns(); col++) {
                s.append(p.cellAt(r, col).isOn() ? '1' : '0');
            }
        }
        return s.toString();
    }

    @Test
    @DisplayName("« IL » dans 8 × 12 : à gauche, 1 colonne vide entre les lettres, la 8e ligne libre")
    void deuxLettres() {
        Pattern p = converter.convert(new TextInput("IL"), new MatrixConfiguration(8, 12));
        assertEquals(new MatrixConfiguration(8, 12), p.matrixConfiguration());
        String expected = String.join("/",
                "001000100000", "001000100000", "001000100000", "001000100000",
                "001000100000", "001000100000", "001000111110", "000000000000");
        assertEquals(expected, rows(p));
    }

    @Test
    @DisplayName("Origine TEXT, texte source conservé (pour le .ledproj)")
    void origine() {
        Pattern p = converter.convert(new TextInput("IL"), new MatrixConfiguration(8, 12));
        assertEquals(PatternOrigin.TEXT, p.origin());
        assertEquals("IL", p.sourceText());
        assertEquals("IL", p.name());
    }

    @Test
    @DisplayName("Centrage vertical : 7 lignes de texte dans 10 lignes → 1 ligne libre au-dessus, 2 au-dessous")
    void centrageVertical() {
        Pattern p = converter.convert(new TextInput("L"), new MatrixConfiguration(10, 5));
        assertEquals(String.join("/", "00000", "10000", "10000", "10000", "10000", "10000", "10000", "11111",
                "00000", "00000"), rows(p));
    }

    @Test
    @DisplayName("Texte plus large que la matrice : le motif devient une bande de la largeur du texte (D-02)")
    void bande() {
        Pattern p = converter.convert(new TextInput("ILIL"), new MatrixConfiguration(8, 8));
        assertEquals(new MatrixConfiguration(8, 23), p.matrixConfiguration());   // 4 × 5 + 3
        assertEquals(true, p.isDimensionallyValid());
    }

    @Test
    @DisplayName("Caractère absent de la police : remplacé par un espace (D-10)")
    void caractereInconnu() {
        Pattern withUnknown = converter.convert(new TextInput("I?L"), new MatrixConfiguration(8, 17));
        Pattern withSpace = converter.convert(new TextInput("I L"), new MatrixConfiguration(8, 17));
        assertEquals(rows(withSpace), rows(withUnknown));
    }

    @Test
    @DisplayName("Matrice trop basse (moins de 7 lignes) ou texte vide : refus")
    void refus() {
        assertThrows(IllegalArgumentException.class, () -> converter.convert(new TextInput("I"), new MatrixConfiguration(6, 8)));
        assertThrows(IllegalArgumentException.class, () -> converter.convert(new TextInput(""), new MatrixConfiguration(8, 8)));
    }
}
