// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
package com.ledmatrix.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Conversion texte → motif (C06 ; SDD § 5.3 : « découper le texte en code points ; rechercher chaque
 * glyphe ; composer une matrice logique ; adapter au canevas cible »).
 *
 * <p>Règles que le SDD laisse « à confirmer », reprises de l'UXD (propositions) :</p>
 * <ul>
 *   <li>D-09 : une colonne vide entre deux caractères ; texte centré verticalement ; aligné à gauche ;</li>
 *   <li>D-10 : un caractère absent de la police est remplacé par un espace (signalé par MSG-03, côté C12) ;</li>
 *   <li>D-02 (R-01) : un texte plus large que la matrice donne une BANDE de la largeur du texte,
 *       aux lignes de la matrice ; l'invariant cellules = lignes × colonnes est respecté.</li>
 * </ul>
 * <p>La limite de 256 colonnes (MSG-14) et les 7 lignes minimales (MSG-13) sont contrôlées avant,
 * par ConvertTextToPatternUseCase ; ici, une entrée impossible est simplement refusée.</p>
 */
public final class TextPatternConverterImpl implements TextPatternConverter {

    /** Une colonne vide entre deux caractères (D-09). */
    public static final int SPACING = 1;

    private final GlyphCatalogPort glyphs;

    public TextPatternConverterImpl(GlyphCatalogPort glyphs) {
        this.glyphs = Objects.requireNonNull(glyphs);
    }

    @Override
    public Pattern convert(TextInput input, MatrixConfiguration config) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(config, "config");
        if (input.isEmpty()) {
            throw new IllegalArgumentException("texte vide");
        }

        List<GlyphBitmap> bitmaps = new ArrayList<>();
        for (int cp : input.codePoints()) {
            bitmaps.add(bitmapOf(cp));
        }
        int width = bitmaps.stream().mapToInt(GlyphBitmap::width).sum() + SPACING * (bitmaps.size() - 1);
        int height = bitmaps.stream().mapToInt(GlyphBitmap::height).max().orElseThrow();
        if (config.rows() < height) {
            throw new IllegalArgumentException("la matrice a " + config.rows() + " lignes, le texte en demande " + height);
        }

        MatrixConfiguration target = new MatrixConfiguration(config.rows(), Math.max(config.columns(), width));
        Pattern pattern = new Pattern(UUID.randomUUID(), input.content(), PatternOrigin.TEXT, target, input.content());
        int top = (config.rows() - height) / 2;
        int left = 0;
        for (GlyphBitmap b : bitmaps) {
            for (int y = 0; y < b.height(); y++) {
                for (int x = 0; x < b.width(); x++) {
                    if (b.isOn(x, y)) {
                        pattern.setCellState(top + y, left + x, CellState.ON);
                    }
                }
            }
            left += b.width() + SPACING;
        }
        return pattern;
    }

    /** Glyphe du caractère ; à défaut celui de l'espace (D-10) ; à défaut une case vide 5 × 7. */
    private GlyphBitmap bitmapOf(int codePoint) {
        return glyphs.findGlyph(codePoint).filter(Glyph::hasBitmap)
                .or(() -> glyphs.findGlyph(' ').filter(Glyph::hasBitmap))
                .map(Glyph::bitmap)
                .orElseGet(() -> new GlyphBitmap(5, 7, new boolean[7][5]));
    }
}
