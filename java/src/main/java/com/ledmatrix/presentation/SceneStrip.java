package com.ledmatrix.presentation;

import com.ledmatrix.domain.AnimationEffect;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

/**
 * Les animations du fichier, dans l'ordre où elles se jouent (demande de l'utilisatrice, 16 déc. 2026), sous la
 * grille comme les diapositives d'un diaporama. Cliquer une vignette ouvre cette animation dans la grille.
 */
final class SceneStrip extends HBox {

    private static final int SIDE = 48;

    private final WorkspaceModel model;
    private final Runnable onSelected;
    private final HBox tiles = new HBox(4);
    private final Button add = new Button("+ Animation");
    private final Button remove = new Button();
    private final ToggleButton whole = new ToggleButton("Tout voir");

    /**
     * @param onSelected appelé quand on passe à une autre animation
     * @param onWhole    appelé quand « Tout voir » est enfoncé ou relâché
     */
    SceneStrip(WorkspaceModel model, Runnable onSelected, Runnable onWhole) {
        super(8);
        this.model = model;
        this.onSelected = onSelected;
        setAlignment(Pos.CENTER);
        setMinHeight(Region.USE_PREF_SIZE);
        add.setOnAction(e -> {
            model.addScene();
            selected();
        });
        add.setTooltip(Dialogs.tooltip("Ajouter une animation après celle-ci, dans le même fichier .bin"));
        remove.setGraphic(Icons.of(Icons.CLOSE));
        remove.getStyleClass().add("outil");
        remove.setAccessibleText("Supprimer cette animation");
        remove.setTooltip(Dialogs.tooltip("Supprimer cette animation"));
        remove.setOnAction(e -> {
            model.removeScene();
            selected();
        });
        whole.setTooltip(Dialogs.tooltip("Jouer toutes les animations à la suite, à la vitesse du montage"));
        whole.setOnAction(e -> onWhole.run());
        for (Region r : new Region[] {add, remove, whole}) {
            r.setMinWidth(Region.USE_PREF_SIZE);
        }
        getChildren().addAll(tiles, add, remove, whole);
    }

    private void selected() {
        showOne();
        onSelected.run();
    }

    /** Vrai si l'aperçu doit jouer toute la boucle. */
    boolean whole() {
        return whole.isSelected() && model.severalScenes();
    }

    /** L'aperçu revient à l'animation que l'on modifie. */
    void showOne() {
        whole.setSelected(false);
    }

    void refresh() {
        int n = model.severalScenes() ? model.sceneCount() : 0;
        while (tiles.getChildren().size() > n) {
            tiles.getChildren().removeLast();
        }
        while (tiles.getChildren().size() < n) {
            tiles.getChildren().add(tile(tiles.getChildren().size()));
        }
        for (int i = 0; i < n; i++) {
            ToggleButton b = (ToggleButton) tiles.getChildren().get(i);
            ((MatrixCanvas) b.getGraphic()).drawCells(MatrixCanvas.Grid.of(model.sceneThumbnail(i)), SIDE, 3);
            AnimationEffect effect = model.sceneEffect(i);
            String problem = model.sceneFits(i) ? "" : ", trop grande pour l'export";
            String name = "Animation " + (i + 1) + (effect == AnimationEffect.NONE ? "" : " : " + effect.label()) + problem;
            b.setText(i + 1 + (problem.isEmpty() ? "" : " ⚠"));
            b.setAccessibleText(name);
            b.getTooltip().setText(name);
            b.setSelected(i == model.currentScene());
        }
        for (Region r : new Region[] {remove, whole}) {
            r.setVisible(n > 0);
            r.setManaged(n > 0);
        }
        add.setVisible(model.sceneCount() < model.maxScenes());
        add.setManaged(add.isVisible());
    }

    private ToggleButton tile(int index) {
        ToggleButton b = new ToggleButton();
        b.setGraphic(new MatrixCanvas());
        b.setContentDisplay(ContentDisplay.LEFT);
        b.setTooltip(Dialogs.tooltip(""));
        b.getStyleClass().addAll("vignette", "animation");
        b.setOnAction(e -> {
            b.setSelected(true);
            boolean other = index != model.currentScene();
            model.selectScene(index);
            if (other || whole.isSelected()) {
                selected();
            }
        });
        return b;
    }
}
