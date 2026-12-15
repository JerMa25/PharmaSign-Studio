package com.ledmatrix.application.usecase;

import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.MatrixLimits;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.Glyph;
import com.ledmatrix.domain.GlyphBitmap;
import com.ledmatrix.domain.GlyphCatalogPort;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternOrigin;
import com.ledmatrix.domain.TextInput;
import com.ledmatrix.domain.TextPatternConverter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * OS-03 / FR-11 à FR-14 : ConvertTextToPatternUseCase avec un FAUX convertisseur et un FAUX catalogue.
 * Ici on teste les contrôles AVANT conversion (TC-09, TC-10, TC-11, TC-12, TC-13, MSG-14),
 * pas le dessin du texte, qui est le travail du convertisseur (étape 6, R-02).
 */
class ConvertTextToPatternUseCaseTest {

    /** Faux catalogue : seules les lettres A à Z et l'espace existent. */
    private static final GlyphCatalogPort FAKE_GLYPHS = cp -> (cp == ' ' || (cp >= 'A' && cp <= 'Z'))
            ? Optional.of(new Glyph(cp, new GlyphBitmap(5, 7, new boolean[7][5])))
            : Optional.empty();

    /** Faux convertisseur : il note le texte reçu et renvoie un motif TEXT vide de la taille de la matrice. */
    private static final class FakeConverter implements TextPatternConverter {
        final List<String> received = new ArrayList<>();

        @Override
        public Pattern convert(TextInput input, MatrixConfiguration config) {
            received.add(input.content());
            return new Pattern(UUID.randomUUID(), input.content(), PatternOrigin.TEXT, config, input.content());
        }
    }

    private final FakeConverter converter = new FakeConverter();
    private final ConvertTextToPatternUseCase useCase =
            new ConvertTextToPatternUseCase(converter, FAKE_GLYPHS, MatrixLimits.PROVISIONAL);
    private static final MatrixConfiguration M8x64 = new MatrixConfiguration(8, 64);

    @Test
    @DisplayName("Nominal : le texte est transmis au convertisseur, son motif est renvoyé")
    void nominal() {
        Pattern p = useCase.execute(new TextInput("OK"), M8x64);
        assertEquals(List.of("OK"), converter.received);
        assertEquals(PatternOrigin.TEXT, p.origin());
    }

    @Test
    @DisplayName("TC-09 / MSG-04 : texte vide → TEXT_EMPTY, convertisseur jamais appelé")
    void texteVide() {
        OperationException e = assertThrows(OperationException.class, () -> useCase.execute(new TextInput(""), M8x64));
        assertEquals(ErrorCode.TEXT_EMPTY, e.code());
        assertEquals(List.of(), converter.received);
    }

    @Test
    @DisplayName("TC-10 / MSG-13 : 6 lignes refusées (MATRIX_TOO_SHORT, required = 7), 7 lignes acceptées")
    void matriceTropBasse() {
        OperationException e = assertThrows(OperationException.class,
                () -> useCase.execute(new TextInput("A"), new MatrixConfiguration(6, 64)));
        assertEquals(ErrorCode.MATRIX_TOO_SHORT, e.code());
        assertEquals(7, e.error().detail("required"));
        useCase.execute(new TextInput("A"), new MatrixConfiguration(7, 64));
        assertEquals(List.of("A"), converter.received);
    }

    @Test
    @DisplayName("MSG-14 : 42 caractères (251 colonnes) acceptés, 43 (257 colonnes) refusés avec n et max")
    void texteTropLong() {
        useCase.execute(new TextInput("A".repeat(42)), M8x64);
        OperationException e = assertThrows(OperationException.class,
                () -> useCase.execute(new TextInput("A".repeat(43)), M8x64));
        assertEquals(ErrorCode.TEXT_TOO_WIDE, e.code());
        assertEquals(257, e.error().detail("n"));
        assertEquals(256, e.error().detail("max"));
        assertEquals(1, converter.received.size());
    }

    @Test
    @DisplayName("UXD tableau 16 : l'ordre des contrôles est texte vide, puis hauteur, puis largeur")
    void ordreDesControles() {
        MatrixConfiguration tooShort = new MatrixConfiguration(6, 8);
        assertEquals(ErrorCode.TEXT_EMPTY,
                assertThrows(OperationException.class, () -> useCase.execute(new TextInput(""), tooShort)).code());
        assertEquals(ErrorCode.MATRIX_TOO_SHORT,
                assertThrows(OperationException.class, () -> useCase.execute(new TextInput("A".repeat(50)), tooShort)).code());
    }

    @Test
    @DisplayName("TC-11 / MSG-03 : un caractère inconnu n'empêche pas la conversion, il est signalé par warnings()")
    void caractereInconnuSignale() {
        useCase.execute(new TextInput("AñB"), M8x64);
        List<OperationError> warnings = useCase.warnings(new TextInput("AñB"));
        assertEquals(1, warnings.size());
        assertEquals(ErrorCode.UNSUPPORTED_CHARACTER, warnings.get(0).code());
        assertEquals(1, warnings.get(0).detail("position"));
    }

    @Test
    @DisplayName("TC-12 : un emoji compte pour UN caractère (une seule position signalée)")
    void emojiUnSeulCaractere() {
        List<OperationError> warnings = useCase.warnings(new TextInput("A😀B"));
        assertEquals(1, warnings.size());
        assertEquals(1, warnings.get(0).detail("position"));
    }

    @Test
    @DisplayName("TC-13 : « é » tapé en deux morceaux (e + accent) arrive au convertisseur en un seul caractère")
    void accentNormalise() {
        useCase.execute(new TextInput("é"), M8x64);
        assertEquals(List.of("é"), converter.received);
    }

    @Test
    @DisplayName("Le convertisseur renvoie null → INVALID_PATTERN (pas de NullPointerException)")
    void convertisseurRenvoieNull() {
        ConvertTextToPatternUseCase broken =
                new ConvertTextToPatternUseCase((input, config) -> null, FAKE_GLYPHS, MatrixLimits.PROVISIONAL);
        assertEquals(ErrorCode.INVALID_PATTERN,
                assertThrows(OperationException.class, () -> broken.execute(new TextInput("A"), M8x64)).code());
    }

    @Test
    @DisplayName("Paramètres absents : NullPointerException")
    void parametresNull() {
        assertThrows(NullPointerException.class, () -> useCase.execute(null, M8x64));
        assertThrows(NullPointerException.class, () -> useCase.execute(new TextInput("A"), null));
    }
}
