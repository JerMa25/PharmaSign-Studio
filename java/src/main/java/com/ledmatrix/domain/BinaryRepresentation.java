// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
// Volontairement SANS contrôle dans le constructeur : c'est ExportBinaryUseCase qui vérifie (R-11).
package com.ledmatrix.domain;

import java.util.HexFormat;

/** Les octets produits par le moteur (F-1). */
public final class BinaryRepresentation {
    private final byte[] payload;
    private final int rows;
    private final int columns;
    private final int bytesPerRow;
    private final BinaryEncodingSpecification encoding;

    /** Octets encodés selon la convention du MVP. */
    public BinaryRepresentation(byte[] payload, int rows, int columns, int bytesPerRow) {
        this(payload, rows, columns, bytesPerRow, BinaryEncodingSpecification.MVP);
    }

    /** F-1 : une représentation est liée à la convention qui l'a produite (« encoding »). */
    public BinaryRepresentation(byte[] payload, int rows, int columns, int bytesPerRow, BinaryEncodingSpecification encoding) {
        this.payload = payload.clone();
        this.rows = rows;
        this.columns = columns;
        this.bytesPerRow = bytesPerRow;
        this.encoding = java.util.Objects.requireNonNull(encoding);
    }

    public BinaryEncodingSpecification encoding() { return encoding; }

    public byte[] payload() { return payload.clone(); }
    public int rows() { return rows; }
    public int columns() { return columns; }
    public int bytesPerRow() { return bytesPerRow; }

    public int byteCount() {
        return payload.length;
    }

    public String toHexString() {
        return HexFormat.ofDelimiter(" ").withUpperCase().formatHex(payload);
    }
}
