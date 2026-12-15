// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
package com.ledmatrix.domain;

/** Service de création et d'édition des motifs (F-2, composant C05). */
public interface PatternService {
    Pattern createEmpty(MatrixConfiguration config);

    Pattern setCellState(Pattern pattern, int row, int column, CellState state);

    Pattern clear(Pattern pattern);
}
