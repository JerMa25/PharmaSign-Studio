package com.ledmatrix.presentation;

import com.ledmatrix.domain.BinaryRepresentation;
import java.util.ArrayList;
import java.util.List;

/**
 * Texte de la vue binaire (CMP-07, maquettes SCR-03 et SCR-07) : une ligne par ligne du motif, avec ses
 * bits groupés par 4, les bits de remplissage entre parenthèses et les octets en hexadécimal.
 * Ce sont les octets LOGIQUES du SDD (bit de poids fort à gauche), lus tels quels dans BinaryRepresentation.
 */
final class LogicalRows {

    /** @param padding « (00000) » ou vide : ces bits ne correspondent à aucune LED */
    record Row(int line, String bits, String padding, String hex) {
    }

    private LogicalRows() {
    }

    static List<Row> of(BinaryRepresentation binary) {
        byte[] payload = binary.payload();
        int width = binary.bytesPerRow();
        List<Row> rows = new ArrayList<>(binary.rows());
        for (int r = 0; r < binary.rows(); r++) {
            StringBuilder bits = new StringBuilder(), padding = new StringBuilder(), hex = new StringBuilder();
            for (int c = 0; c < width * 8; c++) {
                char bit = (payload[r * width + c / 8] & (0x80 >>> (c % 8))) != 0 ? '1' : '0';
                if (c >= binary.columns()) {
                    padding.append(bit);
                    continue;
                }
                if (c > 0 && c % 4 == 0) {
                    bits.append(' ');
                }
                bits.append(bit);
            }
            for (int b = 0; b < width; b++) {
                hex.append(b == 0 ? "" : " ").append(String.format("0x%02X", payload[r * width + b] & 0xFF));
            }
            rows.add(new Row(r + 1, bits.toString(), padding.isEmpty() ? "" : "(" + padding + ")", hex.toString()));
        }
        return rows;
    }
}
