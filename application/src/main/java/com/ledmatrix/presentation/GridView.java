package com.ledmatrix.presentation;

import java.util.function.BiConsumer;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.geometry.Orientation;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.ScrollBar;
import javafx.scene.layout.Region;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/**
 * Grille de dessin (CMP-01, maquettes 3 et 7) à la taille de la ZONE VISIBLE, avec ses barres de
 * défilement (UXD tableau 21 : « le Canvas a la taille de la zone visible, jamais celle de la grille ;
 * seules les cellules visibles sont redessinées »). Les numéros de lignes (L1…) et de colonnes restent
 * fixes en bordure pendant le défilement. Calculs de position : {@link GridGeometry} (testé).
 *
 * <p>Molette : défilement vertical (Maj : horizontal) ; Ctrl+molette : zoom (UXD § 6.2).</p>
 */
final class GridView extends Region {

    static final int HEADER = 28;

    private final Canvas canvas = new Canvas();
    private final ScrollBar hbar = new ScrollBar();
    private final ScrollBar vbar = new ScrollBar();

    private MatrixCanvas.Grid grid;
    private GridGeometry geometry;
    private int cursorRow = -1;
    private int cursorCol = -1;
    private int highlightedRow = -1;
    private int frameColumns;
    private BiConsumer<int[], Boolean> onCell = (at, first) -> { };
    private java.util.function.IntConsumer onZoom = direction -> { };
    /** Redessine quand le thème du système ou la teinte change (écouteur faible : aucune fuite). */
    private final ChangeListener<Palette> paletteListener = (o, a, b) -> redraw();

    GridView() {
        vbar.setOrientation(Orientation.VERTICAL);
        hbar.setOrientation(Orientation.HORIZONTAL);
        getChildren().addAll(canvas, hbar, vbar);
        Appearance.paletteProperty().addListener(new WeakChangeListener<>(paletteListener));
        hbar.valueProperty().addListener(o -> redraw());
        vbar.valueProperty().addListener(o -> redraw());
        setFocusTraversable(true);
        setAccessibleText(Texts.get("main.grid.accessible"));
        canvas.setOnMousePressed(e -> {
            requestFocus();
            cellAt(e.getX(), e.getY(), true);
        });
        canvas.setOnMouseDragged(e -> cellAt(e.getX(), e.getY(), false));
        setOnScroll(e -> {
            if (e.isShortcutDown()) {
                if (e.getDeltaY() != 0) {
                    onZoom.accept(e.getDeltaY() > 0 ? 1 : -1);
                }
                e.consume();
                return;
            }
            double dx = e.getDeltaX(), dy = e.getDeltaY();
            if (e.isShiftDown() && dx == 0) {
                dx = dy;
                dy = 0;
            }
            hbar.setValue(clamp(hbar.getValue() - dx, hbar.getMax()));
            vbar.setValue(clamp(vbar.getValue() - dy, vbar.getMax()));
            e.consume();
        });
        focusedProperty().addListener(o -> redraw());
    }

    /** Clic ou glissé sur une case : {ligne, colonne} et vrai pour le premier point du geste. */
    void setOnCell(BiConsumer<int[], Boolean> handler) {
        onCell = handler;
    }

    /** Ctrl+molette : +1 (zoom avant) ou −1 (zoom arrière). */
    void setOnZoom(java.util.function.IntConsumer handler) {
        onZoom = handler;
    }

    private void cellAt(double x, double y, boolean first) {
        if (geometry == null) {
            return;
        }
        int[] at = geometry.locate(x, y, hbar.getValue(), vbar.getValue());
        if (at != null) {
            onCell.accept(at, first);
        }
    }

    /** Nouvel état à afficher. Si la taille de cellule change, le centre de la vue reste en place. */
    void show(MatrixCanvas.Grid newGrid, int cell, int cursorR, int cursorC, int highlighted, int frame) {
        GridGeometry old = geometry;
        grid = newGrid;
        geometry = new GridGeometry(newGrid.rows(), newGrid.columns(), cell, HEADER);
        cursorRow = cursorR;
        cursorCol = cursorC;
        highlightedRow = highlighted;
        frameColumns = frame;
        if (old != null && old.cell() != cell) {
            double h = GridGeometry.scrollAfterZoom(hbar.getValue(), canvas.getWidth() - HEADER, old.cell(), cell);
            double v = GridGeometry.scrollAfterZoom(vbar.getValue(), canvas.getHeight() - HEADER, old.cell(), cell);
            updateBars();
            hbar.setValue(clamp(h, hbar.getMax()));
            vbar.setValue(clamp(v, vbar.getMax()));
        } else if (old == null || old.rows() != geometry.rows() || old.columns() != geometry.columns()) {
            updateBars();
        }
        redraw();
    }

    /** Fait défiler juste assez pour que la case soit visible (curseur clavier). */
    void ensureVisible(int row, int column) {
        if (geometry == null || row < 0 || column < 0) {
            return;
        }
        hbar.setValue(geometry.scrollToShowColumn(column, hbar.getValue(), canvas.getWidth()));
        vbar.setValue(geometry.scrollToShowRow(row, vbar.getValue(), canvas.getHeight()));
    }

    @Override
    protected void layoutChildren() {
        updateBars();
        redraw();
    }

    @Override
    protected double computePrefWidth(double height) {
        return 400;
    }

    @Override
    protected double computePrefHeight(double width) {
        return 400;
    }

    @Override
    protected double computeMinWidth(double height) {
        return HEADER + 60;
    }

    @Override
    protected double computeMinHeight(double width) {
        return HEADER + 60;
    }

    /** Taille du Canvas = zone visible ; barres affichées seulement si la grille dépasse. */
    private void updateBars() {
        double w = getWidth(), h = getHeight();
        if (geometry == null || w <= 0 || h <= 0) {
            return;
        }
        double vbw = vbar.prefWidth(-1), hbh = hbar.prefHeight(-1);
        boolean needV = geometry.maxScrollY(h) > 0;
        boolean needH = geometry.maxScrollX(w - (needV ? vbw : 0)) > 0;
        needV = geometry.maxScrollY(h - (needH ? hbh : 0)) > 0;
        double viewW = w - (needV ? vbw : 0), viewH = h - (needH ? hbh : 0);
        canvas.setWidth(Math.max(1, viewW));
        canvas.setHeight(Math.max(1, viewH));
        canvas.relocate(0, 0);
        configure(hbar, needH, geometry.maxScrollX(viewW), viewW - HEADER, (double) geometry.columns() * geometry.cell());
        configure(vbar, needV, geometry.maxScrollY(viewH), viewH - HEADER, (double) geometry.rows() * geometry.cell());
        hbar.resizeRelocate(0, viewH, viewW, hbh);
        vbar.resizeRelocate(viewW, 0, vbw, viewH);
    }

    private void configure(ScrollBar bar, boolean visible, double max, double space, double content) {
        bar.setVisible(visible);
        bar.setMin(0);
        bar.setMax(max);
        bar.setVisibleAmount(max * space / Math.max(1, content));
        bar.setUnitIncrement(geometry.cell());
        bar.setBlockIncrement(Math.max(geometry.cell(), space * 0.9));
        bar.setValue(clamp(bar.getValue(), max));
    }

    /** Ne dessine que les cellules visibles (au plus quelques centaines), puis les en-têtes fixes. */
    private void redraw() {
        if (geometry == null) {
            return;
        }
        GraphicsContext g = canvas.getGraphicsContext2D();
        double w = canvas.getWidth(), h = canvas.getHeight();
        double sx = hbar.getValue(), sy = vbar.getValue();
        int cell = geometry.cell();
        Palette colors = Appearance.palette();
        g.setFill(colors.gridBackground());
        g.fillRect(0, 0, w, h);
        int c0 = geometry.firstVisibleColumn(sx), c1 = geometry.lastVisibleColumn(sx, w);
        int r0 = geometry.firstVisibleRow(sy), r1 = geometry.lastVisibleRow(sy, h);

        g.save();
        g.beginPath();
        g.rect(HEADER, HEADER, w - HEADER, h - HEADER);
        g.clip();
        g.setLineWidth(1);
        g.setStroke(colors.cellBorder());
        boolean writeOnes = cell >= 20;
        if (writeOnes) {
            g.setFont(Font.font(cell * 0.45));
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.CENTER);
        }
        for (int r = r0; r <= r1; r++) {
            double y = HEADER + (double) r * cell - sy;
            for (int c = c0; c <= c1; c++) {
                double x = HEADER + (double) c * cell - sx;
                boolean on = grid.isOn(r, c);
                g.setFill(on ? colors.cellOn() : colors.cellOff());
                g.fillRect(x + 1, y + 1, cell - 2, cell - 2);
                if (cell >= 6) {
                    g.strokeRect(x + 1.5, y + 1.5, cell - 3, cell - 3);
                }
                if (on && writeOnes) {   // le « 1 » écrit dans la case (maquette 3) : pas seulement la couleur
                    g.setFill(colors.cellOnText());
                    g.fillText("1", x + cell / 2.0, y + cell / 2.0);
                }
            }
        }
        if (frameColumns > 0 && frameColumns < geometry.columns()) {   // bande de texte : partie visible de la matrice (D-02)
            g.setStroke(colors.focusOuter());
            g.setLineWidth(3);
            g.setLineDashes(8, 4);
            g.strokeRect(HEADER + 1.5 - sx, HEADER + 1.5 - sy, (double) frameColumns * cell - 3, (double) geometry.rows() * cell - 3);
            g.setLineDashes();
        }
        if (highlightedRow >= 0 && highlightedRow < geometry.rows()) {   // ligne choisie dans le tableau binaire (maquette 7)
            g.setStroke(colors.cellOn());
            g.setLineWidth(2);
            g.strokeRect(HEADER, HEADER + (double) highlightedRow * cell - sy - 1, w - HEADER - 1, cell + 2);
        }
        if (isFocused() && cursorRow >= 0 && cursorCol >= 0) {   // UXD § 9 : anneau ambre 3 px, ardoise 1 px dedans
            double x = HEADER + (double) cursorCol * cell - sx, y = HEADER + (double) cursorRow * cell - sy;
            g.setStroke(colors.focusOuter());
            g.setLineWidth(3);
            g.strokeRect(x + 1.5, y + 1.5, cell - 3, cell - 3);
            g.setStroke(colors.focusInner());
            g.setLineWidth(1);
            g.strokeRect(x + 3.5, y + 3.5, cell - 7, cell - 7);
        }
        g.restore();
        drawHeaders(g, colors, w, h, sx, sy, c0, c1, r0, r1);
    }

    /** Numéros fixes ; sous 24 px par case, une colonne sur 5 seulement (sinon les nombres se chevauchent). */
    private void drawHeaders(GraphicsContext g, Palette colors, double w, double h, double sx, double sy,
                             int c0, int c1, int r0, int r1) {
        int cell = geometry.cell();
        g.setFill(colors.gridBackground());
        g.fillRect(0, 0, w, HEADER);
        g.fillRect(0, 0, HEADER, h);
        g.setFill(colors.headerText());
        g.setFont(Font.font(Math.min(12, Math.max(10, cell * 0.45))));
        g.setTextBaseline(VPos.CENTER);
        g.save();
        g.beginPath();
        g.rect(HEADER, 0, w - HEADER, HEADER);
        g.clip();
        g.setTextAlign(TextAlignment.CENTER);
        for (int c = c0; c <= c1; c++) {
            if (cell >= 24 || c == 0 || (c + 1) % 5 == 0) {
                g.fillText(Integer.toString(c + 1), HEADER + (double) c * cell - sx + cell / 2.0, HEADER / 2.0);
            }
        }
        g.restore();
        g.save();
        g.beginPath();
        g.rect(0, HEADER, HEADER, h - HEADER);
        g.clip();
        g.setTextAlign(TextAlignment.RIGHT);
        for (int r = r0; r <= r1; r++) {
            if (cell >= 14 || r == 0 || (r + 1) % 5 == 0) {
                g.fillText("L" + (r + 1), HEADER - 4, HEADER + (double) r * cell - sy + cell / 2.0);
            }
        }
        g.restore();
    }

    private static double clamp(double v, double max) {
        return Math.max(0, Math.min(max, v));
    }
}
