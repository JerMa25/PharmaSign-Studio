package com.ledmatrix.presentation;

import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.HardwareAdaptedOutput;
import com.ledmatrix.domain.HardwareProfile;
import java.util.function.Consumer;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Separator;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory.IntegerSpinnerValueFactory;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Onglet « Animation » : les images de l'animation (la grille modifie l'image choisie), et la vitesse,
 * en images du circuit par étape. Une étape est une image de l'animation, ou une position d'un texte
 * qui défile. « Lire l'aperçu » joue le résultat dans l'aperçu LED, à la cadence du montage.
 */
final class AnimationPanel extends VBox {

    private final WorkspaceModel model;
    private final Consumer<Runnable> guarded;
    private final ListView<Integer> list = new ListView<>();
    private final Label count = new Label();
    private final Button remove;
    private final Button before;
    private final Button after;
    private final CheckBox automatic = new CheckBox(Texts.get("animation.automatic"));
    private final Spinner<Integer> hold = new Spinner<>(1, 256, 1);
    private final Label speed = new Label();
    private final Label limits = new Label();
    private boolean updating;

    /**
     * @param guarded exécute une action et affiche son erreur éventuelle (MSG-xx)
     * @param playing vrai pendant la lecture de l'aperçu animé
     */
    AnimationPanel(WorkspaceModel model, Consumer<Runnable> guarded, BooleanProperty playing) {
        super(8);
        this.model = model;
        this.guarded = guarded;
        getStyleClass().add("panneau");

        Label title = new Label(Texts.get("animation.frames"));
        title.getStyleClass().add("titre-panneau");
        count.getStyleClass().add("secondaire");
        Label help = hint(Texts.get("animation.help"));

        list.setPrefHeight(220);
        list.setMinHeight(120);
        list.setAccessibleText(Texts.get("animation.frames"));
        list.setCellFactory(v -> new FrameCell());
        list.getSelectionModel().selectedIndexProperty().addListener((o, a, i) -> {
            if (!updating && i.intValue() >= 0) {
                guarded.accept(() -> model.selectFrame(i.intValue()));
            }
        });

        Button add = action(Texts.get("animation.add"), model::addFrame);
        remove = action(Texts.get("animation.remove"), model::removeFrame);
        before = action(Texts.get("animation.before"), () -> model.moveFrame(-1));
        after = action(Texts.get("animation.after"), () -> model.moveFrame(+1));
        before.setAccessibleText(Texts.get("animation.before.accessible"));
        after.setAccessibleText(Texts.get("animation.after.accessible"));
        HBox move = new HBox(8, before, after);
        HBox.setHgrow(before, Priority.ALWAYS);
        HBox.setHgrow(after, Priority.ALWAYS);
        before.setMaxWidth(Double.MAX_VALUE);
        after.setMaxWidth(Double.MAX_VALUE);

        Label speedTitle = new Label(Texts.get("animation.speed"));
        speedTitle.getStyleClass().add("titre-panneau");
        automatic.setOnAction(e -> {
            if (!updating) {
                guarded.accept(() -> model.setImagesPerStep(automatic.isSelected() ? 0 : hold.getValue()));
            }
        });
        hold.setEditable(true);
        hold.setPrefWidth(100);
        hold.setAccessibleText(Texts.get("animation.hold.accessible"));
        hold.valueProperty().addListener((o, a, v) -> {
            if (!updating && v != null && !automatic.isSelected()) {
                guarded.accept(() -> model.setImagesPerStep(v));
            }
        });
        Label holdLabel = new Label(Texts.get("animation.hold"));
        holdLabel.setWrapText(true);
        holdLabel.setLabelFor(hold);
        VBox holdBar = new VBox(4, holdLabel, hold);
        speed.setWrapText(true);
        limits.setWrapText(true);
        limits.getStyleClass().add("secondaire");

        ToggleButton play = new ToggleButton(Texts.get("animation.play"));
        play.selectedProperty().bindBidirectional(playing);
        play.textProperty().bind(Bindings.when(playing)
                .then(Texts.get("animation.stop")).otherwise(Texts.get("animation.play")));
        play.setMaxWidth(Double.MAX_VALUE);
        play.setAccessibleText(Texts.get("animation.play.accessible"));

        getChildren().addAll(title, count, help, list, add, remove, move, new Separator(), speedTitle, automatic,
                holdBar, speed, limits, play);
        // Le panneau suit la hauteur visible : seule la liste rétrécit, les textes gardent toutes leurs lignes
        // et le panneau défile au besoin.
        for (Label l : new Label[] {count, help, holdLabel, speed, limits}) {
            l.setMinHeight(Region.USE_PREF_SIZE);
        }
        for (var node : new javafx.scene.control.Control[] {add, remove}) {
            node.setMaxWidth(Double.MAX_VALUE);
        }
    }

    private Button action(String text, Runnable run) {
        Button b = new Button(text);
        b.setOnAction(e -> guarded.accept(run));
        return b;
    }

    private static Label hint(String text) {
        Label l = new Label(text);
        l.setWrapText(true);
        l.getStyleClass().add("secondaire");
        return l;
    }

    /** Remet l'onglet à jour après un changement du modèle. */
    void refresh() {
        if (!model.hasPattern()) {
            return;
        }
        updating = true;
        try {
            int frames = model.frameCount();
            if (list.getItems().size() != frames) {
                list.setItems(FXCollections.observableArrayList(java.util.stream.IntStream.range(0, frames).boxed().toList()));
            } else {
                list.refresh();   // vignettes visibles redessinées (la liste ne dessine que celles-là)
            }
            list.getSelectionModel().select(model.frameIndex());
            count.setText(Texts.count("animation.count", frames, "shown", model.frameIndex() + 1));
            remove.setDisable(frames < 2);
            before.setDisable(model.frameIndex() == 0);
            after.setDisable(model.frameIndex() == frames - 1);

            HardwareProfile profile = model.hardware();
            int steps = model.playbackSteps().size();
            int maxHold = Math.max(1, profile.imagesRead() / Math.max(1, steps));
            ((IntegerSpinnerValueFactory) hold.getValueFactory()).setMax(maxHold);
            automatic.setSelected(model.imagesPerStep() == 0);
            hold.setDisable(model.imagesPerStep() == 0);
            if (model.imagesPerStep() > 0) {
                hold.getValueFactory().setValue(model.imagesPerStep());
            }
            limits.setText(Texts.get("animation.limits", "read", profile.imagesRead(), "duration",
                profile.imageDuration().map(d -> Texts.get("animation.imageDuration", "seconds", HardwareTexts.seconds(d)))
                        .orElse(Texts.get("animation.unknownDuration")))
                + (steps > 1 ? " " + Texts.get("animation.maxHold", "max", maxHold, "steps", steps) : ""));
            try {
                HardwareAdaptedOutput output = model.adapted();
                speed.getStyleClass().setAll("label");
                if (model.isAnimated()) {
                    speed.setText(HardwareTexts.speed(output));
                } else if (steps > 1) {   // défilement à la vitesse propre du montage : sa description, sans la ligne des tailles
                    String usual = HardwareTexts.describe(model.rows(), model.columns(), output);
                    speed.setText(usual.substring(usual.indexOf('\n') + 1));
                } else {
                    speed.setText(Texts.get("animation.fixed"));
                }
            } catch (OperationException e) {
                speed.getStyleClass().setAll("label", "message-erreur");
                speed.setText(Dialogs.MESSAGES.message(e.error()));
            }
        } finally {
            updating = false;
        }
    }

    /** Une ligne de la liste : vignette de l'image et son numéro. */
    private final class FrameCell extends ListCell<Integer> {
        private final MatrixCanvas thumb = new MatrixCanvas(true);
        private final Label label = new Label();
        private final HBox content = new HBox(8, thumb, label);

        FrameCell() {
            content.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(Integer index, boolean empty) {
            super.updateItem(index, empty);
            if (empty || index == null || !model.hasPattern() || index >= model.frameCount()) {
                setGraphic(null);
                setText(null);
                return;
            }
            var frame = model.frame(index);
            int size = Math.max(frame.matrixConfiguration().rows(), frame.matrixConfiguration().columns());
            thumb.drawLeds(MatrixCanvas.Grid.of(frame), Math.max(3, 64 / size));
            label.setText(Texts.get("animation.frame", "number", index + 1));
            setAccessibleText(Texts.get("animation.frame", "number", index + 1));
            setGraphic(content);
        }
    }

}
