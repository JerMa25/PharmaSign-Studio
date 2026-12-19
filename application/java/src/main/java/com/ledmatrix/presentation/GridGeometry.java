package com.ledmatrix.presentation;

/**
 * Géométrie de la grille de dessin affichée dans une zone visible, sans JavaFX (donc testable).
 *
 * <p>Règle de l'UXD (tableau 21, essai sous Linux) : « le Canvas a la taille de la zone visible,
 * jamais celle de la grille ; seules les cellules visibles sont redessinées ». Une grille de
 * 64 × 256 au zoom par défaut mesurerait 8 220 px de large : on n'en dessine que la partie visible.</p>
 *
 * <p>Repère : les en-têtes (numéros de lignes et de colonnes, {@code header} px) restent fixes en haut
 * et à gauche ; la cellule (r, c) est dessinée en x = header + c × cell − scrollX. Le défilement
 * {@code scrollX} va de 0 à {@link #maxScrollX}.</p>
 *
 * @param cell   côté d'une cellule en pixels (zoom)
 * @param header largeur des en-têtes en pixels
 */
record GridGeometry(int rows, int columns, int cell, int header) {

    GridGeometry {
        if (rows < 1 || columns < 1 || cell < 1 || header < 0) {
            throw new IllegalArgumentException("géométrie invalide");
        }
    }

    /** Défilement horizontal maximal pour une zone visible de {@code viewWidth} px (en-têtes compris). */
    double maxScrollX(double viewWidth) {
        return Math.max(0, (double) columns * cell - (viewWidth - header));
    }

    double maxScrollY(double viewHeight) {
        return Math.max(0, (double) rows * cell - (viewHeight - header));
    }

    int firstVisibleColumn(double scrollX) {
        return clamp((int) Math.floor(scrollX / cell), columns);
    }

    int lastVisibleColumn(double scrollX, double viewWidth) {
        return clamp((int) Math.floor((scrollX + viewWidth - header - 1) / cell), columns);
    }

    int firstVisibleRow(double scrollY) {
        return clamp((int) Math.floor(scrollY / cell), rows);
    }

    int lastVisibleRow(double scrollY, double viewHeight) {
        return clamp((int) Math.floor((scrollY + viewHeight - header - 1) / cell), rows);
    }

    /** Case {ligne, colonne} sous le point (x, y) de la zone visible, ou null (en-têtes, hors grille). */
    int[] locate(double x, double y, double scrollX, double scrollY) {
        if (x < header || y < header) {
            return null;
        }
        int c = (int) Math.floor((x - header + scrollX) / cell);
        int r = (int) Math.floor((y - header + scrollY) / cell);
        return r < rows && c < columns ? new int[] {r, c} : null;
    }

    /** Défilement horizontal qui rend la colonne entièrement visible, en bougeant le moins possible. */
    double scrollToShowColumn(int column, double scrollX, double viewWidth) {
        return scrollToShow(column, scrollX, viewWidth - header, maxScrollX(viewWidth));
    }

    double scrollToShowRow(int row, double scrollY, double viewHeight) {
        return scrollToShow(row, scrollY, viewHeight - header, maxScrollY(viewHeight));
    }

    private double scrollToShow(int index, double scroll, double space, double max) {
        double start = (double) index * cell, end = start + cell;
        double s = start < scroll ? start : end > scroll + space ? end - space : scroll;
        return Math.max(0, Math.min(max, s));
    }

    /**
     * Défilement après un changement de zoom, pour que le centre de la vue montre le même endroit
     * de la grille. {@code space} : taille de la zone des cellules (sans en-tête). Jamais négatif ;
     * la borne haute est appliquée par l'appelant, qui connaît la nouvelle géométrie.
     */
    static double scrollAfterZoom(double scroll, double space, int oldCell, int newCell) {
        double center = (scroll + space / 2) * newCell / oldCell;
        return Math.max(0, center - space / 2);
    }

    private static int clamp(int value, int count) {
        return Math.max(0, Math.min(count - 1, value));
    }
}
