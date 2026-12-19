package com.ledmatrix.presentation;

import com.ledmatrix.application.validation.Dimensions;
import com.ledmatrix.presentation.WorkspaceModel.Anchor;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * SCR-09 « Dimensions » (maquette du 16 déc. 2026) : nouvelles valeurs, ancrage en haut à gauche (défaut)
 * ou au centre, et nombre de LED perdues annoncé AVANT de valider. Pas de seconde confirmation : le
 * changement est annulable (ERG-04).
 */
final class ResizeDialog extends Dialog<ResizeDialog.Choice> {

    record Choice(Dimensions size, Anchor anchor) {
    }

    private final WorkspaceModel model;
    private final ButtonType ok = new ButtonType("Valider", ButtonBar.ButtonData.OK_DONE);
    private final ToggleGroup anchors = new ToggleGroup();
    private final Label lost = new Label();
    private final DimensionFields fields;

    ResizeDialog(WorkspaceModel model) {
        this.model = model;
        getDialogPane().getButtonTypes().addAll(Dialogs.CANCEL, ok);
        Dialogs.style(this, "Dimensions");
        // Les lignes viennent de la matrice, pas de la bande : c'est la taille du panneau que l'on change
        fields = new DimensionFields(model, model.matrix().rows(), model.matrix().columns(), this::refresh);
        Dialogs.keepOneSelected(anchors);
        HBox anchorBar = new HBox(8, new Label("Ancrage"), anchor("Haut gauche", Anchor.TOP_LEFT), anchor("Centre", Anchor.CENTER));
        anchorBar.setAlignment(Pos.CENTER_LEFT);
        anchors.selectToggle(anchors.getToggles().getFirst());
        anchors.selectedToggleProperty().addListener((o, a, b) -> refresh());
        lost.getStyleClass().add("message-avertissement");
        Dialogs.wrap(lost);
        VBox content = new VBox(16, fields, anchorBar, lost);
        content.setPadding(new Insets(8));
        content.setPrefWidth(568);
        getDialogPane().setContent(content);
        refresh();
        setResultConverter(b -> b == ok ? fields.check().validValue().map(d -> new Choice(d, selectedAnchor())).orElse(null) : null);
    }

    private ToggleButton anchor(String text, Anchor value) {
        ToggleButton b = new ToggleButton(text);
        b.setUserData(value);
        b.setToggleGroup(anchors);
        return b;
    }

    private Anchor selectedAnchor() {
        return (Anchor) anchors.getSelectedToggle().getUserData();
    }

    private void refresh() {
        var result = fields.check();
        getDialogPane().lookupButton(ok).setDisable(!result.isValid());
        int n = result.validValue().map(d -> model.ledsLostByResize(d.rows(), d.columns(), selectedAnchor())).orElse(0);
        lost.setText(n == 0 ? "" : "⚠ " + n + (n > 1 ? " LED allumées sortent de la nouvelle grille et seront retirées."
                : " LED allumée sort de la nouvelle grille et sera retirée.") + " Vous pourrez annuler.");
        lost.setManaged(n > 0);
        lost.setVisible(n > 0);
        Dialogs.fit(this);
    }
}
