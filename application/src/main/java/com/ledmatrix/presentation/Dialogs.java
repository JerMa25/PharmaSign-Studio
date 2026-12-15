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

    /**
     * Boutons « Annuler » et « Fermer » écrits en français : ButtonType.CANCEL et ButtonType.CLOSE de
     * JavaFX prennent la langue du système (« Cancel », « Close » sur un système réglé en anglais).
     */
    static final ButtonType CANCEL = new ButtonType(Texts.get("dialog.cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
    static final ButtonType CLOSE = new ButtonType(Texts.get("dialog.close"), ButtonBar.ButtonData.CANCEL_CLOSE);

    private Dialogs() {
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
        a.setTitle(title);
        a.setHeaderText(title);
        a.showAndWait();
    }

    static boolean confirm(Window owner, String title, String text, String okLabel) {
        ButtonType ok = new ButtonType(okLabel, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType(Texts.get("dialog.cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, text, ok, cancel);
        a.initOwner(owner);
        a.setTitle(title);
        a.setHeaderText(title);
        return a.showAndWait().filter(ok::equals).isPresent();
    }

    /** MSG-10 (UXD) et maquette 11 : Enregistrer, Ne pas enregistrer, Annuler. */
    static UnsavedChoice unsaved(Window owner, String documentName) {
        ButtonType save = new ButtonType(Texts.get("dialog.save"), ButtonBar.ButtonData.YES);
        ButtonType discard = new ButtonType(Texts.get("dialog.discard"), ButtonBar.ButtonData.NO);
        ButtonType cancel = new ButtonType(Texts.get("dialog.cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert a = new Alert(Alert.AlertType.WARNING,
                Texts.get("dialog.unsaved.question", "name", documentName), save, discard, cancel);
        a.initOwner(owner);
        a.setTitle(Texts.get("dialog.unsaved"));
        a.setHeaderText(Texts.get("dialog.unsaved"));
        Optional<ButtonType> r = a.showAndWait();
        if (r.isEmpty() || r.get() == cancel) {
            return UnsavedChoice.CANCEL;
        }
        return r.get() == save ? UnsavedChoice.SAVE : UnsavedChoice.DISCARD;
    }
}
