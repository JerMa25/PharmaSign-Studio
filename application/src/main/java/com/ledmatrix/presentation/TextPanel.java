package com.ledmatrix.presentation;

import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import java.util.List;
import java.util.stream.Collectors;
import javafx.animation.PauseTransition;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Onglet Texte (CMP-05, maquettes 6 et 14 de Tasse, complétées d'après l'UXD § 6.6) :
 * champ d'une ligne, compteur, conversion à la frappe après 300 ms et bouton « Convertir »,
 * caractères hors police signalés (MSG-03), erreurs MSG-04 / MSG-13 / MSG-14.
 *
 * <p>Écarts volontaires avec la maquette de Tasse : police 5 × 7 (D-09) et non « Compacte 5 × 3 » ;
 * « € » accepté (D-10) ; texte trop large → bande (D-02) au lieu d'un refus.</p>
 */
final class TextPanel extends VBox {

    private final WorkspaceModel model;
    private final TextField input = new TextField();
    private final Label counter = new Label();
    private final Label info = new Label();
    private final Label warnings = new Label();
    private final Label error = new Label();
    private final PauseTransition debounce = new PauseTransition(Duration.millis(300));

    TextPanel(WorkspaceModel model) {
        super(8);
        this.model = model;
        getStyleClass().add("panneau");
        input.setPromptText(Texts.get("text.prompt"));
        input.setAccessibleText(Texts.get("text.input"));
        counter.getStyleClass().add("secondaire");
        Label inputLabel = new Label(Texts.get("text.input"));
        inputLabel.setLabelFor(input);
        Button convert = Help.tip(new Button(Texts.get("text.convert")), Texts.get("text.convert.tip"));
        convert.getStyleClass().add("primaire");
        convert.setMaxWidth(Double.MAX_VALUE);
        convert.setOnAction(e -> convert(true));
        for (Label l : List.of(info, warnings, error)) {
            l.setWrapText(true);
            l.setManaged(false);
            l.setVisible(false);
        }
        info.getStyleClass().add("encadre-info");
        warnings.getStyleClass().add("message-avertissement");
        error.getStyleClass().add("message-erreur");

        debounce.setOnFinished(e -> convert(false));
        input.textProperty().addListener((o, a, text) -> {
            int n = (int) text.codePoints().count();
            counter.setText(Texts.count("text.counter", n));
            debounce.playFromStart();   // conversion à la frappe après 300 ms d'inactivité (CMP-05)
        });
        input.setOnAction(e -> convert(true));
        counter.setText(Texts.count("text.counter", 0));
        getChildren().addAll(Help.titled(inputLabel, Help.bubble(Texts.get("text.font"))), input, counter, convert, error, warnings, info);
    }

    /** La matrice a changé (nouvelle, ouverte, redimensionnée) : l'explication affichée n'est plus valable. */
    void matrixChanged() {
        show(info, null);
        show(error, null);
    }

    /** @param explicit vrai pour le bouton ou Entrée : un texte vide affiche alors MSG-04 */
    private void convert(boolean explicit) {
        debounce.stop();
        String text = input.getText();
        show(error, null);
        show(warnings, null);
        if (text.isEmpty() && !explicit) {
            show(info, null);
            return;
        }
        try {
            model.convertText(text);
            List<OperationError> w = model.textWarnings(text);
            show(warnings, w.isEmpty() ? null : w.stream().map(Dialogs.MESSAGES::message).distinct().collect(Collectors.joining("\n")));
            var m = model.matrix();
            info.setTooltip(model.isBand()
                    ? Help.tooltip(Texts.get("text.band.tip", "rows", m.rows(), "matrixColumns", m.columns())) : null);
            show(info, model.isBand()
                    ? Texts.get("text.band", "columns", model.columns(), "rows", m.rows(), "matrixColumns", m.columns())
                    : Texts.get("text.fits", "text", text, "rows", m.rows(), "columns", m.columns()));
        } catch (OperationException e) {
            show(info, null);
            show(error, Dialogs.MESSAGES.message(e.error()));
        }
    }

    private static void show(Label label, String text) {
        label.setText(text == null ? "" : text);
        label.setVisible(text != null);
        label.setManaged(text != null);
    }
}
