package com.ledmatrix.presentation;

import java.util.Objects;
import javafx.scene.paint.Color;

/**
 * Couleurs de ce qui est dessiné sur un Canvas (grille de dessin, aperçu LED, vignettes), qui ne
 * passe pas par la feuille de style. Seule source de ces couleurs : les valeurs sont celles des
 * jetons du document UX (tableau 8, thèmes clair et sombre) et des teintes de LED (tableau 10).
 * Les mêmes jetons sont dans theme.css pour les contrôles.
 *
 * @param dark thème sombre du système
 * @param tint teinte des LED de l'aperçu
 * @param gridBackground fond de la grille et des numéros (couleur/fond-panneau)
 * @param cellOn case allumée (couleur/primaire)
 * @param cellOnText « 1 » écrit dans une case allumée (couleur/texte-sur-primaire)
 * @param cellOff case éteinte (couleur/fond)
 * @param cellBorder contour des cases (couleur/bordure)
 * @param headerText numéros de lignes et de colonnes (couleur/texte-secondaire)
 * @param focusOuter anneau extérieur de la case active, et cadre de la bande de texte (ambre)
 * @param focusInner anneau intérieur de la case active (ardoise ou nuit)
 * @param previewBackground fond de l'aperçu LED (couleur/aperçu-fond, sombre dans les deux thèmes)
 */
record Palette(boolean dark, LedTint tint, Color gridBackground, Color cellOn, Color cellOnText, Color cellOff,
               Color cellBorder, Color headerText, Color focusOuter, Color focusInner, Color previewBackground) {

    private static final Color AMBER = Color.web("#F59E0B");
    private static final Color PREVIEW = Color.web("#111827");

    Palette {
        Objects.requireNonNull(tint, "tint");
    }

    /** Palette d'un thème et d'une teinte de LED. */
    static Palette of(boolean dark, LedTint tint) {
        return dark
                ? new Palette(true, tint, Color.web("#1E293B"), Color.web("#93C5FD"), Color.web("#0F172A"),
                        Color.web("#0F172A"), Color.web("#94A3B8"), Color.web("#CBD5E1"), AMBER, Color.web("#0F172A"), PREVIEW)
                : new Palette(false, tint, Color.web("#F3F4F6"), Color.web("#1E3A5F"), Color.WHITE,
                        Color.WHITE, Color.web("#6B7280"), Color.web("#4B5563"), AMBER, Color.web("#111827"), PREVIEW);
    }

    /** LED allumée de l'aperçu. */
    Color ledOn() {
        return tint.on();
    }

    /** LED éteinte de l'aperçu. */
    Color ledOff() {
        return tint.off();
    }

    /** Rapport de contraste WCAG 2.2 (de 1:1 à 21:1) entre deux couleurs opaques. */
    static double contrast(Color a, Color b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** Luminance relative WCAG 2.2 (composantes sRGB linéarisées). */
    private static double luminance(Color c) {
        return 0.2126 * linear(c.getRed()) + 0.7152 * linear(c.getGreen()) + 0.0722 * linear(c.getBlue());
    }

    private static double linear(double v) {
        return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }
}
