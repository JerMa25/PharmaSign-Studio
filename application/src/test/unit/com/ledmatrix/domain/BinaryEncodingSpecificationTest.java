package com.ledmatrix.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** La convention d'encodage du MVP (SDD § 5.2.2 B et F-1, « Domaine Binaire »). */
class BinaryEncodingSpecificationTest {

    @Test
    @DisplayName("Convention du MVP : haut en bas, gauche à droite, MSB-first, alignement à l'octet, remplissage 0")
    void conventionMvp() {
        BinaryEncodingSpecification spec = BinaryEncodingSpecification.MVP;
        assertEquals(RowOrder.TOP_TO_BOTTOM, spec.rowOrder());
        assertEquals(ColumnOrder.LEFT_TO_RIGHT, spec.columnOrder());
        assertEquals(BitOrder.MSB_FIRST, spec.bitOrder());
        assertEquals(RowAlignment.BYTE, spec.rowAlignment());
        assertEquals(0, spec.paddingBit());
    }

    @Test
    @DisplayName("isValidFor : vrai pour tout nombre de colonnes positif, faux sinon")
    void isValidFor() {
        assertTrue(BinaryEncodingSpecification.MVP.isValidFor(1));
        assertTrue(BinaryEncodingSpecification.MVP.isValidFor(256));
        assertFalse(BinaryEncodingSpecification.MVP.isValidFor(0));
        assertFalse(BinaryEncodingSpecification.MVP.isValidFor(-3));
    }

    @Test
    @DisplayName("Formule du SDD : bytesPerRow = ceil(colonnes / 8)")
    void octetsParLigne() {
        assertEquals(1, BinaryEncodingSpecification.MVP.bytesPerRow(1));
        assertEquals(1, BinaryEncodingSpecification.MVP.bytesPerRow(8));
        assertEquals(2, BinaryEncodingSpecification.MVP.bytesPerRow(9));
        assertEquals(32, BinaryEncodingSpecification.MVP.bytesPerRow(256));
        assertThrows(IllegalArgumentException.class, () -> BinaryEncodingSpecification.MVP.bytesPerRow(0));
    }

    @Test
    @DisplayName("Seul un bit de remplissage à 0 est admis")
    void remplissage() {
        assertThrows(IllegalArgumentException.class, () -> new BinaryEncodingSpecification(
                RowOrder.TOP_TO_BOTTOM, ColumnOrder.LEFT_TO_RIGHT, BitOrder.MSB_FIRST, RowAlignment.BYTE, 1));
    }

    @Test
    @DisplayName("Le moteur indique la convention utilisée dans sa BinaryRepresentation (lien « encoding » de F-1)")
    void lienEncoding() {
        Pattern p = new Pattern(UUID.randomUUID(), "p", PatternOrigin.GRAPHICAL, new MatrixConfiguration(1, 1), null);
        assertSame(BinaryEncodingSpecification.MVP, new LogicalBinaryEncoderImpl().encode(p).encoding());
    }
}
