package com.ledmatrix.presentation;

import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternCategory;
import com.ledmatrix.domain.PatternSummary;
import com.ledmatrix.presentation.WorkspaceModel.Placement;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/**
 * Onglet Bibliothèque (CMP-04, maquettes 5 et 14 de Tasse) : catégories avec leur nombre de motifs,
 * vignettes (nom, badge de taille si elle diffère de la matrice), aperçu agrandi, « Charger dans la
 * grille » ; dialogue SCR-08 si la taille diffère ; états « catégorie vide » et « bibliothèque
 * indisponible » avec « Réessayer ». Contenu : les 30 motifs de l'UXD D-16 (et non les 4 de la maquette).
 */
final class LibraryPanel extends VBox {

    private final WorkspaceModel model;
    private final Window owner;
    private final ComboBox<PatternCategory> categories = new ComboBox<>();
    private final FlowPane tiles = new FlowPane(8, 8);
    private final ToggleGroup group = new ToggleGroup();
    private final VBox previewBox = new VBox(6);
    private final VBox errorBox = new VBox(8);

    LibraryPanel(WorkspaceModel model, Window owner) {
        super(8);
        this.model = model;
        this.owner = owner;
        getStyleClass().add("panneau");
        categories.setMaxWidth(Double.MAX_VALUE);
        categories.setCellFactory(l -> new CategoryCell());
        categories.setButtonCell(new CategoryCell());
        categories.setOnAction(e -> showCategory());
        tiles.setPrefWrapLength(250);
        ScrollPane scroll = new ScrollPane(tiles);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(260);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        // les vignettes remplissent la largeur disponible (2 par ligne dans un panneau étroit)
        tiles.prefWrapLengthProperty().bind(scroll.widthProperty().subtract(18));
        errorBox.getStyleClass().add("encadre-erreur");
        Help.tip(categories, Texts.get("library.category.tip"));
        getChildren().addAll(new Label(Texts.get("library.category")), categories,
                Help.titled(new Label(Texts.get("library.available")), Help.bubble(Texts.get("library.help"))), scroll, previewBox);
    }

    /** Recharge (à l'ouverture de l'onglet : la taille de la matrice a pu changer). */
    void reload() {
        try {
            PatternCategory selected = categories.getValue();
            categories.getItems().setAll(model.libraryCategories());
            categories.setValue(selected != null && categories.getItems().contains(selected) ? selected
                    : categories.getItems().isEmpty() ? null : categories.getItems().getFirst());
            getChildren().remove(errorBox);
            showCategory();
        } catch (OperationException e) {
            unavailable(e);
        }
    }

    /** La taille de la matrice a changé : les badges « taille différente » sont à recalculer. */
    void matrixChanged() {
        if (!categories.getItems().isEmpty()) {
            reload();
        }
    }

    /** Maquette 14, cas 5 : bibliothèque inaccessible ; dessin et texte restent possibles. */
    private void unavailable(OperationException e) {
        Label title = new Label(Texts.get("library.unavailable"));
        title.getStyleClass().add("message-erreur");
        Label text = new Label(Dialogs.MESSAGES.message(e.error()));
        text.setWrapText(true);
        Button retry = new Button(Texts.get("library.retry"));
        retry.setOnAction(a -> reload());
        errorBox.getChildren().setAll(title, text, retry);
        if (!getChildren().contains(errorBox)) {
            getChildren().addFirst(errorBox);
        }
        tiles.getChildren().clear();
        previewBox.getChildren().clear();
    }

    private void showCategory() {
        tiles.getChildren().clear();
        previewBox.getChildren().clear();
        PatternCategory c = categories.getValue();
        if (c == null) {
            return;
        }
        try {
            var patterns = model.libraryPatterns(c.id());
            if (patterns.isEmpty()) {   // maquette 14, cas 4
                Label empty = new Label(Texts.get("library.emptyCategory", "category", c.name()));
                empty.getStyleClass().add("secondaire");
                tiles.getChildren().add(empty);
                return;
            }
            for (PatternSummary s : patterns) {
                tiles.getChildren().add(tile(s));
            }
            ((ToggleButton) tiles.getChildren().getFirst()).fire();
        } catch (OperationException e) {
            unavailable(e);
        }
    }

    private ToggleButton tile(PatternSummary s) {
        Pattern p = model.libraryPattern(s.id());
        MatrixCanvas thumb = new MatrixCanvas(true);
        thumb.drawLeds(MatrixCanvas.Grid.of(p), Math.max(3, 40 / Math.max(p.matrixConfiguration().rows(), p.matrixConfiguration().columns())));
        Label name = new Label(s.name());
        VBox content = new VBox(4, thumb, name);
        if (model.needsAdaptation(p)) {   // UXD § 6.5 : badge pour une taille différente de la matrice
            Label badge = new Label(p.matrixConfiguration().rows() + " × " + p.matrixConfiguration().columns());
            badge.getStyleClass().add("badge");
            content.getChildren().add(badge);
        }
        content.setAlignment(Pos.CENTER);
        ToggleButton b = new ToggleButton();
        b.setGraphic(content);
        b.setToggleGroup(group);
        b.getStyleClass().add("vignette");
        b.setAccessibleText(s.name());
        b.setOnAction(e -> preview(s, p));
        return b;
    }

    private void preview(PatternSummary s, Pattern p) {
        MatrixCanvas big = new MatrixCanvas(true);
        big.drawLeds(MatrixCanvas.Grid.of(p), Math.max(4, 160 / Math.max(p.matrixConfiguration().rows(), p.matrixConfiguration().columns())));
        Label title = new Label(Texts.get("library.preview", "name", s.name()));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label size = new Label(p.matrixConfiguration().rows() + " × " + p.matrixConfiguration().columns());
        size.getStyleClass().add("secondaire");
        VBox canvasBox = new VBox(big);
        canvasBox.setAlignment(Pos.CENTER);
        canvasBox.getStyleClass().add("fond-led");
        Button load = Help.tip(new Button(Texts.get("library.load")), Texts.get("library.load.tip"));
        load.getStyleClass().add("primaire");
        load.setMaxWidth(Double.MAX_VALUE);
        load.setOnAction(e -> load(s));
        previewBox.getChildren().setAll(new HBox(title, spacer, size), canvasBox, load);
    }

    /** Charge le motif ; s'il n'a pas la taille de la matrice, SCR-08 demande comment l'adapter. */
    private void load(PatternSummary s) {
        try {
            Pattern p = model.libraryPattern(s.id());
            if (!model.needsAdaptation(p)) {
                model.placeLibraryPattern(p, Placement.TOP_LEFT);
                return;
            }
            AdaptDialog dialog = new AdaptDialog(model, p);
            dialog.initOwner(owner);
            dialog.showAndWait().ifPresent(placement -> {
                try {
                    model.placeLibraryPattern(p, placement);
                } catch (OperationException e) {
                    Dialogs.error(owner, Texts.get("library.loadFailed"), e);
                }
            });
        } catch (OperationException e) {
            Dialogs.error(owner, Texts.get("library.loadFailed"), e);
        }
    }

    private final class CategoryCell extends ListCell<PatternCategory> {
        @Override
        protected void updateItem(PatternCategory c, boolean empty) {
            super.updateItem(c, empty);
            if (empty || c == null) {
                setText(null);
                return;
            }
            int n;
            try {
                n = model.libraryPatterns(c.id()).size();
            } catch (OperationException e) {
                n = 0;
            }
            setText(c.name() + " (" + n + ")");   // maquette 5 : « Signalisation (6) »
        }
    }
}
