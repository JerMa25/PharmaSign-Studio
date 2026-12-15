package com.ledmatrix.application.validation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/** Cas TC-01 à TC-04 du plan de tests (bornes provisoires D-08 : 1-64 x 1-256). */
class DimensionValidatorTest {

    private final DimensionValidator validator = new DimensionValidator(MatrixLimits.PROVISIONAL);

    @Test
    @DisplayName("TC-01 : 8 x 8 est accepté")
    void reference8x8() {
        ValidationResult<Dimensions> r = validator.validate("8", "8");
        assertTrue(r.isValid());
        assertEquals(new Dimensions(8, 8), r.value());
    }

    @ParameterizedTest(name = "TC-01 : {0} x {1} accepté")
    @CsvSource({"1,1", "64,256", "' 16 ',' 32 '", "+8,8"})
    void valeursValidesEtBornes(String rows, String columns) {
        assertTrue(validator.validate(rows, columns).isValid());
    }

    @ParameterizedTest(name = "TC-02 : {0} x {1} hors bornes")
    @CsvSource({"0,8", "65,8", "8,0", "8,257", "-1,8", "99999999999999999999,8"})
    void horsBornes(String rows, String columns) {
        ValidationResult<Dimensions> r = validator.validate(rows, columns);
        assertFalse(r.isValid());
        assertEquals(ErrorCode.DIMENSION_OUT_OF_RANGE, r.errors().get(0).code());
        assertNull(r.value());
    }

    @Test
    @DisplayName("TC-02 : l'erreur donne min et max, pour MSG-01")
    void minEtMaxFournis() {
        OperationError e = validator.validate("65", "8").errors().get(0);
        assertEquals("rows", e.detail("field"));
        assertEquals(1, e.detail("min"));
        assertEquals(64, e.detail("max"));
    }

    @ParameterizedTest(name = "TC-03 : champ vide [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void champVide(String rows) {
        assertEquals(ErrorCode.EMPTY_FIELD, validator.validate(rows, "8").errors().get(0).code());
    }

    @ParameterizedTest(name = "TC-04 : [{0}] n'est pas un entier")
    @ValueSource(strings = {"8.5", "8,5", "abc", "8 8", "0x10", "٣", "1e3"})
    void pasUnEntier(String rows) {
        assertEquals(ErrorCode.NOT_AN_INTEGER, validator.validate(rows, "8").errors().get(0).code());
    }

    @Test
    @DisplayName("Les deux champs faux donnent deux erreurs, dans l'ordre lignes puis colonnes")
    void deuxErreursDUnCoup() {
        ValidationResult<Dimensions> r = validator.validate("", "300");
        assertEquals(2, r.errors().size());
        assertEquals("rows", r.errors().get(0).detail("field"));
        assertEquals("columns", r.errors().get(1).detail("field"));
    }

    @Test
    @DisplayName("orThrow lève la première erreur dans une OperationException")
    void orThrow() {
        OperationException ex = assertThrows(OperationException.class, () -> validator.validate(0, 8).orThrow());
        assertEquals(ErrorCode.DIMENSION_OUT_OF_RANGE, ex.code());
    }

    @Test
    @DisplayName("Des bornes incohérentes sont refusées dès la construction")
    void bornesIncoherentes() {
        assertThrows(IllegalArgumentException.class, () -> new MatrixLimits(10, 5, 1, 8));
    }
}
