package com.ledmatrix.application.validation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Cas TC-09, TC-11, TC-12, TC-13 du plan de tests. */
class TextInputValidatorTest {

    /** Faux catalogue de glyphes : seulement l'ASCII imprimable et le « é ». */
    private final TextInputValidator validator =
            new TextInputValidator(cp -> (cp >= 32 && cp <= 126) || cp == 'é');

    @Test
    @DisplayName("Texte simple : valide, sans avertissement")
    void texteSimple() {
        ValidationResult<String> r = validator.validate("OK");
        assertTrue(r.isValid());
        assertEquals("OK", r.value());
        assertTrue(r.warnings().isEmpty());
    }

    @Test
    @DisplayName("TC-09 : texte vide ou null refusé (MSG-04)")
    void texteVide() {
        assertEquals(ErrorCode.TEXT_EMPTY, validator.validate("").errors().get(0).code());
        assertEquals(ErrorCode.TEXT_EMPTY, validator.validate(null).errors().get(0).code());
    }

    @Test
    @DisplayName("TC-11 : un caractère inconnu donne un avertissement, pas une erreur")
    void caractereInconnu() {
        ValidationResult<String> r = validator.validate("AñB");
        assertTrue(r.isValid());
        assertEquals(1, r.warnings().size());
        assertEquals(1, r.warnings().get(0).detail("position"));
        assertEquals("ñ", r.warnings().get(0).detail("character"));
    }

    @Test
    @DisplayName("TC-12 : un emoji compte pour UN caractère (code point)")
    void emojiUnSeulCaractere() {
        ValidationResult<String> r = validator.validate("A😀B\n");
        List<Object> positions = r.warnings().stream().map(w -> w.detail("position")).toList();
        assertEquals(List.of(1, 3), positions);     // 😀 en position 1, \n en position 3
        assertEquals("😀", r.warnings().get(0).detail("character"));
    }

    @Test
    @DisplayName("TC-13 : « é » tapé en deux morceaux est recollé (NFC)")
    void accentDecompose() {
        ValidationResult<String> r = validator.validate("é");
        assertTrue(r.warnings().isEmpty());
        assertEquals("é", r.value());
    }
}
