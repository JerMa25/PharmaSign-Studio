package com.ledmatrix.presentation;

import com.ledmatrix.application.validation.DimensionValidator;
import com.ledmatrix.application.validation.Dimensions;
import com.ledmatrix.application.validation.ValidationResult;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Champs « Lignes » et « Colonnes » communs à SCR-02 et SCR-09 : bornes affichées sous chaque champ,
 * remplacées par l'erreur de C12 (MSG-01, MSG-02) quand la saisie est invalide.
 */
final class DimensionFields extends HBox {

    private final WorkspaceModel model;
    final TextField rows = new TextField();
    final TextField columns = new TextField();
    private final Label rowsHelp = new Label();
    private final Label columnsHelp = new Label();

    DimensionFields(WorkspaceModel model, int initialRows, int initialColumns, Runnable onChange) {
        super(16);
        this.model = model;
        set(initialRows, initialColumns);
        getChildren().addAll(field("Lignes", rows, rowsHelp), field("Colonnes", columns, columnsHelp));
        rows.textProperty().addListener((o, a, b) -> onChange.run());
        columns.textProperty().addListener((o, a, b) -> onChange.run());
    }

    private static VBox field(String title, TextField input, Label help) {
        Label label = new Label(title);
        label.setLabelFor(input);
        Dialogs.wrap(help);
        VBox box = new VBox(4, label, input, help);
        box.setPrefWidth(268);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    void set(int r, int c) {
        rows.setText(Integer.toString(r));
        columns.setText(Integer.toString(c));
    }

    /** Contrôle les deux champs et affiche l'aide ou l'erreur sous chacun. */
    ValidationResult<Dimensions> check() {
        var limits = model.limits();
        ValidationResult<Dimensions> result = model.validateDimensions(rows.getText(), columns.getText());
        show(result, DimensionValidator.ROWS, rows, rowsHelp, limits.minRows(), limits.maxRows());
        show(result, DimensionValidator.COLUMNS, columns, columnsHelp, limits.minColumns(), limits.maxColumns());
        return result;
    }

    private static void show(ValidationResult<Dimensions> result, String field, TextField input, Label help, int min, int max) {
        var error = result.errors().stream().filter(e -> field.equals(e.detail("field"))).findFirst();
        help.setText(error.map(e -> "⚠ " + Dialogs.MESSAGES.message(e)).orElse("entre " + min + " et " + max));
        help.getStyleClass().setAll("label", error.isPresent() ? "message-erreur" : "secondaire");
        input.getStyleClass().remove("invalide");
        if (error.isPresent()) {
            input.getStyleClass().add("invalide");
        }
    }
}
