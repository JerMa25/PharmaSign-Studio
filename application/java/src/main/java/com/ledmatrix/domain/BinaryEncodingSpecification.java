// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
package com.ledmatrix.domain;

import java.util.Objects;

/**
 * Convention d'encodage logique (F-1, « Domaine Binaire » ; SDD § 5.2.2 B) :
 * lignes de haut en bas, cellules de gauche à droite, MSB-first, chaque ligne alignée sur l'octet,
 * bits de remplissage à 0. Formule : bytesPerRow = ceil(columns / 8) ; totalBytes = rows × bytesPerRow.
 */
public record BinaryEncodingSpecification(RowOrder rowOrder, ColumnOrder columnOrder, BitOrder bitOrder,
                                          RowAlignment rowAlignment, int paddingBit) {

    /** La seule convention du MVP. Les variantes (colonne par colonne, polarité inversée) relèvent du futur profil matériel. */
    public static final BinaryEncodingSpecification MVP = new BinaryEncodingSpecification(
            RowOrder.TOP_TO_BOTTOM, ColumnOrder.LEFT_TO_RIGHT, BitOrder.MSB_FIRST, RowAlignment.BYTE, 0);

    public BinaryEncodingSpecification {
        Objects.requireNonNull(rowOrder);
        Objects.requireNonNull(columnOrder);
        Objects.requireNonNull(bitOrder);
        Objects.requireNonNull(rowAlignment);
        if (paddingBit != 0) {
            throw new IllegalArgumentException("le SDD impose des bits de remplissage à 0");
        }
    }

    /** F-1 : la convention s'applique à toute ligne d'au moins une cellule. */
    public boolean isValidFor(int columns) {
        return columns > 0;
    }

    public int bytesPerRow(int columns) {
        if (!isValidFor(columns)) {
            throw new IllegalArgumentException("colonnes invalides : " + columns);
        }
        return (columns + 7) / 8;
    }
}
