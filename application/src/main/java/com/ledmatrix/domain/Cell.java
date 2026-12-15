// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
package com.ledmatrix.domain;

import java.util.Objects;

/** Une cellule de la grille (F-1). */
public final class Cell {
    private final int row;
    private final int column;
    private CellState state;

    public Cell(int row, int column, CellState state) {
        this.row = row;
        this.column = column;
        this.state = Objects.requireNonNull(state);
    }

    public int row() { return row; }
    public int column() { return column; }
    public CellState state() { return state; }

    public void setState(CellState state) {
        this.state = Objects.requireNonNull(state);
    }

    public boolean isOn() {
        return state == CellState.ON;
    }
}
