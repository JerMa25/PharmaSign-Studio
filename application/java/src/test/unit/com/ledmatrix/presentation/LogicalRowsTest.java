package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ledmatrix.domain.BinaryRepresentation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Vue binaire CMP-07 : motif de référence 3 × 5 du SDD et maquette SCR-06 (« OK », 8 × 11). */
class LogicalRowsTest {

    @Test
    @DisplayName("Motif 3 × 5 du SDD : C8 60 B8, remplissage entre parenthèses")
    void motifDeReference() {
        var rows = LogicalRows.of(new BinaryRepresentation(new byte[] {(byte) 0xC8, 0x60, (byte) 0xB8}, 3, 5, 1));
        assertEquals(3, rows.size());
        assertEquals(new LogicalRows.Row(1, "1100 1", "(000)", "0xC8"), rows.get(0));
        assertEquals(new LogicalRows.Row(3, "1011 1", "(000)", "0xB8"), rows.get(2));
    }

    @Test
    @DisplayName("11 colonnes : deux octets par ligne (maquette SCR-06, ligne 1 de « OK »)")
    void deuxOctets() {
        var rows = LogicalRows.of(new BinaryRepresentation(new byte[] {0x72, 0x20}, 1, 11, 2));
        assertEquals(new LogicalRows.Row(1, "0111 0010 001", "(00000)", "0x72 0x20"), rows.getFirst());
    }

    @Test
    @DisplayName("8 colonnes : aucun bit de remplissage")
    void sansRemplissage() {
        var rows = LogicalRows.of(new BinaryRepresentation(new byte[] {0x18}, 1, 8, 1));
        assertEquals(new LogicalRows.Row(1, "0001 1000", "", "0x18"), rows.getFirst());
    }
}
