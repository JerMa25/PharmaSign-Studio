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
        setTitle(Texts.get("adapt.title"));
        setHeaderText(Texts.get(smaller ? "adapt.header.smaller" : "adapt.header.larger", "title", Texts.get("adapt.title"),
                "fromRows", from.rows(), "fromColumns", from.columns(), "toRows", to.rows(), "toColumns", to.columns()));
        ButtonType apply = new ButtonType(Texts.get("adapt.apply"), ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(Dialogs.CANCEL, apply);

        ToggleGroup group = new ToggleGroup();
        RadioButton center = option(group, Texts.get("adapt.center"), Texts.get("adapt.center.help", "rows", to.rows(), "columns", to.columns()), Placement.CENTER);
        RadioButton topLeft = option(group, Texts.get("adapt.topLeft"), Texts.get("adapt.topLeft.help"), Placement.TOP_LEFT);
        RadioButton resize = option(group, Texts.get("adapt.resize", "rows", from.rows(), "columns", from.columns()),
                Texts.get("adapt.resize.help"), Placement.RESIZE_MATRIX);
        Label lost = new Label();
        Dialogs.wrap(lost);
        setResizable(true);
        lost.getStyleClass().add("message-avertissement");
        group.selectedToggleProperty().addListener((o, a, t) -> {
            int n = t == null ? 0 : model.ledsLostByPlacement(source, (Placement) t.getUserData());
            lost.setText(n == 0 ? "" : Texts.count("adapt.lost", n));
            Dialogs.fit(this);
        });
        center.setSelected(true);
        Label intro = new Label(Texts.get("adapt.intro"));
        intro.setWrapText(true);
        VBox content = new VBox(10, intro, new Label(Texts.get("adapt.options")), center, topLeft, resize, lost);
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
