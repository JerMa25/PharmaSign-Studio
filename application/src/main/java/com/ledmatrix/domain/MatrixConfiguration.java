// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
package com.ledmatrix.domain;

/** Dimensions de la matrice (F-1) : rows > 0, columns > 0. */
public record MatrixConfiguration(int rows, int columns) {
    public MatrixConfiguration {
        if (rows <= 0 || columns <= 0) {
            throw new IllegalArgumentException("rows et columns doivent être positifs");
        }
    }

    public int totalCellCount() {
        return rows * columns;
    }

    public boolean contains(int row, int column) {
        return row >= 0 && row < rows && column >= 0 && column < columns;
    }
}
