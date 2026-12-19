package com.ledmatrix.presentation;

import com.ledmatrix.application.validation.ErrorMessages;
import com.ledmatrix.application.validation.OperationException;
import java.util.Locale;
import java.util.Optional;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;

/** Boîtes de dialogue communes. Les textes d'erreur viennent TOUJOURS de C12 (ErrorMessages, MSG-xx). */
final class Dialogs {

    static final ErrorMessages MESSAGES = new ErrorMessages(Locale.FRENCH);

    /** Réponse au dialogue « Modifications non enregistrées » (SCR-11). */
    enum UnsavedChoice { SAVE, DISCARD, CANCEL }

    /** « Annuler », en français quelle que soit la langue du système. */
    static final ButtonType CANCEL = new ButtonType("Annuler", ButtonBar.ButtonData.CANCEL_CLOSE);

    private Dialogs() {
    }

    /**
     * Présentation commune (maquettes du 16 déc. 2026) : titre en grand, pas d'icône, boutons à droite dans
     * le même ordre sur tous les systèmes (Annuler d'abord, action principale en dernier), largeur naturelle.
     */
    static void style(javafx.scene.control.Dialog<?> dialog, String title) {
        dialog.setTitle(title);
        dialog.setHeaderText(title);
        dialog.setGraphic(null);
        dialog.setResizable(true);
        if (dialog instanceof Alert && dialog.getDialogPane().getContentText() != null) {
            // Le texte d'un Alert est coupé par « … » dès qu'il passe sur deux lignes : on le pose nous-mêmes
            javafx.scene.control.Label text = new javafx.scene.control.Label(dialog.getDialogPane().getContentText());
            wrap(text);
            text.setPrefWidth(480);
            dialog.getDialogPane().setContent(text);
        }
        if (dialog.getDialogPane().lookup(".button-bar") instanceof ButtonBar bar) {
            bar.setButtonOrder("L+CUNYXBIOAR");
            bar.getButtons().forEach(b -> ButtonBar.setButtonUniformSize(b, false));
        }
    }

    /** Infobulle rapide : elle porte le nom des boutons qui n'ont qu'une image. */
    static javafx.scene.control.Tooltip tooltip(String text) {
        javafx.scene.control.Tooltip t = new javafx.scene.control.Tooltip(text);
        t.setShowDelay(javafx.util.Duration.millis(250));
        return t;
    }

    /** Un groupe de boutons dont un reste toujours enfoncé : recliquer sur le choix actif ne l'annule pas. */
    static void keepOneSelected(javafx.scene.control.ToggleGroup group) {
        group.selectedToggleProperty().addListener((o, old, now) -> {
            if (now == null && old != null && group.getToggles().contains(old)) {
                group.selectToggle(old);
            }
        });
    }

    /**
     * Texte sur plusieurs lignes qui garde toute sa hauteur : sans cela, JavaFX coupe le texte
     * par « … » quand la place manque (constaté sur les messages d'erreur des dialogues).
     */
    static void wrap(javafx.scene.control.Labeled... labels) {
        for (var l : labels) {
            l.setWrapText(true);
            l.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        }
    }

    /**
     * Réajuste la fenêtre d'un dialogue déjà ouvert après l'apparition d'un message : sinon le message
     * et les boutons sortent de la fenêtre (constaté après un export réussi).
     */
    static void fit(javafx.scene.control.Dialog<?> dialog) {
        var scene = dialog.getDialogPane().getScene();
        if (scene != null && scene.getWindow() != null) {
            dialog.getDialogPane().requestLayout();
            scene.getWindow().sizeToScene();
        }
    }

    static void error(Window owner, String title, OperationException e) {
        alert(owner, Alert.AlertType.ERROR, title, MESSAGES.message(e.error()));
    }

    static void alert(Window owner, Alert.AlertType type, String title, String text) {
        Alert a = new Alert(type, text, ButtonType.OK);
        a.initOwner(owner);
        style(a, title);
        a.showAndWait();
    }

    static boolean confirm(Window owner, String title, String text, String okLabel) {
        ButtonType ok = new ButtonType(okLabel, ButtonBar.ButtonData.OK_DONE);
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, text, CANCEL, ok);
        a.initOwner(owner);
        style(a, title);
        return a.showAndWait().filter(ok::equals).isPresent();
    }

    /** MSG-10 (UXD) et maquette 11 : Enregistrer, Ne pas enregistrer, Annuler. */
    static UnsavedChoice unsaved(Window owner, String documentName) {
        ButtonType save = new ButtonType("Enregistrer", ButtonBar.ButtonData.YES);
        ButtonType discard = new ButtonType("Ne pas enregistrer", ButtonBar.ButtonData.NO);
        Alert a = new Alert(Alert.AlertType.WARNING,
                "Enregistrer les modifications de « " + documentName + " » avant de fermer ?", CANCEL, discard, save);
        a.initOwner(owner);
        style(a, "Modifications non enregistrées");
        Optional<ButtonType> r = a.showAndWait();
        if (r.isEmpty() || r.get() == CANCEL) {
            return UnsavedChoice.CANCEL;
        }
        return r.get() == save ? UnsavedChoice.SAVE : UnsavedChoice.DISCARD;
    }
}
