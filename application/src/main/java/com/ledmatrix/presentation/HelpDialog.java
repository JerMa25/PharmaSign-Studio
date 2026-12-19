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

    /** Raccourcis : chaque nom désigne la clé help.shortcut.nom (action) et help.shortcut.nom.keys (touches). */
    private static final String[] SHORTCUTS = {
            "newMatrix", "open", "save", "saveAs", "export", "undo", "redo", "zoom", "move", "apply", "tools", "help"};

    HelpDialog() {
        setTitle(Texts.get("help.title"));
        setHeaderText(Texts.get("help.header", "title", Texts.get("help.title")));
        getDialogPane().getButtonTypes().add(new ButtonType(Texts.get("dialog.close"), javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE));

        VBox how = new VBox(8, title(Texts.get("help.how")),
                step(Texts.get("help.step1"), Texts.get("help.step1.text")),
                step(Texts.get("help.step2"), Texts.get("help.step2.text")),
                step(Texts.get("help.step3"), Texts.get("help.step3.text")));
        how.setPrefWidth(340);

        GridPane table = new GridPane(24, 6);
        table.addRow(0, header(Texts.get("help.action")), header(Texts.get("help.shortcut")));
        for (int i = 0; i < SHORTCUTS.length; i++) {
            Label key = new Label(Texts.get("help.shortcut." + SHORTCUTS[i] + ".keys"));
            key.getStyleClass().add("binaire");
            table.addRow(i + 1, new Label(Texts.get("help.shortcut." + SHORTCUTS[i])), key);
        }
        VBox keys = new VBox(8, title(Texts.get("help.shortcuts")), table);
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
