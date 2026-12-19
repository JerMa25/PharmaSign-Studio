package com.ledmatrix.presentation;

import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.presentation.WorkspaceModel.Placement;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/**
 * SCR-08 « Adapter le motif » (maquette du 16 déc. 2026) : un bouton par choix et un aperçu du résultat.
 * L'aperçu montre « Centrer » puis suit le bouton survolé ou sélectionné au clavier ; les LED perdues
 * par un recadrage y sont annoncées.
 */
final class AdaptDialog extends Dialog<Placement> {

    private final WorkspaceModel model;
    private final Pattern source;
    private final MatrixCanvas preview = new MatrixCanvas();
    private final Label result = new Label();

    AdaptDialog(WorkspaceModel model, Pattern source) {
        this.model = model;
        this.source = source;
        MatrixConfiguration from = source.matrixConfiguration(), to = model.matrix();
        ButtonType topLeft = new ButtonType("Haut gauche", ButtonBar.ButtonData.OTHER);
        ButtonType resize = new ButtonType("Passer en " + from.rows() + " × " + from.columns(), ButtonBar.ButtonData.NO);
        ButtonType center = new ButtonType("Centrer", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(Dialogs.CANCEL, topLeft, resize, center);
        Dialogs.style(this, "Adapter le motif");
        follow(topLeft, Placement.TOP_LEFT);
        follow(resize, Placement.RESIZE_MATRIX);
        follow(center, Placement.CENTER);

        Dialogs.wrap(result);
        VBox content = new VBox(14, new Label("Le motif fait " + from.rows() + " × " + from.columns() + ", la matrice "
                + to.rows() + " × " + to.columns() + "."), preview, result);
        content.setPadding(new Insets(8));
        content.setPrefWidth(568);
        getDialogPane().setContent(content);
        show(Placement.CENTER);
        setResultConverter(b -> b == center ? Placement.CENTER : b == topLeft ? Placement.TOP_LEFT
                : b == resize ? Placement.RESIZE_MATRIX : null);
    }

    private void follow(ButtonType type, Placement placement) {
        var button = getDialogPane().lookupButton(type);
        button.hoverProperty().addListener((o, a, on) -> {
            if (on) {
                show(placement);
            }
        });
        button.focusedProperty().addListener((o, a, on) -> {
            if (on) {
                show(placement);
            }
        });
    }

    private void show(Placement placement) {
        preview.drawCells(MatrixCanvas.Grid.of(model.previewPlacement(source, placement)), 552, 11);
        int lost = model.ledsLostByPlacement(source, placement);
        String what = switch (placement) {
            case CENTER -> "motif centré";
            case TOP_LEFT -> "motif en haut à gauche";
            case RESIZE_MATRIX -> "la matrice prend la taille du motif";
        };
        result.setText("Aperçu : " + what + ", " + (lost == 0 ? "aucune LED perdue."
                : lost + (lost > 1 ? " LED allumées perdues." : " LED allumée perdue.")));
        result.getStyleClass().setAll("label", lost == 0 ? "secondaire" : "message-avertissement");
        Dialogs.fit(this);
    }
}
