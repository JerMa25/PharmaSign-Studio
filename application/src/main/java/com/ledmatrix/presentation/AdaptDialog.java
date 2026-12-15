package com.ledmatrix.presentation;

import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.presentation.WorkspaceModel.Placement;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;

/**
 * SCR-08 « Adapter un motif » (maquette 8 de Tasse ; UXD § 4.3) : Centrer, Placer en haut à gauche,
 * Passer la matrice à la taille du motif, Annuler ; en cas de recadrage, les LED perdues sont annoncées.
 */
final class AdaptDialog extends Dialog<Placement> {

    AdaptDialog(WorkspaceModel model, Pattern source) {
        MatrixConfiguration from = source.matrixConfiguration();
        MatrixConfiguration to = model.matrix();
        boolean smaller = from.rows() <= to.rows() && from.columns() <= to.columns();
        setTitle("Adapter un motif à la matrice");
        setHeaderText("Adapter un motif à la matrice\nLe motif sélectionné (" + from.rows() + " × " + from.columns() + ") "
                + (smaller ? "est plus petit que" : "ne tient pas dans") + " votre matrice (" + to.rows() + " × " + to.columns() + ").");
        ButtonType apply = new ButtonType("Appliquer", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, apply);

        ToggleGroup group = new ToggleGroup();
        RadioButton center = option(group, "Centrer le motif", "Place le motif au milieu de la matrice " + to.rows() + " × " + to.columns() + ".", Placement.CENTER);
        RadioButton topLeft = option(group, "Placer en haut à gauche", "Aligne le motif sur la ligne L1, colonne C1.", Placement.TOP_LEFT);
        RadioButton resize = option(group, "Changer la matrice pour " + from.rows() + " × " + from.columns(),
                "Redimensionne la grille actuelle pour correspondre exactement au motif.", Placement.RESIZE_MATRIX);
        Label lost = new Label();
        Dialogs.wrap(lost);
        setResizable(true);
        lost.getStyleClass().add("message-avertissement");
        group.selectedToggleProperty().addListener((o, a, t) -> {
            int n = t == null ? 0 : model.ledsLostByPlacement(source, (Placement) t.getUserData());
            lost.setText(n == 0 ? "" : "Attention : " + n + (n > 1 ? " LED allumées seront coupées." : " LED allumée sera coupée."));
            Dialogs.fit(this);
        });
        center.setSelected(true);
        Label intro = new Label("Choisissez comment positionner le motif dans votre grille, ou adaptez la taille de la matrice.");
        intro.setWrapText(true);
        VBox content = new VBox(10, intro, new Label("Options d'adaptation"), center, topLeft, resize, lost);
        content.setPadding(new Insets(8));
        content.setPrefWidth(480);
        getDialogPane().setContent(content);
        setResultConverter(b -> b == apply && group.getSelectedToggle() != null ? (Placement) group.getSelectedToggle().getUserData() : null);
    }

    private static RadioButton option(ToggleGroup group, String title, String description, Placement value) {
        RadioButton r = new RadioButton(title + "\n" + description);
        r.setToggleGroup(group);
        r.setUserData(value);
        Dialogs.wrap(r);
        return r;
    }
}
