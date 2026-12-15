// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
package com.ledmatrix.domain;

import java.util.Objects;

/**
 * Moteur binaire (SDD § 5.1) : ligne par ligne, de haut en bas ; dans une ligne, la 1re cellule
 * est le bit 7 (MSB-first) ; ceil(colonnes / 8) octets par ligne ; bits de remplissage à 0 ;
 * aucun en-tête. Déterministe, sans interface ni fichier ;
 * contrôlé par les 14 vecteurs de référence (TC-28).
 */
public final class LogicalBinaryEncoderImpl implements LogicalBinaryEncoder {

    @Override
    public BinaryRepresentation encode(Pattern pattern) {
        Objects.requireNonNull(pattern, "pattern");
        MatrixConfiguration config = pattern.matrixConfiguration();
        int rows = config.rows();
        int columns = config.columns();
        BinaryEncodingSpecification spec = BinaryEncodingSpecification.MVP;
        int bytesPerRow = spec.bytesPerRow(columns);
        byte[] payload = new byte[rows * bytesPerRow];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < columns; c++) {
                if (pattern.cellAt(r, c).isOn()) {
                    payload[r * bytesPerRow + c / 8] |= (byte) (0x80 >>> (c % 8));
                }
            }
        }
        return new BinaryRepresentation(payload, rows, columns, bytesPerRow, spec);
    }
}
