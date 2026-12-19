package com.ledmatrix.presentation;

import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.HardwareAdaptedOutput;
import com.ledmatrix.domain.HardwareProfile;
import com.ledmatrix.domain.PlaybackComposer;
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
    private final Label flash = new Label(Texts.get("animation.flash"));
    private final Button speedHelp = Help.bubble("");
    private boolean updating;

    /**
     * @param guarded exécute une action et affiche son erreur éventuelle (MSG-xx)
     * @param playing vrai pendant la lecture de l'aperçu animé
     */
    AnimationPanel(WorkspaceModel model, Consumer<Runnable> guarded, BooleanProperty playing, Runnable editClock) {
        super(8);
        this.model = model;
        this.guarded = guarded;
        getStyleClass().add("panneau");

        var title = Help.titled(Texts.get("animation.frames"), Texts.get("animation.help"));
        count.getStyleClass().add("secondaire");

        list.setPrefHeight(220);
        list.setMinHeight(120);
        list.setAccessibleText(Texts.get("animation.frames"));
        list.setCellFactory(v -> new FrameCell());
        list.getSelectionModel().selectedIndexProperty().addListener((o, a, i) -> {
            if (!updating && i.intValue() >= 0) {
                guarded.accept(() -> model.selectFrame(i.intValue()));
            }
        });

        Button add = Help.tip(action(Texts.get("animation.add"), model::addFrame), Texts.get("animation.add.tip"));
        remove = Help.tip(action(Texts.get("animation.remove"), model::removeFrame), Texts.get("animation.remove.tip"));
        before = Help.tip(action(Texts.get("animation.before"), () -> model.moveFrame(-1)), Texts.get("animation.before.tip"));
        after = Help.tip(action(Texts.get("animation.after"), () -> model.moveFrame(+1)), Texts.get("animation.after.tip"));
        before.setAccessibleText(Texts.get("animation.before.accessible"));
        after.setAccessibleText(Texts.get("animation.after.accessible"));
        HBox move = new HBox(8, before, after);
        HBox.setHgrow(before, Priority.ALWAYS);
        HBox.setHgrow(after, Priority.ALWAYS);
        before.setMaxWidth(Double.MAX_VALUE);
        after.setMaxWidth(Double.MAX_VALUE);

        Label speedTitle = new Label(Texts.get("animation.speed"));
        speedTitle.getStyleClass().add("titre-panneau");
        Help.tip(automatic, Texts.get("animation.automatic.tip"));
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
        holdLabel.setLabelFor(hold);
        HBox holdBar = new HBox(8, holdLabel, hold, Help.bubble(Texts.get("animation.hold.help")));
        holdBar.setAlignment(Pos.CENTER_LEFT);
        speed.setWrapText(true);
        flash.setWrapText(true);
        flash.getStyleClass().add("message-avertissement");
        Help.tip(flash, Texts.get("animation.flash.tip"));
        Button clock = Help.tip(new Button(Texts.get("animation.clock")), Texts.get("animation.clock.tip"));
        clock.setOnAction(e -> editClock.run());
        clock.setMaxWidth(Double.MAX_VALUE);

        ToggleButton play = new ToggleButton(Texts.get("animation.play"));
        play.selectedProperty().bindBidirectional(playing);
        play.textProperty().bind(Bindings.when(playing)
                .then(Texts.get("animation.stop")).otherwise(Texts.get("animation.play")));
        play.setMaxWidth(Double.MAX_VALUE);
        play.setAccessibleText(Texts.get("animation.play.accessible"));
        Help.tip(play, Texts.get("animation.play.tip"));

        getChildren().addAll(title, count, list, add, remove, move, new Separator(), Help.titled(speedTitle, speedHelp),
                automatic, holdBar, speed, flash, clock, play);
        // Le panneau suit la hauteur visible : seule la liste rétrécit, les textes gardent toutes leurs lignes
        // et le panneau défile au besoin.
        for (Label l : new Label[] {count, holdLabel, speed, flash}) {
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
            Help.setText(speedHelp, Texts.get("animation.limits", "read", profile.imagesRead(), "duration",
                    profile.imageDuration().map(d -> Texts.get("animation.imageDuration", "seconds", HardwareTexts.duration(d)))
                            .orElse(Texts.get("animation.unknownDuration")))
                    + (steps > 1 ? " " + Texts.get("animation.maxHold", "max", maxHold, "steps", steps) : ""));
            boolean tooFast = false;
            try {
                HardwareAdaptedOutput output = model.adapted();
                speed.getStyleClass().setAll("label");
                if (steps > 1) {
                    // L'essentiel à l'écran ; la phrase complète (répétitions, images éteintes) dans la bulle.
                    speed.setText(HardwareTexts.speedShort(output));
                    String detail = model.isAnimated() ? HardwareTexts.speed(output)
                            : HardwareTexts.describe(model.rows(), model.columns(), output);
                    speed.setTooltip(Help.tooltip(model.isAnimated() ? detail : detail.substring(detail.indexOf('\n') + 1)));
                    tooFast = model.isAnimated() && HardwareTexts.stepDuration(output)
                            .map(d -> d.compareTo(PlaybackComposer.MIN_AUTOMATIC_STEP) < 0).orElse(false);
                } else {
                    speed.setText(Texts.get("animation.fixed"));
                    speed.setTooltip(null);
                }
            } catch (OperationException e) {
                speed.getStyleClass().setAll("label", "message-erreur");
                speed.setText(Dialogs.MESSAGES.message(e.error()));
                speed.setTooltip(null);
            }
            flash.setVisible(tooFast);
            flash.setManaged(tooFast);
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
