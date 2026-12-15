package com.ledmatrix.presentation;

import com.ledmatrix.domain.Pattern;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * Aperçu LED (CMP-06, fond sombre) et vignettes de la bibliothèque. Repris de la méthode draw()
 * du prototype de Tasse. La grille de dessin est {@link GridView} (zone visible seulement).
 */
final class MatrixCanvas extends Canvas {

    /** Ce qu'on dessine : le motif de l'espace de travail ou un motif de la bibliothèque. */
    interface Grid {
        int rows();

        int columns();

        boolean isOn(int row, int column);

        static Grid of(Pattern p) {
            return new Grid() {
                @Override public int rows() { return p.matrixConfiguration().rows(); }
                @Override public int columns() { return p.matrixConfiguration().columns(); }
                @Override public boolean isOn(int r, int c) { return p.cellAt(r, c).isOn(); }
            };
        }

        static Grid of(WorkspaceModel m) {
            return new Grid() {
                @Override public int rows() { return m.rows(); }
                @Override public int columns() { return m.columns(); }
                @Override public boolean isOn(int r, int c) { return m.isOn(r, c); }
            };
        }
    }

    private static final Color BACKGROUND = Color.web("#111827");
    private static final Color LED_ON = Color.web("#4ADE80");
    private static final Color LED_OFF = Color.web("#374151");
    private static final Color AMBER = Color.web("#F59E0B");

    /** @param led toujours vrai : la grille de dessin est désormais GridView (zone visible seulement) */
    MatrixCanvas(boolean led) {
        if (!led) {
            throw new IllegalArgumentException("la grille de dessin est GridView");
        }
    }

    /** Aperçu LED d'un motif quelconque (aperçu de l'espace de travail, vignettes, bibliothèque). */
    void drawLeds(Grid m, int cell) {
        drawLeds(m, cell, 0);
    }

    /**
     * @param frameColumns si > 0 et plus petit que la largeur : cadre de la largeur de la matrice
     *                     posé sur une bande de texte (UXD D-02)
     */
    void drawLeds(Grid m, int cell, int frameColumns) {
        setWidth((double) m.columns() * cell);
        setHeight((double) m.rows() * cell);
        GraphicsContext p = getGraphicsContext2D();
        p.setFill(BACKGROUND);
        p.fillRect(0, 0, getWidth(), getHeight());
        for (int y = 0; y < m.rows(); y++) {
            for (int x = 0; x < m.columns(); x++) {
                p.setFill(m.isOn(y, x) ? LED_ON : LED_OFF);
                p.fillOval((double) x * cell + 1, (double) y * cell + 1, cell - 2, cell - 2);
            }
        }
        if (frameColumns > 0 && frameColumns < m.columns()) {
            p.setStroke(AMBER);
            p.setLineWidth(3);
            p.setLineDashes(8, 4);
            p.strokeRect(1.5, 1.5, (double) frameColumns * cell - 3, (double) m.rows() * cell - 3);
            p.setLineDashes();
        }
    }
}
