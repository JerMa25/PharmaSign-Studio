// Domaine écrit par le membre 4 (15 déc. 2026), conforme au SDD Draft 0.1.
package com.ledmatrix.domain;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le moteur binaire provisoire. Les 14 vecteurs de référence (TC-28) sont testés dans
 * Ca03ReferenceVectorsTest ; ici, seulement les cas limites que les vecteurs ne couvrent pas.
 */
class LogicalBinaryEncoderImplTest {

    private final LogicalBinaryEncoder encoder = new LogicalBinaryEncoderImpl();

    private static Pattern pattern(String... rows) {
        Pattern p = new Pattern(UUID.randomUUID(), "test", PatternOrigin.GRAPHICAL,
                new MatrixConfiguration(rows.length, rows[0].length()), null);
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                if (rows[r].charAt(c) == '1') {
                    p.setCellState(r, c, CellState.ON);
                }
            }
        }
        return p;
    }

    @Test
    @DisplayName("Vecteur du SDD : 3 × 5 « 11001/01100/10111 » → C8 60 B8")
    void vecteurSdd() {
        BinaryRepresentation bin = encoder.encode(pattern("11001", "01100", "10111"));
        assertEquals("C8 60 B8", bin.toHexString());
        assertEquals(3, bin.rows());
        assertEquals(5, bin.columns());
        assertEquals(1, bin.bytesPerRow());
    }

    @Test
    @DisplayName("Une seule cellule allumée → 0x80 (bit de poids fort en premier)")
    void uneCellule() {
        assertArrayEquals(new byte[] {(byte) 0x80}, encoder.encode(pattern("1")).payload());
    }

    @Test
    @DisplayName("9 colonnes → 2 octets par ligne, la 9e cellule est le bit 7 du 2e octet")
    void neufColonnes() {
        BinaryRepresentation bin = encoder.encode(pattern("000000001"));
        assertEquals(2, bin.bytesPerRow());
        assertEquals("00 80", bin.toHexString());
    }

    @Test
    @DisplayName("Matrice maximale 64 × 256 tout allumée → 2048 octets FF")
    void matriceMaximale() {
        Pattern p = pattern("0".repeat(256));
        Pattern big = new Pattern(UUID.randomUUID(), "max", PatternOrigin.GRAPHICAL, new MatrixConfiguration(64, 256), null);
        for (int r = 0; r < 64; r++) {
            for (int c = 0; c < 256; c++) {
                big.setCellState(r, c, CellState.ON);
            }
        }
        byte[] payload = encoder.encode(big).payload();
        assertEquals(64 * 32, payload.length);
        for (byte b : payload) {
            assertEquals((byte) 0xFF, b);
        }
        assertEquals(32, encoder.encode(p).byteCount());
    }

    @Test
    @DisplayName("Motif absent → refus")
    void motifNull() {
        assertThrows(NullPointerException.class, () -> encoder.encode(null));
    }
}
