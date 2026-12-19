package com.ledmatrix.presentation;

import java.util.function.BiConsumer;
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
 * seules les cellules visibles sont redessinées »). Les numéros de lignes (L1…) et de colonnes,
 * facultatifs, restent fixes en bordure pendant le défilement. Calculs de position : {@link GridGeometry} (testé).
 *
 * <p>Molette : défilement vertical (Maj : horizontal) ; Ctrl+molette : zoom (UXD § 6.2).</p>
 */
final class GridView extends Region {

    /** Place des numéros en bordure, quand ils sont affichés (menu Affichage). */
    static final int NUMBERS = 28;

    private final Canvas canvas = new Canvas();
    private final ScrollBar hbar = new ScrollBar();
    private final ScrollBar vbar = new ScrollBar();

    private MatrixCanvas.Grid grid;
    private GridGeometry geometry;
    private int cursorRow = -1;
    private int cursorCol = -1;
    private int highlightedRow = -1;
    private int hoverRow = -1;
    private int hoverCol = -1;
    private int header;
    private int frameColumns;
    private BiConsumer<int[], Boolean> onCell = (at, first) -> { };
    private java.util.function.IntConsumer onZoom = direction -> { };
    private java.util.function.Consumer<int[]> onHover = at -> { };

    GridView() {
        vbar.setOrientation(Orientation.VERTICAL);
        hbar.setOrientation(Orientation.HORIZONTAL);
        getChildren().addAll(canvas, hbar, vbar);
        hbar.valueProperty().addListener(o -> redraw());
        vbar.valueProperty().addListener(o -> redraw());
        setFocusTraversable(true);
        setAccessibleText("Grille de la matrice");
        canvas.setOnMousePressed(e -> {
            requestFocus();
            cellAt(e.getX(), e.getY(), true);
        });
        canvas.setOnMouseDragged(e -> {
            hover(e.getX(), e.getY());
            cellAt(e.getX(), e.getY(), false);
        });
        canvas.setOnMouseMoved(e -> hover(e.getX(), e.getY()));
        canvas.setOnMouseExited(e -> hover(-1, -1));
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

    /** Case survolée {ligne, colonne}, ou null quand la souris quitte la grille (CMP-07, barre d'état). */
    void setOnHover(java.util.function.Consumer<int[]> handler) {
        onHover = handler;
    }

    /** Affiche ou masque les numéros de lignes et de colonnes (UXD § 6.2 : « désactivables dans Affichage »). */
    void setNumbers(boolean visible) {
        header = visible ? NUMBERS : 0;
    }

    /** Ligne entourée d'ambre : celle que l'on survole dans le tableau binaire (SCR-07) ; −1 : aucune. */
    void highlightRow(int row) {
        if (row != highlightedRow) {
            highlightedRow = row;
            redraw();
        }
    }

    private void hover(double x, double y) {
        int[] at = geometry == null ? null : geometry.locate(x, y, hbar.getValue(), vbar.getValue());
        int r = at == null ? -1 : at[0], c = at == null ? -1 : at[1];
        if (r != hoverRow || c != hoverCol) {
            hoverRow = r;
            hoverCol = c;
            redraw();
            onHover.accept(at);
        }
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
    void show(MatrixCanvas.Grid newGrid, int cell, int cursorR, int cursorC, int frame) {
        GridGeometry old = geometry;
        grid = newGrid;
        geometry = new GridGeometry(newGrid.rows(), newGrid.columns(), cell, header);
        cursorRow = cursorR;
        cursorCol = cursorC;
        frameColumns = frame;
        // La grille ne prend que la hauteur utile : la légende de la bande reste juste dessous (SCR-06)
        setMaxHeight(header + (double) geometry.rows() * cell + hbar.prefHeight(-1) + 2);
        if (old != null && old.cell() != cell) {
            double h = GridGeometry.scrollAfterZoom(hbar.getValue(), canvas.getWidth() - header, old.cell(), cell);
            double v = GridGeometry.scrollAfterZoom(vbar.getValue(), canvas.getHeight() - header, old.cell(), cell);
            updateBars();
            hbar.setValue(clamp(h, hbar.getMax()));
            vbar.setValue(clamp(v, vbar.getMax()));
        } else if (old == null || old.header() != header || old.rows() != geometry.rows() || old.columns() != geometry.columns()) {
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
        return NUMBERS + 60;
    }

    @Override
    protected double computeMinHeight(double width) {
        return NUMBERS + 60;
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
        // Une petite grille est centrée (SCR-03) : le Canvas a la taille de la grille, jamais plus que la vue
        canvas.setWidth(Math.clamp(header + (double) geometry.columns() * geometry.cell(), 1, Math.max(1, viewW)));
        canvas.setHeight(Math.clamp(header + (double) geometry.rows() * geometry.cell(), 1, Math.max(1, viewH)));
        canvas.relocate(Math.max(0, Math.floor((viewW - canvas.getWidth()) / 2)), 0);
        configure(hbar, needH, geometry.maxScrollX(viewW), viewW - header, (double) geometry.columns() * geometry.cell());
        configure(vbar, needV, geometry.maxScrollY(viewH), viewH - header, (double) geometry.rows() * geometry.cell());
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
        Theme.Cells colors = Theme.cells();
        g.setFill(colors.background());
        g.fillRect(0, 0, w, h);
        int c0 = geometry.firstVisibleColumn(sx), c1 = geometry.lastVisibleColumn(sx, w);
        int r0 = geometry.firstVisibleRow(sy), r1 = geometry.lastVisibleRow(sy, h);

        g.save();
        g.beginPath();
        g.rect(header, header, w - header, h - header);
        g.clip();
        g.setLineWidth(1);
        g.setStroke(colors.border());
        for (int r = r0; r <= r1; r++) {
            double y = header + (double) r * cell - sy;
            for (int c = c0; c <= c1; c++) {
                double x = header + (double) c * cell - sx;
                boolean on = grid.isOn(r, c);
                g.setFill(on ? colors.on() : colors.background());
                g.fillRect(x + 1, y + 1, cell - 2, cell - 2);
                if (cell >= 6) {
                    g.strokeRect(x + 1.5, y + 1.5, cell - 3, cell - 3);
                }
            }
        }
        if (frameColumns > 0 && frameColumns < geometry.columns()) {   // bande de texte : partie visible de la matrice (D-02)
            g.setStroke(Theme.AMBER);
            g.setLineWidth(3);
            g.setLineDashes(8, 4);
            g.strokeRect(header + 1.5 - sx, header + 1.5 - sy, (double) frameColumns * cell - 3, (double) geometry.rows() * cell - 3);
            g.setLineDashes();
        }
        if (highlightedRow >= 0 && highlightedRow < geometry.rows()) {   // ligne choisie dans le tableau binaire (maquette 7)
            g.setStroke(Theme.AMBER);
            g.setLineWidth(3);
            g.strokeRect(header + 1.5, header + (double) highlightedRow * cell - sy + 1, w - header - 3, cell - 2);
        }
        if (hoverRow >= 0 && hoverRow < geometry.rows() && hoverCol < geometry.columns()) {   // survol : contour de la cellule
            g.setStroke(colors.hover());
            g.setLineWidth(2);
            g.strokeRect(header + (double) hoverCol * cell - sx + 2, header + (double) hoverRow * cell - sy + 2, cell - 4, cell - 4);
        }
        if (isFocused() && cursorRow >= 0 && cursorCol >= 0) {   // UXD § 9 : anneau ambre 3 px, ardoise 1 px dedans
            double x = header + (double) cursorCol * cell - sx, y = header + (double) cursorRow * cell - sy;
            g.setStroke(Theme.AMBER);
            g.setLineWidth(3);
            g.strokeRect(x + 1.5, y + 1.5, cell - 3, cell - 3);
            g.setStroke(Theme.SLATE);
            g.setLineWidth(1);
            g.strokeRect(x + 3.5, y + 3.5, cell - 7, cell - 7);
        }
        g.restore();
        drawHeaders(g, w, h, sx, sy, c0, c1, r0, r1);
    }

    /** Numéros fixes ; sous 24 px par case, une colonne sur 5 seulement (sinon les nombres se chevauchent). */
    private void drawHeaders(GraphicsContext g, double w, double h, double sx, double sy, int c0, int c1, int r0, int r1) {
        if (header == 0) {
            return;
        }
        int cell = geometry.cell();
        Theme.Cells colors = Theme.cells();
        g.setFill(colors.background());
        g.fillRect(0, 0, w, header);
        g.fillRect(0, 0, header, h);
        g.setFill(colors.text());
        g.setFont(Font.font(Math.min(12, Math.max(10, cell * 0.45))));
        g.setTextBaseline(VPos.CENTER);
        g.save();
        g.beginPath();
        g.rect(header, 0, w - header, header);
        g.clip();
        g.setTextAlign(TextAlignment.CENTER);
        for (int c = c0; c <= c1; c++) {
            if (cell >= 24 || c == 0 || (c + 1) % 5 == 0) {
                g.fillText(Integer.toString(c + 1), header + (double) c * cell - sx + cell / 2.0, header / 2.0);
            }
        }
        g.restore();
        g.save();
        g.beginPath();
        g.rect(0, header, header, h - header);
        g.clip();
        g.setTextAlign(TextAlignment.RIGHT);
        for (int r = r0; r <= r1; r++) {
            if (cell >= 14 || r == 0 || (r + 1) % 5 == 0) {
                g.fillText("L" + (r + 1), header - 4, header + (double) r * cell - sy + cell / 2.0);
            }
        }
        g.restore();
    }

    private static double clamp(double v, double max) {
        return Math.max(0, Math.min(max, v));
    }
}
