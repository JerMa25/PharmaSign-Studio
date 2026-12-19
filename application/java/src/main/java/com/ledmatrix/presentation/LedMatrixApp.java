package com.ledmatrix.presentation;

import java.time.Clock;
import java.util.Objects;
import java.util.function.Supplier;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.stage.Stage;

/**
 * L'application JavaFX. Elle reçoit de quoi construire les services (injection) : elle ne sait pas
 * quels adaptateurs ni quel moteur se trouvent derrière.
 *
 * <p>Robustesse (PR-07) : toute erreur non rattrapée sur le fil de l'interface passe par
 * {@link ErrorReporter} ; un échec au lancement (ressource interne absente) affiche un message
 * clair au lieu d'une trace technique, puis ferme proprement.</p>
 */
public final class LedMatrixApp extends Application {

    /** Nom de l'application, montré à l'utilisateur. */
    static final String NAME = "PharmaSign";

    /** Icône de l'application (croix de pharmacie en LED), dessinée par Brian Brusly ; source : icons/icone.svg. */
    static final int[] ICON_SIZES = {16, 24, 32, 48, 64, 128, 256, 512};

    private static final System.Logger LOG = System.getLogger(LedMatrixApp.class.getName());
    private static Supplier<ApplicationServices> assembly;

    /** Appelé par com.ledmatrix.Launcher ; l'assemblage a lieu au lancement, sous protection. */
    public static void launchWith(Supplier<ApplicationServices> assemble, String... args) {
        assembly = Objects.requireNonNull(assemble);
        Application.launch(LedMatrixApp.class, args);
    }

    @Override
    public void start(Stage stage) {
        try {
            startWorkspace(stage);
        } catch (RuntimeException | Error e) {
            LOG.log(System.Logger.Level.ERROR, "Échec du démarrage", e);
            startupFailed(stage);
        }
    }

    /** Message clair (sans trace), puis fermeture propre. */
    private static void startupFailed(Stage stage) {
        try {
            stage.hide();
            Alert a = new Alert(Alert.AlertType.ERROR, Dialogs.MESSAGES.startupFailure());
            a.setTitle(NAME);
            a.setHeaderText("Démarrage impossible");
            a.showAndWait();
        } finally {
            Platform.exit();
        }
    }

    private void startWorkspace(Stage stage) {
        ErrorReporter reporter = new ErrorReporter(Dialogs.MESSAGES, LOG, (title, message, closed) -> {
            Runnable showIt = () -> {
                try {
                    Dialogs.alert(stage, Alert.AlertType.ERROR, title, message);
                } finally {
                    closed.run();
                }
            };
            // Pendant un dessin ou une mise en page, JavaFX interdit d'ouvrir un dialogue bloquant :
            // on le reporte juste après.
            if (Platform.canStartNestedEventLoop()) {
                showIt.run();
            } else {
                Platform.runLater(showIt);
            }
        }, Clock.systemUTC());
        Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> reporter.report(error));

        WorkspaceModel model = new WorkspaceModel(assembly.get());
        Scene scene = new Scene(new javafx.scene.layout.Pane(), 1366, 860);
        var css = getClass().getResource("theme.css");
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        } else {
            LOG.log(System.Logger.Level.WARNING, "theme.css introuvable : interface sans mise en forme");
        }
        for (int size : ICON_SIZES) {   // le système choisit la taille qui lui convient ; les dialogues reprennent l'icône
            try (var in = getClass().getResourceAsStream("icons/icone-" + size + ".png")) {
                stage.getIcons().add(new Image(in));
            } catch (java.io.IOException | RuntimeException e) {
                LOG.log(System.Logger.Level.WARNING, "Icône de " + size + " px introuvable", e);
            }
        }
        stage.setMinWidth(1024);   // D-07 : fenêtre d'au moins 1024 × 640
        stage.setMinHeight(640);

        HomeView[] home = new HomeView[1];
        Runnable showHome = () -> {
            home[0].refresh();
            scene.setRoot(home[0]);
            stage.setTitle(NAME + " — Accueil");
        };
        MainView view = new MainView(stage, model,
                folder -> openFolder(stage, folder), showHome, reporter);
        Runnable showMain = () -> {
            scene.setRoot(view.root());
            view.refresh();
        };
        home[0] = new HomeView(model,
                () -> { if (view.newPattern()) showMain.run(); },
                () -> { if (view.openProject()) showMain.run(); },
                path -> openRecent(stage, model, view, path, showMain, home[0]));

        Theme.onChange(view::tintChanged);
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> {
            if (scene.getRoot() == view.root() && !view.confirmDiscard()) {
                e.consume();
            }
        });
        showHome.run();   // SCR-01 au lancement
        stage.show();
    }

    /** « Ouvrir le dossier » (maquette 10) ; si le système refuse, on indique où se trouve le fichier. */
    private static void openFolder(Stage stage, java.nio.file.Path folder) {
        try {
            FolderOpener.open(folder);
        } catch (java.io.IOException | RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "Ouverture du dossier impossible", e);
            Dialogs.alert(stage, Alert.AlertType.INFORMATION, "Dossier non ouvert",
                    "Le dossier n'a pas pu être ouvert automatiquement. Le fichier se trouve ici\u00A0:\n" + folder);
        }
    }

    /** Projet récent : introuvable → MSG-09 « Le retirer de la liste ? » (maquette 13, cas 2). */
    private static void openRecent(Stage stage, WorkspaceModel model, MainView view, java.nio.file.Path path,
                                   Runnable showMain, HomeView home) {
        if (!java.nio.file.Files.isRegularFile(path)) {
            var error = com.ledmatrix.application.validation.OperationError.of(
                    com.ledmatrix.application.validation.ErrorCode.FILE_NOT_FOUND, "name", path.getFileName().toString());
            if (Dialogs.confirm(stage, "Fichier introuvable", Dialogs.MESSAGES.message(error) + "\nLe retirer de la liste\u00A0?",
                    "Retirer de la liste")) {
                model.forgetRecent(path);
                home.refresh();
            }
            return;
        }
        if (view.openFile(path)) {
            showMain.run();
        }
    }
}
