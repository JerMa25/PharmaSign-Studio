package com.ledmatrix.presentation;

import com.ledmatrix.application.validation.Dimensions;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

/**
 * SCR-02 « Nouvelle matrice » (maquette du 16 déc. 2026) : formats courants (D-03) ou taille personnalisée,
 * contrôle en direct par C12 ; « Créer » désactivé tant que la saisie est invalide (ERG-05).
 */
final class NewMatrixDialog extends Dialog<Dimensions> {

    private static final int[][] FORMATS = {{8, 8}, {8, 16}, {8, 32}, {16, 16}, {16, 32}, {32, 32}, {32, 64}};

    private final DimensionFields fields;

    NewMatrixDialog(WorkspaceModel model, int rows, int columns) {
        ButtonType create = new ButtonType("Créer", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(Dialogs.CANCEL, create);
        Dialogs.style(this, "Nouvelle matrice");

        ToggleGroup group = new ToggleGroup();
        Dialogs.keepOneSelected(group);
        ToggleButton custom = new ToggleButton("Personnalisée");
        custom.setToggleGroup(group);
        fields = new DimensionFields(model, rows, columns, () -> refresh(create));
        FlowPane formats = new FlowPane(8, 8);
        for (int[] f : FORMATS) {
            ToggleButton b = new ToggleButton(f[0] + " × " + f[1]);
            b.setToggleGroup(group);
            b.setSelected(f[0] == rows && f[1] == columns);
            b.setOnAction(e -> fields.set(f[0], f[1]));
            formats.getChildren().add(b);
        }
        formats.getChildren().add(custom);
        if (group.getSelectedToggle() == null) {
            custom.setSelected(true);
        }
        custom.setOnAction(e -> fields.rows.requestFocus());
        fields.rows.setOnKeyTyped(e -> custom.setSelected(true));
        fields.columns.setOnKeyTyped(e -> custom.setSelected(true));

        VBox content = new VBox(16, formats, fields);
        content.setPadding(new Insets(8));
        content.setPrefWidth(568);
        formats.setPrefWrapLength(552);
        getDialogPane().setContent(content);
        refresh(create);
        setResultConverter(button -> button == create ? fields.check().validValue().orElse(null) : null);
    }

    private void refresh(ButtonType create) {
        getDialogPane().lookupButton(create).setDisable(!fields.check().isValid());
        Dialogs.fit(this);   // un message d'erreur sur deux lignes : la fenêtre grandit au lieu de le couper
    }
}
