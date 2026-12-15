package com.ledmatrix.presentation;

import com.ledmatrix.application.port.RecentProject;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Accueil SCR-01 (maquettes 1 et 13 de Tasse) : « Nouveau motif », « Ouvrir un projet », le parcours
 * en 4 étapes et les projets récents (D-19 : chemin, badge de dimensions, date). Liste vide :
 * « Aucun projet récent » (maquette 13, cas 1).
 */
final class HomeView extends BorderPane {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.FRENCH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH);

    private final WorkspaceModel model;
    private final Runnable onNew;
    private final Runnable onOpen;
    private final Consumer<Path> onOpenRecent;
    private final VBox recentList = new VBox();
    private final Label recentCount = new Label();

    HomeView(WorkspaceModel model, Runnable onNew, Runnable onOpen, Consumer<Path> onOpenRecent) {
        this.model = model;
        this.onNew = onNew;
        this.onOpen = onOpen;
        this.onOpenRecent = onOpenRecent;

        Label title = new Label("Générateur de motifs LED");
        title.getStyleClass().add("titre-accueil");
        Label subtitle = new Label("Créez et exportez vos motifs en fichier .bin sans notion d'électronique.");
        subtitle.setWrapText(true);
        subtitle.getStyleClass().add("secondaire");
        Button newButton = new Button("Nouveau motif");
        newButton.getStyleClass().add("primaire");
        newButton.setMaxWidth(Double.MAX_VALUE);
        newButton.setOnAction(e -> onNew.run());
        Button openButton = new Button("Ouvrir un projet");
        openButton.setMaxWidth(Double.MAX_VALUE);
        openButton.setOnAction(e -> onOpen.run());
        Label steps = new Label("Parcours en 4 étapes\n1. Choisir la taille de la matrice\n2. Dessiner, charger un modèle ou convertir un texte\n"
                + "3. Vérifier l'aperçu LED et le tableau binaire\n4. Exporter le fichier .bin prêt à l'emploi");
        steps.getStyleClass().add("secondaire");
        steps.setWrapText(true);
        VBox left = new VBox(12, title, subtitle, newButton, openButton, steps);
        left.getStyleClass().addAll("carte", "panneau");
        left.setPrefWidth(360);

        Label recentTitle = new Label("Projets récents");
        recentTitle.getStyleClass().add("titre-panneau");
        recentCount.getStyleClass().add("secondaire");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        ScrollPane scroll = new ScrollPane(recentList);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(330);
        VBox right = new VBox(12, new HBox(recentTitle, spacer, recentCount), scroll);
        right.getStyleClass().add("carte");
        right.setPadding(new Insets(16));
        right.setPrefWidth(520);

        HBox cards = new HBox(24, left, right);
        cards.setAlignment(Pos.CENTER);
        cards.setFillHeight(false);   // maquette 1 : deux cartes compactes au centre
        setCenter(cards);
        Label status = new Label("Aucun projet ouvert");
        HBox bar = new HBox(status);
        bar.getStyleClass().add("barre-etat");
        setBottom(bar);
    }

    void refresh() {
        var recent = model.recentProjects();
        recentCount.setText(recent.size() + (recent.size() > 1 ? " projets enregistrés" : " projet enregistré"));
        recentList.getChildren().clear();
        if (recent.isEmpty()) {
            Label empty = new Label("Aucun projet récent\nVos prochains motifs apparaîtront ici dès leur premier enregistrement.");
            empty.setWrapText(true);
            empty.getStyleClass().add("secondaire");
            Button create = new Button("Nouveau motif");
            create.getStyleClass().add("primaire");
            create.setOnAction(e -> onNew.run());
            VBox box = new VBox(12, empty, create);
            box.setAlignment(Pos.CENTER);
            box.setPadding(new Insets(24));
            recentList.getChildren().add(box);
            return;
        }
        for (RecentProject p : recent) {
            recentList.getChildren().add(row(p));
        }
    }

    private Button row(RecentProject p) {
        Label name = new Label(p.path().getFileName().toString());
        name.getStyleClass().add("titre-ligne");
        Label path = new Label(p.path().toString());
        path.getStyleClass().add("secondaire");
        Label badge = new Label(p.rows() + " × " + p.columns());
        badge.getStyleClass().add("badge");
        Label date = new Label(when(p));
        date.getStyleClass().add("secondaire");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox content = new HBox(12, new VBox(2, name, path), spacer, badge, date);
        content.setAlignment(Pos.CENTER_LEFT);
        Button b = new Button();
        b.setGraphic(content);
        b.setMaxWidth(Double.MAX_VALUE);
        b.getStyleClass().add("ligne-recente");
        b.setAccessibleText("Ouvrir " + name.getText());
        b.setOnAction(e -> onOpenRecent.accept(p.path()));
        return b;
    }

    /** « Aujourd'hui, 14:20 », « Hier, 17:45 » ou « 08 déc. 2026 » (maquette 1). */
    private static String when(RecentProject p) {
        var local = p.openedAt().atZone(ZoneId.systemDefault());
        LocalDate today = LocalDate.now();
        if (local.toLocalDate().equals(today)) {
            return "Aujourd'hui, " + TIME.format(local);
        }
        if (local.toLocalDate().equals(today.minusDays(1))) {
            return "Hier, " + TIME.format(local);
        }
        return DAY.format(local);
    }
}
