package com.ledmatrix.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ledmatrix.application.usecase.ConvertTextToPatternUseCase;
import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.MatrixLimits;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.TextInput;
import com.ledmatrix.domain.TextPatternConverterImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * TC-13 à TC-16 de bout en bout : vraie police 5 × 7, vrai convertisseur, cas d'utilisation.
 * Répond aussi aux maquettes de Tasse (police « 5 × 3 », « € » refusé, « BONJOUR = 28 colonnes ») :
 * avec la police de l'UXD (D-09, D-10), les résultats sont ceux ci-dessous.
 */
class TextConversionWithFontTest {

    private final ResourceGlyphCatalog font = new ResourceGlyphCatalog();
    private final ConvertTextToPatternUseCase useCase =
            new ConvertTextToPatternUseCase(new TextPatternConverterImpl(font), font, MatrixLimits.PROVISIONAL);

    private static int lit(Pattern p) {
        int n = 0;
        for (int r = 0; r < p.matrixConfiguration().rows(); r++) {
            for (int c = 0; c < p.matrixConfiguration().columns(); c++) {
                n += p.cellAt(r, c).isOn() ? 1 : 0;
            }
        }
        return n;
    }

    @Test
    @DisplayName("« OK » dans 8 × 8 : 11 colonnes nécessaires → bande 8 × 11 (D-02)")
    void ok() {
        Pattern p = useCase.execute(new TextInput("OK"), new MatrixConfiguration(8, 8));
        assertEquals(new MatrixConfiguration(8, 11), p.matrixConfiguration());
    }

    @Test
    @DisplayName("« BONJOUR » : 7 × 5 + 6 = 41 colonnes (et non 28 comme sur la maquette 5 × 3)")
    void bonjour() {
        assertEquals(new MatrixConfiguration(8, 41), useCase.execute(new TextInput("BONJOUR"), new MatrixConfiguration(8, 8)).matrixConfiguration());
    }

    @Test
    @DisplayName("« PRIX € » : le € est dans la police (D-10) → aucun avertissement")
    void euro() {
        assertTrue(useCase.warnings(new TextInput("PRIX €")).isEmpty());
        assertTrue(lit(useCase.execute(new TextInput("€"), new MatrixConfiguration(8, 8))) > 0);
    }

    @Test
    @DisplayName("Un caractère hors police (« ☺ ») : avertissement MSG-03, et converti en espace")
    void horsPolice() {
        assertEquals(ErrorCode.UNSUPPORTED_CHARACTER, useCase.warnings(new TextInput("A☺")).getFirst().code());
        Pattern withUnknown = useCase.execute(new TextInput("A☺"), new MatrixConfiguration(8, 11));
        Pattern withSpace = useCase.execute(new TextInput("A "), new MatrixConfiguration(8, 11));
        assertEquals(lit(withSpace), lit(withUnknown));
    }

    @Test
    @DisplayName("Chacun des 133 caractères de la police se convertit dans une matrice 8 × 8")
    void touteLaPolice() {
        for (int cp = 0; cp < 0x10000; cp++) {
            if (font.findGlyph(cp).isPresent()) {
                Pattern p = useCase.execute(new TextInput(Character.toString(cp)), new MatrixConfiguration(8, 8));
                assertEquals(new MatrixConfiguration(8, 8), p.matrixConfiguration(), "U+" + Integer.toHexString(cp));
            }
        }
    }

    @Test
    @DisplayName("42 caractères = 251 colonnes : accepté ; 43 = 257 colonnes → TEXT_TOO_WIDE (MSG-14, D-08)")
    void limite() {
        assertEquals(251, useCase.execute(new TextInput("A".repeat(42)), new MatrixConfiguration(8, 8)).matrixConfiguration().columns());
        OperationException e = assertThrows(OperationException.class,
                () -> useCase.execute(new TextInput("A".repeat(43)), new MatrixConfiguration(8, 8)));
        assertEquals(ErrorCode.TEXT_TOO_WIDE, e.error().code());
    }

    private static boolean rowEmpty(Pattern p, int r) {
        for (int c = 0; c < p.matrixConfiguration().columns(); c++) {
            if (p.cellAt(r, c).isOn()) {
                return false;
            }
        }
        return true;
    }

    private static boolean columnEmpty(Pattern p, int c) {
        for (int r = 0; r < p.matrixConfiguration().rows(); r++) {
            if (p.cellAt(r, c).isOn()) {
                return false;
            }
        }
        return true;
    }

    @Test
    @DisplayName("TC-06 : « A » sur 8 × 8 → glyphe en lignes 0 à 6, ligne 7 vide")
    void tc06() {
        Pattern p = useCase.execute(new TextInput("A"), new MatrixConfiguration(8, 8));
        assertTrue(rowEmpty(p, 7));
        assertTrue(!rowEmpty(p, 0) && !rowEmpty(p, 6));
    }

    @Test
    @DisplayName("TC-07 : « OK » → une colonne vide (la 6e) entre O et K")
    void tc07() {
        Pattern p = useCase.execute(new TextInput("OK"), new MatrixConfiguration(8, 11));
        assertTrue(columnEmpty(p, 5));
        assertTrue(!columnEmpty(p, 4) && !columnEmpty(p, 6));
    }

    @Test
    @DisplayName("TC-08 : « I » sur 16 lignes → 4 lignes vides au-dessus, 5 en dessous (centrage D-09)")
    void tc08() {
        Pattern p = useCase.execute(new TextInput("I"), new MatrixConfiguration(16, 8));
        for (int r = 0; r < 16; r++) {
            assertEquals(r < 4 || r >= 11, rowEmpty(p, r), "ligne " + r);
        }
    }
}
