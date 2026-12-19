// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
// Note : le tableau du § 5.2.1 met aussi codePoint dans GlyphBitmap ; F-1 le place dans Glyph. On suit F-1.
package com.ledmatrix.domain;

/** Dessin d'un caractère (F-1) : pixels[y][x], y = ligne de haut en bas, x = colonne de gauche à droite. */
public final class GlyphBitmap {
    private final int width;
    private final int height;
    private final boolean[][] pixels;

    public GlyphBitmap(int width, int height, boolean[][] pixels) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("dimensions positives exigées");
        }
        if (pixels == null || pixels.length != height) {
            throw new IllegalArgumentException("pixels doit avoir height lignes");
        }
        this.pixels = new boolean[height][];
        for (int y = 0; y < height; y++) {
            if (pixels[y] == null || pixels[y].length != width) {
                throw new IllegalArgumentException("chaque ligne doit avoir width pixels");
            }
            this.pixels[y] = pixels[y].clone();
        }
        this.width = width;
        this.height = height;
    }

    public int width() { return width; }
    public int height() { return height; }

    public boolean isOn(int x, int y) {
        return pixels[y][x];
    }
}
