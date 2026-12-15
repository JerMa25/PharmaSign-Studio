package com.ledmatrix.presentation;

import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternOrigin;

/**
 * Copies de motifs pour l'historique, le renommage (D-11) et le redimensionnement.
 * Le SDD ne prévoit pas de copie dans le domaine : c'est un outil de l'interface.
 */
final class PatternCopies {

    private PatternCopies() {
    }

    /** Copie exacte (même identifiant, nom, origine, texte source et cellules). */
    static Pattern copy(Pattern source) {
        return placed(source, source.matrixConfiguration(), 0, 0, source.name(), source.origin(), source.sourceText());
    }

    static Pattern renamed(Pattern source, String name) {
        return placed(source, source.matrixConfiguration(), 0, 0, name, source.origin(), source.sourceText());
    }

    /**
     * Pose le motif source dans une grille de taille {@code config}, son coin haut gauche en
     * (top, left) ; ce qui dépasse est coupé, le reste est éteint.
     */
    static Pattern placed(Pattern source, MatrixConfiguration config, int top, int left,
                          String name, PatternOrigin origin, String sourceText) {
        Pattern target = new Pattern(source.id(), name, origin, config, sourceText);
        MatrixConfiguration from = source.matrixConfiguration();
        for (int r = 0; r < from.rows(); r++) {
            for (int c = 0; c < from.columns(); c++) {
                if (source.cellAt(r, c).isOn() && config.contains(r + top, c + left)) {
                    target.setCellState(r + top, c + left, source.cellAt(r, c).state());
                }
            }
        }
        return target;
    }
}
