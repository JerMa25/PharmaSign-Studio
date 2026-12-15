// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
// Écart du SDD (AN-07) : F-1 n'a pas de sourceText, mais le .ledproj (§ 5.2.2.2 A) en a un.
// Il est donc ajouté ici, facultatif (null hors des motifs TEXT).
package com.ledmatrix.domain;

import java.util.Objects;
import java.util.UUID;

/** Un motif : une grille rows × columns de cellules, toutes OFF au départ (F-1). */
public final class Pattern {
    private final UUID id;
    private final String name;
    private final PatternOrigin origin;
    private final MatrixConfiguration configuration;
    private final String sourceText;
    private final Cell[][] cells;

    public Pattern(UUID id, String name, PatternOrigin origin, MatrixConfiguration configuration, String sourceText) {
        this.id = Objects.requireNonNull(id);
        this.name = Objects.requireNonNull(name);
        this.origin = Objects.requireNonNull(origin);
        this.configuration = Objects.requireNonNull(configuration);
        this.sourceText = sourceText;
        this.cells = new Cell[configuration.rows()][configuration.columns()];
        for (int r = 0; r < configuration.rows(); r++) {
            for (int c = 0; c < configuration.columns(); c++) {
                cells[r][c] = new Cell(r, c, CellState.OFF);
            }
        }
    }

    public UUID id() { return id; }
    public String name() { return name; }
    public PatternOrigin origin() { return origin; }
    public MatrixConfiguration matrixConfiguration() { return configuration; }
    public String sourceText() { return sourceText; }

    public Cell cellAt(int row, int column) {
        if (!configuration.contains(row, column)) {
            throw new IndexOutOfBoundsException("cellule hors de la matrice : " + row + ", " + column);
        }
        return cells[row][column];
    }

    public void setCellState(int row, int column, CellState state) {
        cellAt(row, column).setState(state);
    }

    public void clear() {
        for (Cell[] line : cells) {
            for (Cell cell : line) {
                cell.setState(CellState.OFF);
            }
        }
    }

    /** Invariant F-1 : nombre de cellules = rows × columns. */
    public boolean isDimensionallyValid() {
        return cells.length == configuration.rows()
                && java.util.Arrays.stream(cells).allMatch(line -> line.length == configuration.columns());
    }
}
