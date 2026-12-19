package com.ledmatrix.presentation;

import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import java.util.List;
import java.util.stream.Collectors;
import javafx.animation.Animation;
import javafx.animation.PauseTransition;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Champ « Écrire un texte » (CMP-05, SCR-06, UXD § 6.6), toujours visible au-dessus des motifs. Conversion à la
 * frappe après 300 ms, ou par Entrée. Le reste n'apparaît que s'il sert : taille (texte saisi et 16 lignes au
 * moins, TC-14), compteur (près de la limite), caractères hors police (MSG-03), erreurs MSG-04 / 13 / 14.
 */
final class TextPanel extends VBox {

    private final WorkspaceModel model;
    private final TextField input = new TextField();
    private final Label counter = new Label();
    private final ToggleGroup sizes = new ToggleGroup();
    private final ToggleButton normal = new ToggleButton("Petit");
    private final ToggleButton doubled = new ToggleButton("Grand");
    private final HBox sizeBar = new HBox(4, normal, doubled);
    private final Label warnings = new Label();
    private final Label error = new Label();
    private final PauseTransition debounce = new PauseTransition(Duration.millis(300));
    /** Vrai pendant qu'on remplit le champ nous-mêmes : le texte est déjà dans la grille. */
    private boolean filling;
    /** Vrai : le texte s'écrit après le motif ; faux : il le remplace. */
    private final ReadOnlyBooleanProperty adding;

    TextPanel(WorkspaceModel model, ReadOnlyBooleanProperty adding) {
        super(8);
        this.model = model;
        this.adding = adding;
        input.promptTextProperty().bind(Bindings.when(adding).then("Ajouter un texte…").otherwise("Écrire un texte…"));
        adding.addListener((o, a, b) -> {   // ce qui est déjà écrit reste dans la grille ; le champ repart à vide
            model.endAddedText();
            showText(null);
        });
        input.setAccessibleText("Texte à afficher");
        counter.getStyleClass().add("secondaire");
        Dialogs.keepOneSelected(sizes);
        normal.setToggleGroup(sizes);
        doubled.setToggleGroup(sizes);
        normal.setSelected(true);
        for (ToggleButton b : List.of(normal, doubled)) {
            b.setOnAction(e -> {
                update();
                convert(false);
            });
        }
        Dialogs.wrap(warnings, error);
        warnings.getStyleClass().add("message-avertissement");
        error.getStyleClass().add("message-erreur");
        show(warnings, null);
        show(error, null);

        debounce.setOnFinished(e -> convert(false));
        input.textProperty().addListener((o, a, text) -> {
            update();
            if (!filling) {
                debounce.playFromStart();
            }
        });
        input.setOnAction(e -> {
            if (convert(true) && adding.get()) {   // Entrée : texte fini, le suivant s'écrira après lui
                model.endAddedText();
                fill("", false);
            }
        });
        visible(sizeBar, false);
        visible(counter, false);
        getChildren().addAll(input, sizeBar, counter, error, warnings);
    }

    /** Un motif vient d'être chargé : le champ montre son texte, ou se vide si c'est un dessin. */
    void showText(String text) {
        fill(text == null ? "" : text, false);
        show(warnings, null);
        show(error, null);
    }

    /** Pendant un ajout, le champ suit le motif : après « Annuler » ou une retouche, il ne montre que le texte en cours. */
    void refresh() {
        if (adding.get() && debounce.getStatus() != Animation.Status.RUNNING && !input.getText().equals(model.addedText())) {
            fill(model.addedText(), model.addedTextDoubled());
        }
    }

    private void fill(String text, boolean big) {
        debounce.stop();
        filling = true;
        try {
            sizes.selectToggle(big ? doubled : normal);
            input.setText(text);
        } finally {
            filling = false;
        }
    }

    private void update() {
        long length = input.getText().codePoints().count();
        int max = model.hasPattern() ? model.maxCharacters(doubled.isSelected()) : Integer.MAX_VALUE;
        visible(sizeBar, length > 0 && model.hasPattern() && model.canDoubleText());
        counter.setText(length + " / " + max + " caractères");
        visible(counter, length > max * 3L / 4);
    }

    /** La matrice a changé : la grande taille n'est peut-être plus possible. */
    void matrixChanged() {
        show(error, null);
        if (!model.canDoubleText()) {
            normal.setSelected(true);
        }
        update();
    }

    /**
     * @param explicit vrai pour Entrée : un texte vide affiche alors MSG-04
     * @return vrai si le texte est dans la grille
     */
    private boolean convert(boolean explicit) {
        debounce.stop();
        String text = input.getText();
        show(error, null);
        show(warnings, null);
        if (text.isEmpty() && (adding.get() || !explicit)) {
            if (adding.get()) {
                model.addText("", false);   // champ vidé : le motif revient comme avant l'ajout
            }
            return false;
        }
        try {
            if (adding.get()) {
                model.addText(text, doubled.isSelected());
            } else if (doubled.isSelected()) {
                model.convertTextDoubled(text);
            } else {
                model.convertText(text);
            }
            List<OperationError> w = model.textWarnings(text);
            show(warnings, w.isEmpty() ? null : w.stream().map(Dialogs.MESSAGES::message).distinct().collect(Collectors.joining("\n")));
            return true;
        } catch (OperationException e) {
            show(error, Dialogs.MESSAGES.message(e.error()));
            return false;
        }
    }

    private static void show(Label label, String text) {
        label.setText(text == null ? "" : text);
        visible(label, text != null);
    }

    private static void visible(Region r, boolean on) {
        r.setVisible(on);
        r.setManaged(on);
    }
}
