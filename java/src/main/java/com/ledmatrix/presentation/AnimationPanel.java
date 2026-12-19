package com.ledmatrix.presentation;

import com.ledmatrix.domain.AnimationEffect;
import com.ledmatrix.domain.AnimationEffect.Family;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Animations (demande de l'utilisatrice, 16 déc. 2026), sous l'aperçu où on les voit jouer : quatre
 * familles d'effets, un bouton par effet. Cliquer un effet le choisit et le joue dans l'aperçu ; le survol ne change rien.
 */
final class AnimationPanel extends VBox {

    private final WorkspaceModel model;
    private final Runnable onChosen;
    private final ToggleGroup effectGroup = new ToggleGroup();
    private final ToggleGroup families = new ToggleGroup();
    private final FlowPane effects = new FlowPane(4, 4);
    private final ToggleButton none;
    private final Label note = new Label();
    private AnimationEffect shown = AnimationEffect.NONE;

    /** @param onChosen appelé à chaque clic sur un effet, même déjà choisi : il est rejoué */
    AnimationPanel(WorkspaceModel model, Runnable onChosen) {
        super(8);
        this.model = model;
        this.onChosen = onChosen;
        Label title = new Label("Animation");
        title.getStyleClass().add("titre-panneau");
        Dialogs.keepOneSelected(families);
        none = effect(AnimationEffect.NONE);
        HBox familyBar = new HBox(2);
        familyBar.setMinHeight(Region.USE_PREF_SIZE);
        for (Family f : Family.values()) {
            ToggleButton b = new ToggleButton(f.label());
            b.setUserData(f);
            b.setToggleGroup(families);
            b.getStyleClass().add("famille");
            b.setMinWidth(Region.USE_PREF_SIZE);
            familyBar.getChildren().add(b);
        }
        families.selectedToggleProperty().addListener((o, a, t) -> {
            if (t != null) {
                showFamily((Family) t.getUserData());
            }
        });
        ScrollPane scroll = new ScrollPane(effects);   // petite fenêtre : les effets défilent
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPrefHeight(3 * 32 + 2 * 4 + 2);   // 3 rangées : la hauteur ne change pas d'une famille à l'autre
        scroll.setMinHeight(68);
        note.getStyleClass().add("message-avertissement");
        Dialogs.wrap(note);
        getChildren().addAll(title, familyBar, scroll, note);
        families.selectToggle(families.getToggles().getFirst());
        refresh();
    }

    private void showFamily(Family family) {
        effects.getChildren().setAll(none);
        effectGroup.getToggles().removeIf(t -> t != none);
        for (AnimationEffect e : AnimationEffect.values()) {
            if (e.family() == family) {
                effects.getChildren().add(effect(e));
            }
        }
        selectCurrent();
    }

    private ToggleButton effect(AnimationEffect e) {
        ToggleButton b = new ToggleButton(e.label());
        b.setUserData(e);
        b.setToggleGroup(effectGroup);
        b.getStyleClass().add("effet");
        b.setTooltip(new Tooltip(e.description()));
        b.setAccessibleText(e.label() + ". " + e.description());
        b.setOnAction(a -> {
            model.setEffect(e);
            selectCurrent();
            onChosen.run();
        });
        return b;
    }

    /** Enfonce l'effet choisi ; aucun bouton si l'effet est dans une autre famille. */
    private void selectCurrent() {
        for (Toggle t : effectGroup.getToggles()) {
            t.setSelected(t.getUserData() == model.effect());
        }
    }

    void refresh() {
        if (shown != model.effect()) {   // chargement d'un modèle animé, annuler : on ouvre la bonne famille
            shown = model.effect();
            for (Toggle t : families.getToggles()) {
                if (t.getUserData() == shown.family()) {
                    families.selectToggle(t);
                }
            }
        }
        selectCurrent();
        boolean tooLong = model.hasPattern() && model.effectFallsBack();
        boolean tooFast = model.hasPattern() && model.tooFast();
        note.setText(tooFast ? "Texte long : il passera très vite, la boucle est partagée."
                : "Motif trop long pour cet effet : il défile.");
        note.setVisible(tooLong || tooFast);
        note.setManaged(tooLong || tooFast);
    }
}
