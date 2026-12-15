package com.ledmatrix.presentation;

import javafx.geometry.Insets;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** « Aide et raccourcis clavier » (maquette 12 de Tasse), ouverte par F1. */
final class HelpDialog extends Dialog<Void> {

    private static final String[][] SHORTCUTS = {
            {"Nouvelle matrice", "Ctrl + N"}, {"Ouvrir un projet", "Ctrl + O"}, {"Enregistrer", "Ctrl + S"},
            {"Enregistrer sous", "Ctrl + Maj + S"}, {"Exporter en .bin", "Ctrl + E"}, {"Annuler", "Ctrl + Z"},
            {"Rétablir", "Ctrl + Y"}, {"Zoom avant / arrière", "Ctrl + + / -"}, {"Se déplacer dans la grille", "Flèches"},
            {"Appliquer l'outil", "Espace / Entrée"}, {"Basculer / Allumer / Éteindre", "B / A / E"}, {"Afficher cette aide", "F1"}};

    HelpDialog() {
        setTitle("Aide et raccourcis clavier");
        setHeaderText("Aide et raccourcis clavier\nGuide rapide pour créer votre motif LED et l'exporter en .bin.");
        getDialogPane().getButtonTypes().add(new ButtonType("Fermer", javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE));

        VBox how = new VBox(8, title("Comment fonctionne l'application ?"),
                step("1. Choisir la matrice", "Indiquez le nombre de lignes et de colonnes de votre panneau LED (8 × 8 par défaut)."),
                step("2. Créer votre motif", "Cliquez directement sur les cases, choisissez un modèle prêt dans la Bibliothèque ou tapez un mot court dans Texte."),
                step("3. Vérifier et exporter", "Contrôlez le rendu lumineux dans l'aperçu sombre, puis cliquez sur « Exporter le fichier .bin » pour obtenir le fichier prêt à copier."));
        how.setPrefWidth(340);

        GridPane table = new GridPane(24, 6);
        table.addRow(0, header("Action"), header("Raccourci"));
        for (int i = 0; i < SHORTCUTS.length; i++) {
            Label key = new Label(SHORTCUTS[i][1]);
            key.getStyleClass().add("binaire");
            table.addRow(i + 1, new Label(SHORTCUTS[i][0]), key);
        }
        VBox keys = new VBox(8, title("Raccourcis clavier"), table);
        HBox content = new HBox(24, how, keys);
        content.setPadding(new Insets(8));
        getDialogPane().setContent(content);
        setResizable(true);
    }

    private static Label title(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("titre-panneau");
        return l;
    }

    private static Label header(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("secondaire");
        return l;
    }

    private static VBox step(String title, String text) {
        Label t = new Label(title);
        t.getStyleClass().add("titre-ligne");
        Label d = new Label(text);
        d.setWrapText(true);
        d.getStyleClass().add("secondaire");
        VBox box = new VBox(4, t, d);
        box.getStyleClass().add("carte-etape");
        return box;
    }
}
