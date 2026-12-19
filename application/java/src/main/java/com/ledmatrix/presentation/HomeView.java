package com.ledmatrix.presentation;

import com.ledmatrix.application.port.RecentProject;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.Pattern;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Accueil SCR-01 (maquette du 16 déc. 2026) : « Nouveau motif », « Ouvrir un projet » et les projets récents
 * (D-19) avec leur vignette. Le chemin et la date, absents de la maquette, sont dans l'infobulle.
 */
final class HomeView extends BorderPane {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMMM yyyy 'à' HH:mm", Locale.FRENCH);
    private static final int THUMBNAIL = 44;
    private static final double COLUMN_WIDTH = 420;
    private static final double MARGIN = 48;
    private static final double ROW_INSET = 10;
    private static final double ROW_HEIGHT = 64;

    private final WorkspaceModel model;
    private final Consumer<Path> onOpenRecent;
    private final VBox recentList = new VBox(4);

    HomeView(WorkspaceModel model, Runnable onNew, Runnable onOpen, Consumer<Path> onOpenRecent) {
        this.model = model;
        this.onOpenRecent = onOpenRecent;

        Label title = new Label(LedMatrixApp.NAME);
        title.getStyleClass().add("titre-accueil");
        Label purpose = new Label("Dessinez, animez et exportez\nvos enseignes LED de pharmacie.");
        purpose.getStyleClass().add("accroche");
        Button newButton = new Button("Nouveau motif");
        newButton.getStyleClass().addAll("primaire", "grand");
        newButton.setOnAction(e -> onNew.run());
        Button openButton = new Button("Ouvrir un projet");
        openButton.getStyleClass().add("grand");
        openButton.setOnAction(e -> onOpen.run());
        HBox actions = new HBox(12, newButton, openButton);
        Label recentTitle = new Label("Projets récents");
        recentTitle.getStyleClass().add("secondaire");

        // Seule la liste défile : le titre et les boutons restent toujours visibles.
        ScrollPane scroll = new ScrollPane(recentList);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setMinHeight(ROW_HEIGHT);

        VBox column = new VBox(title, purpose, actions, recentTitle, scroll);
        VBox.setMargin(purpose, new Insets(8, 0, 0, 0));
        VBox.setMargin(actions, new Insets(28, 0, 0, 0));
        VBox.setMargin(recentTitle, new Insets(44, 0, 8, 0));
        VBox.setMargin(scroll, new Insets(0, 0, 0, -ROW_INSET));   // les vignettes s'alignent sur le titre
        for (Region fixed : List.of(title, purpose, actions, recentTitle)) {
            fixed.setMinHeight(Region.USE_PREF_SIZE);
        }
        column.setAlignment(Pos.CENTER_LEFT);
        column.setMinWidth(COLUMN_WIDTH);
        column.setMaxWidth(COLUMN_WIDTH);
        column.setPrefWidth(COLUMN_WIDTH);

        // Texte et enseigne forment un seul bloc, centré dans la fenêtre, sur le même axe horizontal.
        HBox content = new HBox(column);
        content.setAlignment(Pos.CENTER);
        content.spacingProperty().bind(Bindings.createDoubleBinding(
                () -> Math.clamp(getWidth() * 0.07, 48.0, 128.0), widthProperty()));
        column.maxHeightProperty().bind(heightProperty().subtract(2 * MARGIN));
        sign().ifPresent(sign -> {
            var side = Bindings.createDoubleBinding(() -> PharmacySign.wholeLeds(Math.min(Math.min(576, getWidth() * 0.36), Math.min(
                    getWidth() - 2 * MARGIN - COLUMN_WIDTH - content.getSpacing(), getHeight() - 2 * MARGIN))),
                    widthProperty(), heightProperty(), content.spacingProperty());
            sign.prefWidthProperty().bind(side);
            sign.minWidthProperty().bind(side);
            sign.prefHeightProperty().bind(side);
            sign.maxHeightProperty().bind(side);
            content.getChildren().add(sign);
        });
        setCenter(content);
    }

    /** Enseigne animée, faite avec la police et la bibliothèque de l'application ; sans elles, l'accueil reste utilisable. */
    private Optional<PharmacySign> sign() {
        try {
            return Optional.of(new PharmacySign(model.sign("PHARMACIE"),
                    Stream.of("gelule", "coeur", "mortier", "flacon").map(id -> model.libraryPattern("pharmacie/" + id)).toList()));
        } catch (OperationException e) {
            return Optional.empty();
        }
    }

    void refresh() {
        recentList.getChildren().clear();
        for (RecentProject p : model.recentProjects()) {
            recentList.getChildren().add(row(p));
        }
        if (recentList.getChildren().isEmpty()) {
            Label empty = new Label("Aucun projet récent. Vos motifs apparaîtront ici après leur premier enregistrement.");
            empty.getStyleClass().add("secondaire");
            Dialogs.wrap(empty);
            empty.setPadding(new Insets(0, 0, 0, ROW_INSET));
            recentList.getChildren().add(empty);
        }
    }

    private Button row(RecentProject p) {
        String file = p.path().getFileName().toString();
        Label name = new Label(file.endsWith(WorkspaceModel.PROJECT_EXTENSION)
                ? file.substring(0, file.length() - WorkspaceModel.PROJECT_EXTENSION.length()) : file);
        name.getStyleClass().add("titre-ligne");
        Label size = new Label(p.rows() + " × " + p.columns());
        size.getStyleClass().add("secondaire");
        StackPane picture = new StackPane();
        picture.setMinSize(THUMBNAIL, THUMBNAIL);
        picture.setPrefSize(THUMBNAIL, THUMBNAIL);
        picture.setAlignment(Pos.CENTER_LEFT);
        model.recentPattern(p.path()).ifPresentOrElse(pattern -> picture.getChildren().add(thumbnail(pattern)),
                () -> size.setText("Fichier introuvable ou illisible"));
        size.setMinWidth(Region.USE_PREF_SIZE);
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox line = new HBox(14, picture, name, space, size);
        line.setAlignment(Pos.CENTER_LEFT);
        Button b = new Button();
        b.setGraphic(line);
        line.prefWidthProperty().bind(b.widthProperty().subtract(2 * ROW_INSET));
        b.setMinWidth(0);
        b.setPrefHeight(ROW_HEIGHT);
        b.setMaxWidth(Double.MAX_VALUE);
        b.getStyleClass().add("ligne-recente");
        b.setAccessibleText("Ouvrir " + name.getText() + ", " + size.getText());
        b.setTooltip(new Tooltip(p.path() + "\n" + WHEN.format(p.openedAt().atZone(ZoneId.systemDefault()))));
        b.setOnAction(e -> onOpenRecent.accept(p.path()));
        return b;
    }

    private static MatrixCanvas thumbnail(Pattern pattern) {
        MatrixCanvas canvas = new MatrixCanvas();
        canvas.drawCells(MatrixCanvas.Grid.of(pattern), THUMBNAIL, 8);
        return canvas;
    }
}
