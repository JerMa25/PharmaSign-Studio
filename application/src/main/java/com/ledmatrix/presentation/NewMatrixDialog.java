package com.ledmatrix.presentation;

import com.ledmatrix.application.validation.Dimensions;
import com.ledmatrix.application.validation.ValidationResult;
import java.util.stream.Collectors;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/**
 * SCR-02 « Nouvelle matrice » (maquettes 2 et 13) : formats courants, taille personnalisée,
 * contrôle en direct par C12 (MSG-01, MSG-02) ; « Créer » désactivé tant que la saisie est invalide.
 * Le prototype de Tasse avait une liste déroulante et un TextInputDialog « 8x8 » : remplacés par la maquette.
 */
final class NewMatrixDialog extends Dialog<Dimensions> {

    private static final int[][] FORMATS = {{8, 8}, {8, 16}, {8, 32}, {16, 16}, {16, 32}, {32, 32}, {32, 64}};

    NewMatrixDialog(WorkspaceModel model, String title, int rows, int columns) {
        setTitle(title);
        setHeaderText(Texts.get("newMatrix.header", "title", title));
        ButtonType create = new ButtonType(Texts.get("newMatrix.create"), ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(Dialogs.CANCEL, create);

        TextField rowsField = new TextField(Integer.toString(rows));
        TextField colsField = new TextField(Integer.toString(columns));
        var limits = model.limits();
        Label rowsHelp = new Label(Texts.get("newMatrix.rowsRange", "min", limits.minRows(), "max", limits.maxRows()));
        Label colsHelp = new Label(Texts.get("newMatrix.columnsRange", "min", limits.minColumns(), "max", limits.maxColumns()));
        rowsHelp.getStyleClass().add("secondaire");
        colsHelp.getStyleClass().add("secondaire");
        CheckBox custom = Help.tip(new CheckBox(Texts.get("newMatrix.custom")), Texts.get("newMatrix.custom.tip"));
        Label summary = new Label();
        Label errors = new Label();
        errors.getStyleClass().add("message-erreur");
        Dialogs.wrap(errors, summary);
        setResizable(true);

        ToggleGroup group = new ToggleGroup();
        // Réactiver le format déjà choisi (Entrée, second clic) le garde enfoncé : la taille n'a pas changé.
        group.selectedToggleProperty().addListener((o, before, now) -> {
            if (now == null && before != null && !custom.isSelected()) {
                group.selectToggle(before);
            }
        });
        FlowPane formats = new FlowPane(8, 8);
        for (int[] f : FORMATS) {
            ToggleButton b = new ToggleButton(Texts.get("newMatrix.format", "rows", f[0], "columns", f[1], "leds", f[0] * f[1]));
            b.getStyleClass().add("format");
            b.setToggleGroup(group);
            b.setSelected(f[0] == rows && f[1] == columns);
            b.setOnAction(e -> {
                custom.setSelected(false);
                rowsField.setText(Integer.toString(f[0]));
                colsField.setText(Integer.toString(f[1]));
            });
            formats.getChildren().add(b);
        }
        custom.selectedProperty().addListener((o, a, on) -> {
            if (on) {
                group.selectToggle(null);
            }
        });
        rowsField.setOnKeyTyped(e -> custom.setSelected(true));
        colsField.setOnKeyTyped(e -> custom.setSelected(true));

        Runnable check = () -> {
            ValidationResult<Dimensions> r = model.validateDimensions(rowsField.getText(), colsField.getText());
            getDialogPane().lookupButton(create).setDisable(!r.isValid());
            errors.setText(r.errors().stream().map(Dialogs.MESSAGES::message).collect(Collectors.joining("\n")));
            summary.setText(r.validValue()
                    .map(d -> Texts.get("newMatrix.summary", "rows", d.rows(), "columns", d.columns(),
                            "leds", d.rows() * d.columns(), "bytes", d.rows() * ((d.columns() + 7) / 8)))
                    .orElse(""));
            Dialogs.fit(this);   // 1 ou 2 messages d'erreur : la fenêtre grandit au lieu de les couper
        };
        rowsField.textProperty().addListener((o, a, b) -> check.run());
        colsField.textProperty().addListener((o, a, b) -> check.run());

        GridPane fields = new GridPane(16, 4);
        fields.addRow(0, new Label(Texts.get("newMatrix.rows")), new Label(Texts.get("newMatrix.columns")));
        fields.addRow(1, rowsField, colsField);
        fields.addRow(2, rowsHelp, colsHelp);
        VBox content = new VBox(12, new Label(Texts.get("newMatrix.formats")), formats, custom, fields, errors, summary);
        content.setPadding(new Insets(8));
        content.setPrefWidth(640);
        getDialogPane().setContent(content);
        check.run();

        setResultConverter(button -> button == create
                ? model.validateDimensions(rowsField.getText(), colsField.getText()).validValue().orElse(null)
                : null);
    }
}
