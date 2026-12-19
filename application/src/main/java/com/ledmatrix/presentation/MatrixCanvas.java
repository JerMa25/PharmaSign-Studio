package com.ledmatrix.presentation;

import com.ledmatrix.domain.Pattern;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;

/**
 * Aperçu LED (CMP-06, fond sombre, teinte des LED de Proteus : {@link LedTint}) et vignettes de la bibliothèque. Repris de la méthode draw()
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

        /** Une image du panneau telle que le circuit l'affiche (aperçu animé). */
        static Grid of(com.ledmatrix.domain.BinaryRepresentation b) {
            byte[] bytes = b.payload();
            return new Grid() {
                @Override public int rows() { return b.rows(); }
                @Override public int columns() { return b.columns(); }
                @Override public boolean isOn(int r, int c) {
                    return (bytes[r * b.bytesPerRow() + c / 8] & (0x80 >>> (c % 8))) != 0;
                }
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

    /** Dernier dessin demandé, refait quand le thème ou la teinte des LED change. */
    private Grid shown;
    private int shownCell;
    private int shownFrame;
    private final ChangeListener<Palette> paletteListener = (o, a, b) -> {
        if (shown != null) {
            drawLeds(shown, shownCell, shownFrame);
        }
    };

    /** @param led toujours vrai : la grille de dessin est désormais GridView (zone visible seulement) */
    MatrixCanvas(boolean led) {
        if (!led) {
            throw new IllegalArgumentException("la grille de dessin est GridView");
        }
        // Écouteur faible : une vignette abandonnée de la bibliothèque n'est pas retenue en mémoire.
        Appearance.paletteProperty().addListener(new WeakChangeListener<>(paletteListener));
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
        shown = m;
        shownCell = cell;
        shownFrame = frameColumns;
        Palette colors = Appearance.palette();
        setWidth((double) m.columns() * cell);
        setHeight((double) m.rows() * cell);
        GraphicsContext p = getGraphicsContext2D();
        p.setFill(colors.previewBackground());
        p.fillRect(0, 0, getWidth(), getHeight());
        for (int y = 0; y < m.rows(); y++) {
            for (int x = 0; x < m.columns(); x++) {
                p.setFill(m.isOn(y, x) ? colors.ledOn() : colors.ledOff());
                p.fillOval((double) x * cell + 1, (double) y * cell + 1, cell - 2, cell - 2);
            }
        }
        if (frameColumns > 0 && frameColumns < m.columns()) {
            p.setStroke(colors.focusOuter());
            p.setLineWidth(3);
            p.setLineDashes(8, 4);
            p.strokeRect(1.5, 1.5, (double) frameColumns * cell - 3, (double) m.rows() * cell - 3);
            p.setLineDashes();
        }
    }
}
