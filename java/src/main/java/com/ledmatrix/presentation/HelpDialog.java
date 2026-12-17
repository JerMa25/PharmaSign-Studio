package com.ledmatrix.presentation;

import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/** SCR-12 « Aide et raccourcis » (maquette du 16 déc. 2026 ; raccourcis du tableau 15 de l'UXD), ouverte par F1. */
final class HelpDialog extends Dialog<Void> {

    private static final String[][] SHORTCUTS = {
            {"Nouveau", "Ctrl+N"}, {"Ouvrir", "Ctrl+O"}, {"Enregistrer", "Ctrl+S"}, {"Enregistrer sous", "Ctrl+Maj+S"},
            {"Exporter", "Ctrl+E"}, {"Annuler / Rétablir", "Ctrl+Z / Ctrl+Y"}, {"Effacer la grille", "Ctrl+Suppr"},
            {"Zoom", "Ctrl+plus, Ctrl+moins, Ctrl+0"}, {"Basculer la cellule", "Espace ou Entrée"},
            {"Barre d'état", "F6"}, {"Quitter", "Ctrl+Q"}};

    HelpDialog() {
        getDialogPane().getButtonTypes().add(new ButtonType("Fermer", ButtonBar.ButtonData.CANCEL_CLOSE));
        Dialogs.style(this, LedMatrixApp.NAME + " — Aide et raccourcis");
        GridPane table = new GridPane(160, 14);
        for (int i = 0; i < SHORTCUTS.length; i++) {
            Label action = new Label(SHORTCUTS[i][0]);
            action.setStyle("-fx-font-weight: bold;");
            table.addRow(i, action, new Label(SHORTCUTS[i][1]));
        }
        Label note = new Label("Binaire : un bit par LED, 1 = allumée, ligne après ligne. "
                + "Sous Linux, l'application ne fonctionne pas avec un lecteur d'écran.");
        Dialogs.wrap(note);
        VBox content = new VBox(20, new Label("1 Matrice → 2 Motif → 3 Vérifier → 4 Exporter"), table, note);
        content.setPadding(new Insets(8));
        content.setPrefWidth(700);
        getDialogPane().setContent(content);
    }
}
