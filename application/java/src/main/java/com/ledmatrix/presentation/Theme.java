package com.ledmatrix.presentation;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.paint.Color;

/**
 * Couleurs dessinées dans les Canvas (un Canvas ne lit pas le CSS) : thème sombre, le seul
 * de l'application, et teinte des LED de l'aperçu. Valeurs : prototype et Design System v2 de Tasse (16 déc. 2026).
 * Le reste des couleurs est dans theme.css.
 */
final class Theme {

    /** Teintes de l'aperçu (D-20 du prototype). Elles ne changent que l'affichage, jamais le fichier .bin. */
    enum Tint {
        GREEN("Vert", "#18F400", "#0E5B00"),
        RED("Rouge", "#FF2B2B", "#7A0601"),
        ORANGE("Orange", "#FEAC01", "#965802"),
        BLUE("Bleu", "#7070FF", "#09018B");

        private final String label;
        final Color on;
        final Color off;

        Tint(String label, String on, String off) {
            this.label = label;
            this.on = Color.web(on);
            this.off = Color.web(off);
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** @param on cellule allumée ; border : contour des cellules éteintes ; text : numéros en bordure */
    record Cells(Color background, Color on, Color border, Color text, Color hover) {
    }

    private static final Cells DARK = new Cells(Color.web("#0F172A"), Color.web("#93C5FD"), Color.web("#94A3B8"),
            Color.web("#CBD5E1"), Color.web("#F1F5F9"));

    static final Color LED_BACKGROUND = Color.web("#111827");
    static final Color AMBER = Color.web("#F59E0B");
    static final Color SLATE = Color.web("#111827");

    private static final ObjectProperty<Tint> TINT = new SimpleObjectProperty<>(Tint.GREEN);

    private Theme() {
    }

    static Cells cells() {
        return DARK;
    }

    static ObjectProperty<Tint> tint() {
        return TINT;
    }

    /** Prévient quand l'utilisateur change de teinte : les aperçus sont à redessiner. */
    static void onChange(Runnable redraw) {
        TINT.addListener((o, a, b) -> redraw.run());
    }
}
