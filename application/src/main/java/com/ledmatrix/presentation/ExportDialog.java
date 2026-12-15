package com.ledmatrix.presentation;

import com.ledmatrix.application.usecase.ExportedFiles;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.HardwareProfile;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;

/**
 * Étape 4 : export pour le montage de l'équipe (d'après la maquette 10 de Tasse ; SCR-10).
 * Depuis le 15 déc. (décision de l'utilisatrice), un seul nom donne un fichier par mémoire du
 * montage (« nom_U4.bin » et « nom_U5.bin » pour celui de l'équipe) ; les textes viennent de son profil.
 * Le dialogue rappelle ce que contiennent les fichiers, avertit d'un motif tout éteint (MSG-12),
 * refuse un motif qui ne tient pas sur le panneau, demande avant de remplacer (MSG-17), puis
 * affiche le succès (MSG-05) et « Ouvrir le dossier ». L'écriture passe par ExportBinaryUseCase.
 */
final class ExportDialog extends Dialog<ExportedFiles> {

    private ExportedFiles exported;

    ExportDialog(WorkspaceModel model, Path initialFolder, Consumer<Path> openFolder) {
        HardwareProfile hardware = model.hardware();
        setTitle(Texts.get("export.title"));
        setHeaderText(Texts.get("export.header", "title", Texts.get("export.title"), "files", HardwareTexts.header(hardware)));
        ButtonType exportType = new ButtonType(Texts.get("export.export"), ButtonBar.ButtonData.OK_DONE);
        ButtonType openType = new ButtonType(Texts.get("export.openFolder"), ButtonBar.ButtonData.LEFT);
        getDialogPane().getButtonTypes().addAll(Dialogs.CANCEL, exportType);

        TextField name = new TextField(model.suggestedBaseName());
        Label suffix = new Label(HardwareTexts.suffixes(hardware));
        suffix.getStyleClass().addAll("binaire", "suffixe");
        HBox.setHgrow(name, Priority.ALWAYS);
        TextField folder = new TextField(initialFolder.toString());
        folder.setEditable(false);
        HBox.setHgrow(folder, Priority.ALWAYS);
        Button browse = new Button(Texts.get("export.browse"));
        browse.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        suffix.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        setResizable(true);
        browse.setOnAction(e -> {
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle(Texts.get("export.folder"));
            File current = new File(folder.getText());
            if (current.isDirectory()) {
                chooser.setInitialDirectory(current);
            }
            File chosen = chooser.showDialog(getDialogPane().getScene().getWindow());
            if (chosen != null) {
                folder.setText(chosen.getAbsolutePath());
            }
        });

        Label summary = new Label();
        summary.getStyleClass().add("binaire");
        List<OperationError> warnings = model.exportWarnings();
        Label warning = new Label(warnings.isEmpty() ? "" : Dialogs.MESSAGES.message(warnings.getFirst()));
        warning.getStyleClass().add("message-avertissement");
        warning.setManaged(!warnings.isEmpty());
        warning.setVisible(!warnings.isEmpty());
        Label result = new Label();
        result.setManaged(false);
        result.setVisible(false);
        Dialogs.wrap(summary, warning, result);
        Help.tip(suffix, Texts.get("export.suffix.tip"));
        Help.tip(browse, Texts.get("export.browse.tip"));

        VBox content = new VBox(8, Help.titled(new Label(Texts.get("export.names")), Help.bubble(HardwareTexts.convention(hardware))),
                new HBox(8, name, suffix), new Label(Texts.get("export.folder")),
                new HBox(8, folder, browse), summary, warning, result);
        content.setPadding(new Insets(8));
        content.setPrefWidth(540);
        getDialogPane().setContent(content);

        Node exportButton = getDialogPane().lookupButton(exportType);
        // Le motif tient-il sur le panneau ? Sinon : message, et « Exporter » reste grisé.
        boolean exportable;
        try {
            summary.setText(model.isAnimated()
                    ? HardwareTexts.describeAnimation(model.rows(), model.columns(), model.frameCount(), model.adapted())
                    : HardwareTexts.describe(model.rows(), model.columns(), model.adapted()));
            exportable = true;
        } catch (OperationException ex) {
            summary.setText(HardwareTexts.sizes(model.rows(), model.columns(), hardware));
            fail(result, Dialogs.MESSAGES.message(ex.error()));
            exportable = false;
        }
        exportButton.setDisable(!exportable);
        final boolean canExport = exportable;
        name.textProperty().addListener((o, a, t) -> exportButton.setDisable(!canExport || t.isBlank()));
        exportButton.addEventFilter(ActionEvent.ACTION, e -> {
            e.consume();   // le dialogue reste ouvert pour afficher le résultat
            String base = name.getText().strip();
            if (base.toLowerCase().endsWith(".bin")) {
                base = base.substring(0, base.length() - 4);
            }
            Path destination;
            List<Path> targets;
            try {
                destination = Path.of(folder.getText());
                targets = model.exportTargets(destination, base);
            } catch (IllegalArgumentException ex) {   // InvalidPathException en est une
                fail(result, Texts.get("export.invalidName"));
                Dialogs.fit(this);
                return;
            }
            List<Path> existing = targets.stream().filter(Files::exists).toList();
            if (!existing.isEmpty() && !Dialogs.confirm(getDialogPane().getScene().getWindow(), Texts.get("export.replaceFiles"),
                    Texts.count("export.exist", existing.size(), "names", names(existing)),
                    Texts.get("dialog.replace"))) {
                return;
            }
            try {
                ExportedFiles files = model.export(destination, base);
                exported = files;
                result.setText(success(files, hardware));
                result.getStyleClass().setAll("label", "encadre-succes");
                result.setManaged(true);
                result.setVisible(true);
                warning.setManaged(false);
                warning.setVisible(false);
                getDialogPane().getButtonTypes().setAll(openType, Dialogs.CLOSE);
                Dialogs.fit(this);
                ((Button) getDialogPane().lookupButton(openType)).addEventFilter(ActionEvent.ACTION, ev -> {
                    ev.consume();
                    openFolder.accept(files.paths().getFirst().toAbsolutePath().getParent());
                });
            } catch (OperationException ex) {
                fail(result, Dialogs.MESSAGES.message(ex.error()));
            }
            Dialogs.fit(this);
        });
        setResultConverter(b -> exported);
    }

    /** MSG-05, puis la mémoire à programmer avec chaque fichier. */
    private static String success(ExportedFiles files, HardwareProfile hardware) {
        StringBuilder text = new StringBuilder(Texts.count("export.success", files.paths().size())).append('\n');
        for (int i = 0; i < files.paths().size(); i++) {
            text.append(Texts.get("export.success.file", "name", files.paths().get(i).getFileName(),
                    "component", hardware.memories().get(i).component())).append('\n');
        }
        return text + Texts.count("export.success.bytes", files.paths().size(), "bytes", HardwareTexts.thousands(files.bytesPerFile()));
    }

    private static String names(List<Path> files) {
        return String.join(" " + Texts.get("export.and") + " ", files.stream().map(p -> Texts.get("export.fileName", "name", p.getFileName())).toList());
    }

    private static void fail(Label result, String message) {
        result.setText(message);
        result.getStyleClass().setAll("label", "message-erreur");
        result.setManaged(true);
        result.setVisible(true);
    }
}
