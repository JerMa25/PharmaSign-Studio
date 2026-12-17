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
 * Étape 4 : export pour le montage (SCR-10, maquette du 16 déc. 2026).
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
        ButtonType exportType = new ButtonType("Exporter", ButtonBar.ButtonData.OK_DONE);
        ButtonType closeType = new ButtonType("Fermer", ButtonBar.ButtonData.CANCEL_CLOSE);
        getDialogPane().getButtonTypes().addAll(Dialogs.CANCEL, exportType);
        Dialogs.style(this, "Exporter le fichier .bin");

        TextField name = new TextField(model.suggestedBaseName());
        Label suffix = new Label(HardwareTexts.suffixes(hardware));
        suffix.getStyleClass().addAll("binaire", "suffixe");
        HBox.setHgrow(name, Priority.ALWAYS);
        TextField folder = new TextField(initialFolder.toString());
        folder.setEditable(false);
        HBox.setHgrow(folder, Priority.ALWAYS);
        Button browse = new Button("Parcourir…");
        browse.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        suffix.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        browse.setOnAction(e -> {
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle("Dossier de destination");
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
        summary.getStyleClass().add("secondaire");
        Label convention = new Label(HardwareTexts.header(hardware) + " " + hardware.convention());
        convention.getStyleClass().add("secondaire");
        List<OperationError> warnings = model.exportWarnings();
        Label warning = new Label(warnings.isEmpty() ? "" : Dialogs.MESSAGES.message(warnings.getFirst()));
        warning.getStyleClass().add("message-avertissement");
        warning.setManaged(!warnings.isEmpty());
        warning.setVisible(!warnings.isEmpty());
        Label result = new Label();
        result.setManaged(false);
        result.setVisible(false);
        Dialogs.wrap(summary, convention, warning, result);
        Button open = new Button("Ouvrir le dossier");
        open.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        HBox success = new HBox(16, open);
        success.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        success.getStyleClass().add("encadre-succes");
        success.setManaged(false);
        success.setVisible(false);

        VBox content = new VBox(8, new Label("Nom du fichier"), new HBox(8, name, suffix), new Label("Dossier"),
                new HBox(8, folder, browse), summary, convention, warning, result, success);
        content.setPadding(new Insets(8));
        content.setPrefWidth(568);
        getDialogPane().setContent(content);

        Node exportButton = getDialogPane().lookupButton(exportType);
        // Le motif tient-il sur le panneau ? Sinon : message, et « Exporter » reste grisé.
        boolean exportable;
        try {
            com.ledmatrix.domain.HardwareAdaptedOutput output = model.adapted();
            summary.setText(model.severalScenes() ? HardwareTexts.describeSequence(model.playedScenes(), hardware)
                    : model.effect() == com.ledmatrix.domain.AnimationEffect.NONE ? HardwareTexts.describe(model.rows(), model.columns(), output)
                    : HardwareTexts.describeAnimation(model.rows(), model.columns(), model.effect(), output));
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
                fail(result, "Ce nom de fichier n'est pas valide. Évitez les caractères \\ / : * ? \" < > |.");
                Dialogs.fit(this);
                return;
            }
            List<Path> existing = targets.stream().filter(Files::exists).toList();
            if (!existing.isEmpty() && !Dialogs.confirm(getDialogPane().getScene().getWindow(), "Remplacer les fichiers ?",
                    names(existing) + (existing.size() > 1 ? " existent déjà. Les remplacer ?" : " existe déjà. Le remplacer ?"),
                    "Remplacer")) {
                return;
            }
            try {
                ExportedFiles files = model.export(destination, base);
                exported = files;
                Label done = new Label(success(files, hardware));
                Dialogs.wrap(done);
                HBox.setHgrow(done, Priority.ALWAYS);
                success.getChildren().setAll(done, open);
                success.setManaged(true);
                success.setVisible(true);
                result.setManaged(false);
                result.setVisible(false);
                name.setEditable(false);
                browse.setDisable(true);
                warning.setManaged(false);
                warning.setVisible(false);
                getDialogPane().getButtonTypes().setAll(closeType);
                open.setOnAction(ev -> openFolder.accept(files.paths().getFirst().toAbsolutePath().getParent()));
            } catch (OperationException ex) {
                fail(result, Dialogs.MESSAGES.message(ex.error()));
            }
            Dialogs.fit(this);
        });
        setResultConverter(b -> exported);
    }

    /** MSG-05, puis la mémoire à programmer avec chaque fichier. */
    private static String success(ExportedFiles files, HardwareProfile hardware) {
        boolean several = files.paths().size() > 1;
        StringBuilder text = new StringBuilder(several ? "✓ Fichiers exportés : " : "✓ Fichier exporté : ");
        for (int i = 0; i < files.paths().size(); i++) {
            text.append(i == 0 ? "" : ", ").append(files.paths().get(i).getFileName())
                    .append(" → ").append(hardware.memories().get(i).component());
        }
        return text + " (" + HardwareTexts.thousands(files.bytesPerFile()) + (several ? " octets chacun)." : " octets).");
    }

    private static String names(List<Path> files) {
        return String.join(" et ", files.stream().map(p -> "« " + p.getFileName() + " »").toList());
    }

    private static void fail(Label result, String message) {
        result.setText(message);
        result.getStyleClass().setAll("label", "message-erreur");
        result.setManaged(true);
        result.setVisible(true);
    }
}
