package com.ledmatrix.application.validation;

import com.ledmatrix.domain.BinaryRepresentation;
import com.ledmatrix.domain.MatrixConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Contrôle « Intégrité binaire » du SDD § 8 : bytesPerRow, totalBytes, bits de remplissage nuls (R-11). */
class BinaryIntegrityValidatorTest {

    private final BinaryIntegrityValidator validator = new BinaryIntegrityValidator();

    private static BinaryRepresentation bin(int rows, int columns, int bytesPerRow, int... bytes) {
        byte[] payload = new byte[bytes.length];
        for (int i = 0; i < bytes.length; i++) {
            payload[i] = (byte) bytes[i];
        }
        return new BinaryRepresentation(payload, rows, columns, bytesPerRow);
    }

    @Test
    @DisplayName("Le vecteur 3 x 5 du SDD (C8 60 B8) est accepté")
    void vecteurSddAccepte() {
        assertTrue(validator.validate(bin(3, 5, 1, 0xC8, 0x60, 0xB8)).isValid());
    }

    @Test
    @DisplayName("Le vecteur 1 x 10 du SDD (AA C0) est accepté")
    void vecteurSdd1x10Accepte() {
        assertTrue(validator.validate(bin(1, 10, 2, 0xAA, 0xC0)).isValid());
    }

    @Test
    @DisplayName("Largeur multiple de 8 : aucun bit de remplissage, FF accepté")
    void sansRemplissage() {
        assertTrue(validator.validate(bin(1, 8, 1, 0xFF)).isValid());
    }

    @Test
    @DisplayName("TC-30 : nombre d'octets faux → ENGINE_RESULT_INCONSISTENT, avec attendu et obtenu")
    void mauvaiseTaille() {
        ValidationResult<BinaryRepresentation> r = validator.validate(bin(3, 5, 1, 0xC8, 0x60));
        assertEquals(ErrorCode.ENGINE_RESULT_INCONSISTENT, r.errors().get(0).code());
        assertEquals(3, r.errors().get(0).detail("expected"));
        assertEquals(2, r.errors().get(0).detail("actual"));
    }

    @Test
    @DisplayName("bytesPerRow différent de ceil(columns / 8) → ENGINE_RESULT_INCONSISTENT")
    void mauvaisBytesPerRow() {
        assertEquals(ErrorCode.ENGINE_RESULT_INCONSISTENT,
                validator.validate(bin(1, 10, 1, 0xAA)).errors().get(0).code());
    }

    @Test
    @DisplayName("TC-38 : un bit de remplissage à 1 → PADDING_BITS_NOT_ZERO, avec la ligne fautive")
    void bitDeRemplissageA1() {
        // 3 x 5 : les 3 derniers bits de chaque octet doivent être nuls ; 0x61 a le bit 0 à 1 (ligne 1).
        ValidationResult<BinaryRepresentation> r = validator.validate(bin(3, 5, 1, 0xC8, 0x61, 0xB8));
        assertEquals(ErrorCode.PADDING_BITS_NOT_ZERO, r.errors().get(0).code());
        assertEquals(1, r.errors().get(0).detail("row"));
    }

    @Test
    @DisplayName("TC-38 : seul le DERNIER octet de chaque ligne porte le remplissage (1 x 10 : AA FF refusé, FF C0 accepté)")
    void seulLeDernierOctetCompte() {
        assertFalse(validator.validate(bin(1, 10, 2, 0xAA, 0xFF)).isValid());
        assertTrue(validator.validate(bin(1, 10, 2, 0xFF, 0xC0)).isValid());
    }

    @Test
    @DisplayName("Dimensions différentes de celles du motif → ENGINE_RESULT_INCONSISTENT")
    void dimensionsDifferentesDuMotif() {
        ValidationResult<BinaryRepresentation> r =
                validator.validate(bin(3, 5, 1, 0xC8, 0x60, 0xB8), new MatrixConfiguration(3, 6));
        assertEquals(ErrorCode.ENGINE_RESULT_INCONSISTENT, r.errors().get(0).code());
    }

    @Test
    @DisplayName("Dimensions nulles ou négatives → ENGINE_RESULT_INCONSISTENT (pas d'exception)")
    void dimensionsAberrantes() {
        assertEquals(ErrorCode.ENGINE_RESULT_INCONSISTENT,
                validator.validate(bin(0, 5, 1)).errors().get(0).code());
    }
}
