package com.ledmatrix.presentation;

/**
 * Zoom de la grille (UXD § 6.2 : de 50 % à 400 %, Ctrl+plus, Ctrl+moins, Ctrl+0, Ctrl+molette).
 * 100 % = cellules de 38 px (maquette SCR-03), au-dessus des 24 px exigés au zoom par défaut (A11Y-06).
 */
final class Zoom {

    static final int BASE_CELL = 38;
    private static final int[] PERCENTS = {50, 75, 100, 125, 150, 200, 300, 400};
    private static final int DEFAULT_INDEX = 2;

    private int index = DEFAULT_INDEX;

    int percent() {
        return PERCENTS[index];
    }

    /** Côté d'une cellule en pixels. */
    int cell() {
        return BASE_CELL * percent() / 100;
    }

    /** Un cran de plus ; faux si on est déjà à 400 %. */
    boolean in() {
        if (index == PERCENTS.length - 1) {
            return false;
        }
        index++;
        return true;
    }

    /** Un cran de moins ; faux si on est déjà à 50 %. */
    boolean out() {
        if (index == 0) {
            return false;
        }
        index--;
        return true;
    }

    void reset() {
        index = DEFAULT_INDEX;
    }
}
