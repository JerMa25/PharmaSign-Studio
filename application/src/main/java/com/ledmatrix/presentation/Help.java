package com.ledmatrix.presentation;

import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.util.Duration;

/**
 * Aide contextuelle (UXD D-22) : l'interface montre l'essentiel, les explications sont dans des bulles.
 *
 * <ul>
 *   <li>{@link #tip} : infobulle d'un contrôle (action et raccourci), au survol.</li>
 *   <li>{@link #bubble} : bouton « ? » à côté d'un titre. Il s'ouvre au survol, au clic, et au clavier
 *       (Tab puis Espace ou Entrée) : l'aide ne dépend pas de la souris (WCAG 2.2, critère 1.4.13 :
 *       la bulle reste affichée tant que le pointeur ou le focus est dessus, et Échap la ferme).</li>
 * </ul>
 *
 * Les couleurs viennent des jetons de theme.css (classe {@code .tooltip}), dans les deux thèmes.
 */
final class Help {

    /** Délai avant l'ouverture au survol : assez court pour être utile, assez long pour ne pas gêner. */
    static final Duration SHOW_DELAY = Duration.millis(400);
    /** Durée d'affichage au survol : le temps de lire trois ou quatre lignes. */
    static final Duration SHOW_DURATION = Duration.seconds(30);
    private static final double MAX_WIDTH = 360;

    private Help() {
    }

    static Tooltip tooltip(String text) {
        Tooltip t = new Tooltip(text);
        t.setWrapText(true);
        t.setMaxWidth(MAX_WIDTH);
        t.setShowDelay(SHOW_DELAY);
        t.setShowDuration(SHOW_DURATION);
        t.setHideDelay(Duration.millis(200));
        return t;
    }

    /** Infobulle d'un contrôle ; le même texte complète sa description pour les lecteurs d'écran. */
    static <T extends Control> T tip(T control, String text) {
        control.setTooltip(tooltip(text));
        if (control.getAccessibleHelp() == null) {
            control.setAccessibleHelp(text);
        }
        return control;
    }

    static Tab tip(Tab tab, String text) {
        tab.setTooltip(tooltip(text));
        return tab;
    }

    /** Bouton « ? » qui ouvre une bulle d'aide. */
    static Button bubble(String text) {
        Button b = new Button("?");
        b.getStyleClass().add("bulle-aide");
        b.setFocusTraversable(true);
        Tooltip t = tooltip(text);
        b.setTooltip(t);
        b.setAccessibleText(Texts.get("help.bubble.accessible"));
        b.setAccessibleHelp(text);
        b.setOnAction(e -> {
            if (t.isShowing()) {
                t.hide();
            } else {
                Point2D at = b.localToScreen(0, b.getHeight() + 4);
                if (at != null) {
                    t.show(b, at.getX(), at.getY());
                }
            }
        });
        b.focusedProperty().addListener((o, was, focused) -> {
            if (!focused) {
                t.hide();
            }
        });
        return b;
    }

    /** Change le texte d'une bulle (aide qui dépend du montage ou de la vitesse). */
    static void setText(Button bubble, String text) {
        bubble.getTooltip().setText(text);
        bubble.setAccessibleHelp(text);
    }

    /** Titre suivi de son bouton « ? ». */
    static HBox titled(Node title, Button bubble) {
        HBox row = new HBox(6, title, bubble);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /** Titre de panneau suivi de son bouton « ? ». */
    static HBox titled(String title, String help) {
        Label l = new Label(title);
        l.getStyleClass().add("titre-panneau");
        return titled(l, bubble(help));
    }
}
