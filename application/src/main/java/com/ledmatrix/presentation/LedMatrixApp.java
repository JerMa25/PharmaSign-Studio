package com.ledmatrix.presentation;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import javafx.application.Application;
import javafx.application.ColorScheme;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * L'application JavaFX. Elle reçoit de quoi construire les services (injection) : elle ne sait pas
 * quels adaptateurs ni quel moteur se trouvent derrière.
 *
 * <p>Robustesse (PR-07) : toute erreur non rattrapée sur le fil de l'interface passe par
 * {@link ErrorReporter} ; un échec au lancement (ressource interne absente) affiche un message
 * clair au lieu d'une trace technique, puis ferme proprement.</p>
 */
public final class LedMatrixApp extends Application {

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
            a.setTitle(Texts.get("app.name"));
            a.setHeaderText(Texts.get("app.startupFailed"));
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
        LocalPreferences preferences = LocalPreferences.forUser();
        Appearance.tint(preferences.ledTint());
        Scene scene = new Scene(new javafx.scene.layout.Pane(), 1366, 860);
        var css = getClass().getResource("theme.css");
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        } else {
            LOG.log(System.Logger.Level.WARNING, "theme.css introuvable : interface sans mise en forme");
        }
        followColorScheme(scene);
        useIcon(stage);
        stage.setMinWidth(1024);   // D-07 : fenêtre d'au moins 1024 × 640
        stage.setMinHeight(640);

        HomeView[] home = new HomeView[1];
        Runnable showHome = () -> {
            home[0].refresh();
            scene.setRoot(home[0]);
            stage.setTitle(Texts.get("app.homeTitle", "app", Texts.get("app.name")));
        };
        MainView view = new MainView(stage, model,
                folder -> openFolder(stage, folder), showHome, reporter, preferences);
        Runnable showMain = () -> {
            scene.setRoot(view.root());
            view.refresh();
        };
        home[0] = new HomeView(model,
                () -> { if (view.newPattern()) showMain.run(); },
                () -> { if (view.openProject()) showMain.run(); },
                path -> openRecent(stage, model, view, path, showMain, home[0]));

        stage.setScene(scene);
        stage.setOnCloseRequest(e -> {
            if (scene.getRoot() == view.root() && !view.confirmDiscard()) {
                e.consume();
            }
        });
        showHome.run();   // SCR-01 au lancement
        stage.show();
    }

    /**
     * Thème clair ou sombre (UXD A11Y-12, D-21) : il suit le réglage du système, sans réglage propre.
     * La feuille de style le suit seule (bloc @media de theme.css) ; les Canvas suivent {@link Appearance}.
     * Pour essayer un thème sans changer le système, la variable d'environnement LEDMATRIX_THEME
     * (« clair » ou « sombre ») l'impose à toutes les fenêtres, dialogues compris.
     */
    private static void followColorScheme(Scene scene) {
        String forced = System.getenv("LEDMATRIX_THEME");
        ColorScheme imposed = "sombre".equalsIgnoreCase(forced) ? ColorScheme.DARK
                : "clair".equalsIgnoreCase(forced) ? ColorScheme.LIGHT : null;
        if (imposed != null) {
            javafx.collections.ListChangeListener<Window> impose = change -> {
                while (change.next()) {
                    for (Window window : change.getAddedSubList()) {
                        window.sceneProperty().subscribe(s -> {
                            if (s != null) {
                                s.getPreferences().setColorScheme(imposed);
                            }
                        });
                    }
                }
            };
            Window.getWindows().addListener(impose);
            scene.getPreferences().setColorScheme(imposed);
        }
        // Abonnements par valeur (et non par invalidation) : chaque changement est vu, même sans lecture entre deux.
        java.util.function.Consumer<ColorScheme> update =
                ignored -> Appearance.dark(scene.getPreferences().getColorScheme() == ColorScheme.DARK);
        scene.getPreferences().colorSchemeProperty().subscribe(update);
        Platform.getPreferences().colorSchemeProperty().subscribe(update);
    }

    /**
     * Icône de l'application (croix de pharmacie sur une matrice de LED, vert de Proteus), sur la
     * fenêtre principale et sur chaque dialogue ouvert ensuite. Source : icone/icone.svg ; 16 et 24 px
     * sont dessinés au pixel près pour rester nets dans la barre de titre et la barre des tâches.
     */
    private static void useIcon(Stage stage) {
        List<Image> icons = new java.util.ArrayList<>();
        for (int size : new int[] {16, 24, 32, 48, 64, 128, 256, 512}) {
            var url = LedMatrixApp.class.getResource("icone/icone-" + size + ".png");
            if (url != null) {
                icons.add(new Image(url.toExternalForm()));
            }
        }
        if (icons.isEmpty()) {
            LOG.log(System.Logger.Level.WARNING, "icône introuvable : icône par défaut du système");
            return;
        }
        stage.getIcons().setAll(icons);
        Window.getWindows().addListener((javafx.collections.ListChangeListener<Window>) change -> {
            while (change.next()) {
                for (Window window : change.getAddedSubList()) {
                    if (window instanceof Stage dialog && dialog.getIcons().isEmpty()) {
                        dialog.getIcons().setAll(icons);
                    }
                }
            }
        });
    }

    /** « Ouvrir le dossier » (maquette 10) ; si le système refuse, on indique où se trouve le fichier. */
    private static void openFolder(Stage stage, java.nio.file.Path folder) {
        try {
            FolderOpener.open(folder);
        } catch (java.io.IOException | RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "Ouverture du dossier impossible", e);
            Dialogs.alert(stage, Alert.AlertType.INFORMATION, Texts.get("app.folderNotOpened"),
                    Texts.get("app.folderNotOpened.text", "folder", folder));
        }
    }

    /** Projet récent : introuvable → MSG-09 « Le retirer de la liste ? » (maquette 13, cas 2). */
    private static void openRecent(Stage stage, WorkspaceModel model, MainView view, java.nio.file.Path path,
                                   Runnable showMain, HomeView home) {
        if (!java.nio.file.Files.isRegularFile(path)) {
            var error = com.ledmatrix.application.validation.OperationError.of(
                    com.ledmatrix.application.validation.ErrorCode.FILE_NOT_FOUND, "name", path.getFileName().toString());
            if (Dialogs.confirm(stage, Texts.get("app.fileNotFound"), Texts.get("app.fileNotFound.question", "message", Dialogs.MESSAGES.message(error)),
                    Texts.get("app.removeFromList"))) {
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
