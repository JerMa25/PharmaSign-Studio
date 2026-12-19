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

    /** Motif agrandi deux fois (texte en taille double) : chaque LED allumée devient un carré de 2 × 2. */
    static Pattern doubled(Pattern source, MatrixConfiguration config, int top) {
        Pattern target = new Pattern(source.id(), source.name(), source.origin(), config, source.sourceText());
        MatrixConfiguration from = source.matrixConfiguration();
        for (int r = 0; r < 2 * from.rows(); r++) {
            for (int c = 0; c < 2 * from.columns(); c++) {
                if (source.cellAt(r / 2, c / 2).isOn()) {
                    target.setCellState(r + top, c, source.cellAt(r / 2, c / 2).state());
                }
            }
        }
        return target;
    }

    /**
     * Pose le motif source dans une grille de taille {@code config}, son coin haut gauche en
     * (top, left) ; ce qui dépasse est coupé, le reste est éteint.
     */
    static Pattern placed(Pattern source, MatrixConfiguration config, int top, int left,
                          String name, PatternOrigin origin, String sourceText) {
        Pattern target = new Pattern(source.id(), name, origin, config, sourceText);
        draw(source, target, top, left);
        return target;
    }

    /** Première et dernière colonnes allumées, ou null si tout est éteint. */
    static int[] litColumns(Pattern p) {
        int first = -1, last = -1;
        for (int c = 0; c < p.matrixConfiguration().columns(); c++) {
            for (int r = 0; r < p.matrixConfiguration().rows(); r++) {
                if (p.cellAt(r, c).isOn()) {
                    first = first < 0 ? c : first;
                    last = c;
                }
            }
        }
        return first < 0 ? null : new int[] {first, last};
    }

    /** Allume dans {@code target} les LED de {@code source}, décalées de (top, left) ; ce qui dépasse est coupé. */
    static void draw(Pattern source, Pattern target, int top, int left) {
        MatrixConfiguration from = source.matrixConfiguration(), config = target.matrixConfiguration();
        for (int r = 0; r < from.rows(); r++) {
            for (int c = 0; c < from.columns(); c++) {
                if (source.cellAt(r, c).isOn() && config.contains(r + top, c + left)) {
                    target.setCellState(r + top, c + left, source.cellAt(r, c).state());
                }
            }
        }
    }
}
