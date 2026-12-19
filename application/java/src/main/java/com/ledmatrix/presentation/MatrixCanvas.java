package com.ledmatrix.presentation;

import com.ledmatrix.domain.Pattern;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;

/**
 * Aperçu LED (CMP-06, LED rondes sur fond sombre, teinte au choix) et vignettes en carrés. Repris de
 * la méthode draw() du prototype de Tasse. La grille de dessin est {@link GridView} (zone visible seulement).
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
        p.setFill(Theme.LED_BACKGROUND);
        p.fillRect(0, 0, getWidth(), getHeight());
        Theme.Tint tint = Theme.tint().get();
        for (int y = 0; y < m.rows(); y++) {
            for (int x = 0; x < m.columns(); x++) {
                p.setFill(m.isOn(y, x) ? tint.on : tint.off);
                p.fillOval((double) x * cell + 1, (double) y * cell + 1, cell - 2, cell - 2);
            }
        }
        if (frameColumns > 0 && frameColumns < m.columns()) {
            p.setStroke(Theme.AMBER);
            p.setLineWidth(3);
            p.setLineDashes(8, 4);
            p.strokeRect(1.5, 1.5, (double) frameColumns * cell - 3, (double) m.rows() * cell - 3);
            p.setLineDashes();
        }
    }

    /** Vignette : carrés comme dans la grille de dessin (bibliothèque, projets récents, dialogue SCR-08). */
    void drawCells(Grid m, int maxSize, int maxCell) {
        int cell = Math.clamp(maxSize / Math.max(m.rows(), m.columns()), 1, maxCell);
        setWidth((double) m.columns() * cell);
        setHeight((double) m.rows() * cell);
        GraphicsContext p = getGraphicsContext2D();
        p.clearRect(0, 0, getWidth(), getHeight());
        Theme.Cells colors = Theme.cells();
        double gap = cell >= 4 ? 1 : 0;   // trop petit pour un espace entre les cases
        p.setLineWidth(1);
        p.setStroke(colors.border());
        p.setFill(colors.on());
        for (int y = 0; y < m.rows(); y++) {
            for (int x = 0; x < m.columns(); x++) {
                double left = (double) x * cell, top = (double) y * cell;
                if (m.isOn(y, x)) {
                    p.fillRect(left, top, cell - gap, cell - gap);
                }
                if (cell >= 5) {
                    p.strokeRect(left + 0.5, top + 0.5, cell - gap - 1, cell - gap - 1);
                }
            }
        }
        if (cell < 5) {   // cases trop petites pour un contour : on encadre l'ensemble
            p.strokeRect(0.5, 0.5, getWidth() - 1, getHeight() - 1);
        }
    }
}
