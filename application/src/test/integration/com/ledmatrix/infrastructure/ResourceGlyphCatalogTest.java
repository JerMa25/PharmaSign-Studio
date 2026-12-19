package com.ledmatrix.infrastructure;

import com.ledmatrix.application.validation.TextInputValidator;
import com.ledmatrix.domain.Glyph;
import com.ledmatrix.domain.GlyphBitmap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TC-17 : contrôle de la police embarquée (D-09, D-10, SDD GlyphBitmap).
 * Test d'intégration (SDD § 7.2) : il lit la vraie ressource glyphs/font-5x7.json.
 */
class ResourceGlyphCatalogTest {

    private static final String ACCENTS = "àâäçéèêëîïôöùûüÿœæ";

    private final ResourceGlyphCatalog catalog = new ResourceGlyphCatalog();

    private static List<Integer> expectedCodePoints() {
        List<Integer> expected = new ArrayList<>();
        for (int c = 32; c <= 126; c++) {
            expected.add(c);                                         // 95 ASCII imprimables
        }
        (ACCENTS + ACCENTS.toUpperCase() + "€°").codePoints().forEach(expected::add);   // 36 + 2
        return expected;
    }

    @Test
    @DisplayName("TC-17 : les 95 caractères ASCII imprimables (32 à 126) sont présents")
    void asciiComplet() {
        List<String> missing = new ArrayList<>();
        for (int c = 32; c <= 126; c++) {
            if (catalog.findGlyph(c).isEmpty()) {
                missing.add(Character.toString(c));
            }
        }
        assertEquals(List.of(), missing);
    }

    @Test
    @DisplayName("TC-17 : les 36 lettres accentuées, € et ° sont présents")
    void accentsEtSymboles() {
        (ACCENTS + ACCENTS.toUpperCase() + "€°").codePoints().forEach(cp ->
                assertTrue(catalog.findGlyph(cp).isPresent(), Character.toString(cp)));
    }

    @Test
    @DisplayName("TC-17 : la police contient exactement 133 glyphes (95 + 36 + 2)")
    void nombreTotal() {
        assertEquals(133, expectedCodePoints().size());
        assertEquals(133, catalog.size());
    }

    @Test
    @DisplayName("TC-17 : chaque glyphe fait 5 x 7 et porte son propre code point")
    void dimensionsConformes() {
        for (int cp : expectedCodePoints()) {
            Glyph g = catalog.findGlyph(cp).orElseThrow();
            assertEquals(cp, g.codePoint());
            assertTrue(g.hasBitmap());
            assertEquals(5, g.bitmap().width(), Character.toString(cp));
            assertEquals(7, g.bitmap().height(), Character.toString(cp));
        }
    }

    @Test
    @DisplayName("TC-17 : l'espace est vide, tous les autres glyphes allument au moins une LED")
    void espaceVideLesAutresNon() {
        assertEquals(0, litPixels(catalog.findGlyph(' ').orElseThrow().bitmap()));
        for (int cp : expectedCodePoints()) {
            if (cp != ' ') {
                assertTrue(litPixels(catalog.findGlyph(cp).orElseThrow().bitmap()) > 0, Character.toString(cp));
            }
        }
    }

    @Test
    @DisplayName("TC-17 : deux caractères n'ont jamais le même dessin (AN-01)")
    void glyphesDistincts() {
        Map<String, String> seen = new HashMap<>();
        for (int cp : expectedCodePoints()) {
            String drawing = drawing(catalog.findGlyph(cp).orElseThrow().bitmap());
            String previous = seen.put(drawing, Character.toString(cp));
            assertNull(previous, Character.toString(cp) + " a le même dessin que " + previous);
        }
    }

    @Test
    @DisplayName("Le dessin du « A » est lu dans le bon sens (ligne 0 en haut, colonne 0 à gauche)")
    void orientationDuA() {
        assertEquals("""
                .###.
                #...#
                #...#
                #####
                #...#
                #...#
                #...#
                """, drawing(catalog.findGlyph('A').orElseThrow().bitmap()));
    }

    @Test
    @DisplayName("Un caractère absent de la police renvoie Optional.empty() (pas d'exception)")
    void caractereInconnu() {
        assertTrue(catalog.findGlyph('ñ').isEmpty());
        assertTrue(catalog.findGlyph("😀".codePointAt(0)).isEmpty());
        assertTrue(catalog.findGlyph('\n').isEmpty());
        assertTrue(catalog.findGlyph(-1).isEmpty());
    }

    @Test
    @DisplayName("Le catalogue alimente TextInputValidator (C12) : « AñB » signale ñ en position 1")
    void brancheSurLeValidateurDeTexte() {
        TextInputValidator validator = new TextInputValidator(cp -> catalog.findGlyph(cp).isPresent());
        var result = validator.validate("AñB");
        assertEquals(1, result.warnings().size());
        assertEquals(1, result.warnings().get(0).detail("position"));
    }

    @Test
    @DisplayName("Une ressource absente est une erreur de livraison : IllegalStateException")
    void ressourceAbsente() {
        assertThrows(IllegalStateException.class, () -> new ResourceGlyphCatalog("glyphs/inexistant.json"));
    }

    private static int litPixels(GlyphBitmap b) {
        int n = 0;
        for (int y = 0; y < b.height(); y++) {
            for (int x = 0; x < b.width(); x++) {
                n += b.isOn(x, y) ? 1 : 0;
            }
        }
        return n;
    }

    private static String drawing(GlyphBitmap b) {
        StringBuilder s = new StringBuilder();
        for (int y = 0; y < b.height(); y++) {
            for (int x = 0; x < b.width(); x++) {
                s.append(b.isOn(x, y) ? '#' : '.');
            }
            s.append('\n');
        }
        return s.toString();
    }
}
