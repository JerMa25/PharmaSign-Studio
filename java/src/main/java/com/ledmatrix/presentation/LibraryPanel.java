package com.ledmatrix.presentation;

import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternCategory;
import com.ledmatrix.domain.PatternSummary;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import javafx.scene.Group;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.transform.Scale;
import javafx.stage.Window;
import javafx.util.StringConverter;

/**
 * Bibliothèque (CMP-04, SCR-05), sous le champ de texte : une liste de catégories et des images ; un clic charge
 * le motif dans la grille. Le nom de chaque image est dans son infobulle (demande de l'utilisatrice, 16 déc.
 * 2026 : moins d'écritures). « Pharmacie », « Enseignes qui défilent » et « Pharmacie animée » d'abord, puis les 30 motifs de l'UXD D-16.
 * Le dialogue SCR-08 reste accessible par « Placer autrement… ».
 */
final class LibraryPanel extends VBox {

    private final WorkspaceModel model;
    private final Window owner;
    private final ComboBox<PatternCategory> categories = new ComboBox<>();
    private final Consumer<String> onLoaded;
    /** Vrai : l'image se pose après le motif ; faux : elle le remplace. */
    private final BooleanSupplier adding;
    private static final PatternCategory ANIMATED = new PatternCategory("animations", "Pharmacie animée", "Motifs et textes déjà animés");

    /** Largeur d'une vignette d'enseigne : 2 pixels par LED jusqu'à 107 colonnes. */
    private static final int BANNER = 214;
    private static final double TILES_IN_SMALL_WINDOW = 186;

    private String selected;
    /** Dernier motif chargé, pour « Placer autrement ». */
    private Pattern loaded;
    private final Button adapt = new Button("Placer autrement…");
    private final FlowPane tiles = new FlowPane(8, 8);
    private final ToggleGroup group = new ToggleGroup();
    private final VBox errorBox = new VBox(8);

    /** @param onLoaded prévenu après chaque chargement, avec le texte du motif, ou null pour un dessin */
    LibraryPanel(WorkspaceModel model, Window owner, BooleanSupplier adding, Consumer<String> onLoaded) {
        super(8);
        this.model = model;
        this.owner = owner;
        this.onLoaded = onLoaded;
        this.adding = adding;
        categories.setMaxWidth(Double.MAX_VALUE);
        categories.setAccessibleText("Catégorie de motifs");
        categories.setVisibleRowCount(10);
        categories.setConverter(new StringConverter<>() {
            @Override
            public String toString(PatternCategory c) {
                return c == null ? "" : c.name();
            }

            @Override
            public PatternCategory fromString(String s) {
                return null;   // liste non modifiable
            }
        });
        categories.valueProperty().addListener((o, a, c) -> showCategory());
        Dialogs.keepOneSelected(group);
        tiles.setPrefWrapLength(250);
        ScrollPane scroll = new ScrollPane(tiles);
        scroll.setFitToWidth(true);
        scroll.setMinHeight(120);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        // les vignettes remplissent la largeur disponible 
        tiles.prefWrapLengthProperty().bind(scroll.widthProperty().subtract(18));
        errorBox.getStyleClass().add("encadre-erreur");
        getChildren().addAll(categories, scroll, adapt);
        adapt.setMaxWidth(Double.MAX_VALUE);
        adapt.setOnAction(e -> adapt());
        refreshAdapt();
    }

    /** Remplit la liste au premier affichage ; ensuite, ne fait rien sauf « Réessayer » après une panne. */
    void load() {
        if (!categories.getItems().isEmpty()) {
            return;
        }
        try {
            List<PatternCategory> all = new ArrayList<>(model.libraryCategories());
            all.add(Math.min(2, all.size()), ANIMATED);
            getChildren().remove(errorBox);
            categories.getItems().setAll(all);
            categories.setValue(all.getFirst());
        } catch (OperationException e) {
            unavailable(e);
        }
    }

    void matrixChanged() {
        refreshAdapt();
    }

    /** Maquette 14, cas 5 : bibliothèque inaccessible ; dessin et texte restent possibles. */
    private void unavailable(OperationException e) {
        Label title = new Label("Bibliothèque inaccessible");
        title.getStyleClass().add("message-erreur");
        Label text = new Label(Dialogs.MESSAGES.message(e.error()));
        text.setWrapText(true);
        Button retry = new Button("Réessayer");
        retry.setOnAction(a -> {
            categories.getItems().clear();
            load();
        });
        errorBox.getChildren().setAll(title, text, retry);
        if (!getChildren().contains(errorBox)) {
            getChildren().addFirst(errorBox);
        }
        tiles.getChildren().clear();
    }

    private void showCategory() {
        tiles.getChildren().clear();
        PatternCategory c = categories.getValue();
        if (c == null) {
            return;
        }
        try {
            if (c == ANIMATED) {
                AnimatedStart.PHARMACY.forEach(a -> tiles.getChildren().add(tile(a)));
                return;
            }
            var patterns = model.libraryPatterns(c.id());
            if (patterns.isEmpty()) {   // maquette 14, cas 4
                Label empty = new Label("Aucun motif dans « " + c.name() + " ».");
                empty.getStyleClass().add("secondaire");
                tiles.getChildren().add(empty);
                return;
            }
            for (PatternSummary s : patterns) {
                tiles.getChildren().add(tile(s));
            }
        } catch (OperationException e) {
            unavailable(e);
        }
    }

    private ToggleButton tile(PatternSummary s) {
        Pattern p = model.libraryPattern(s.id());
        if (p.matrixConfiguration().columns() > model.hardware().panelColumns()) {
            return tile(s.id(), p, AnimatedStart.banner(s.name(), s.id()));
        }
        return tile(s.id(), p, s.name(), () -> {
            if (adding.getAsBoolean()) {
                model.addLibraryPattern(p);
                loaded = null;
            } else {
                model.loadLibraryPattern(p);
                loaded = p;
            }
            onLoaded.accept(null);
        });
    }

    private ToggleButton tile(AnimatedStart start) {
        return tile("animation/" + start.name(), model.thumbnail(start), start);
    }

    private ToggleButton tile(String id, Pattern picture, AnimatedStart start) {
        return tile(id, picture, start.name(), () -> {
            if (adding.getAsBoolean()) {
                model.add(start);
            } else {
                model.start(start);
            }
            loaded = null;
            onLoaded.accept(start.text());
        });
    }

    /** Un clic charge le motif dans la grille ; « Annuler » revient en arrière. */
    private ToggleButton tile(String id, Pattern picture, String caption, Runnable load) {
        MatrixCanvas thumb = new MatrixCanvas();
        boolean banner = picture.matrixConfiguration().columns() > 64;   // enseigne : vignette sur toute la largeur
        thumb.drawCells(MatrixCanvas.Grid.of(picture), banner ? BANNER : 64, 8);
        ToggleButton b = new ToggleButton();
        if (thumb.getWidth() > TILES_IN_SMALL_WINDOW) {   // entière même dans une fenêtre de 1024 pixels
            double scale = TILES_IN_SMALL_WINDOW / thumb.getWidth();
            thumb.getTransforms().add(new Scale(scale, scale));
        }
        b.setGraphic(new Group(thumb));
        b.setTooltip(Dialogs.tooltip(caption));
        b.setToggleGroup(group);
        b.setSelected(id.equals(selected));
        b.getStyleClass().add("vignette");
        b.setAccessibleText("Charger " + caption);
        b.setOnAction(e -> {
            selected = id;
            try {
                load.run();
            } catch (OperationException ex) {
                Dialogs.error(owner, "Chargement impossible", ex);
            }
            refreshAdapt();
        });
        return b;
    }

    /** « Placer autrement » n'a de sens que si le motif chargé n'a pas la taille de la matrice. */
    private void refreshAdapt() {
        boolean useful = loaded != null && model.hasPattern() && model.needsAdaptation(loaded);
        adapt.setVisible(useful);
        adapt.setManaged(useful);
    }

    /** SCR-08 : coin haut gauche, centré, ou matrice à la taille du motif. */
    private void adapt() {
        AdaptDialog dialog = new AdaptDialog(model, loaded);
        dialog.initOwner(owner);
        dialog.showAndWait().ifPresent(placement -> {
            try {
                model.placeLibraryPattern(loaded, placement);
            } catch (OperationException e) {
                Dialogs.error(owner, "Chargement impossible", e);
            }
            refreshAdapt();
        });
    }
}
