package com.ledmatrix.presentation;

import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.HardwareAdaptedOutput;
import com.ledmatrix.domain.HardwareMemory;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.presentation.WorkspaceModel.Tool;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.collections.FXCollections;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

/**
 * Espace de travail (SCR-03 à SCR-07), allégé le 16 déc. 2026 à la demande de l'utilisatrice : menus, une seule
 * barre (icônes et étapes 1 à 4) ; à gauche, écrire un texte ou choisir une image ; au centre, outils et
 * grille ; à droite, l'aperçu et ses animations, ou le tableau binaire (étape 3). Les noms des icônes sont dans
 * les infobulles et les menus. Toute action passe par WorkspaceModel.
 *
 * <p>La vue binaire montre le MOTIF (octets logiques du SDD, comme sur les maquettes) ou le MONTAGE
 * (octets réellement exportés) : deux boutons au-dessus du tableau.</p>
 */
final class MainView {

    /** Une ligne du tableau « Données binaires » : une adresse de l'image affichée, un octet par mémoire du montage. */
    record BinaryRow(String address, List<String> bytes, String leds) {
    }

    private final Stage stage;
    private final WorkspaceModel model;
    private final BorderPane root = new BorderPane();
    private final GridView grid = new GridView();
    private final MatrixCanvas preview = new MatrixCanvas();
    /** Vue « Motif » : une ligne par ligne du motif. Vue « Montage » : une ligne par adresse de l'image. */
    private final TableView<LogicalRows.Row> patternTable = new TableView<>();
    private final TableView<BinaryRow> table = new TableView<>();
    private final ToggleGroup binaryViews = new ToggleGroup();
    private final VBox patternView = new VBox(6);
    private final VBox hardwareView = new VBox(6);
    private final Label legend = new Label();
    private final Label exportMessage = new Label();
    /** Ligne survolée dans la grille : surlignée dans le tableau (SCR-07). */
    private final IntegerProperty hoveredLine = new SimpleIntegerProperty(-1);
    private final ToggleGroup tools = new ToggleGroup();
    /** Une consigne ou une explication, seulement quand elle sert ; la taille est dans la barre d'état. */
    private final Label gridHint = new Label();
    /** Image du montage affichée dans le tableau (défilement : 1 à la longueur du cycle). */
    private final javafx.scene.control.Spinner<Integer> imageSpinner = new javafx.scene.control.Spinner<>(1, 1, 1);
    private final Label imageInfo = new Label();
    private final Label tableMessage = new Label();
    private final Label binarySize = new Label();
    private HardwareAdaptedOutput shownOutput;
    private final Label status = new Label();
    private HBox statusBar;
    private final Label zoomLabel = new Label();
    private final Button undoButton = new Button();
    private final Button redoButton = new Button();
    private final Consumer<Path> openFolder;
    private final Runnable showHome;
    private final ErrorReporter errors;
    private final Button[] steps = new Button[4];
    private final Zoom zoom = new Zoom();
    private final VBox binaryBox = new VBox(8);
    private LibraryPanel library;
    private TextPanel textPanel;
    private AnimationPanel animationPanel;
    /** « Ajouter après » choisi à gauche : textes et images se mettent à la suite. */
    private javafx.beans.property.ReadOnlyBooleanProperty adding;
    private int shownColumns;
    private SceneStrip sceneStrip;
    private final AnimationPlayer player = new AnimationPlayer(preview);
    private Region left;
    private Region right;
    private Path lastExportFolder;
    /** Vrai après un export réussi, jusqu'à la prochaine modification (étape 4 cochée). */
    private boolean exported;
    private String exportedNames = "";
    private boolean refreshPending;
    private MatrixConfiguration shownMatrix;
    private int[] hovered;
    private int cursorRow = -1;
    private int cursorCol = -1;
    /** Vrai quand l'utilisateur a choisi une ligne du tableau (étape 3 cochée). */
    private boolean verified;

    MainView(Stage stage, WorkspaceModel model, Consumer<Path> openFolder, Runnable showHome, ErrorReporter errors) {
        this.errors = errors;
        this.stage = stage;
        this.model = model;
        this.openFolder = openFolder;
        this.showHome = showHome;
        root.setTop(new VBox(menus(), toolbar()));
        root.setLeft(leftPanel());
        root.setCenter(center());
        root.setRight(rightPanel());
        statusBar = statusBar();
        root.setBottom(statusBar);
        model.addListener(this::modelChanged);
        root.addEventFilter(KeyEvent.KEY_PRESSED, this::extraKeys);
        // UXD tableau 11 : de 1024 à 1440 px, panneaux latéraux de largeur réduite
        stage.widthProperty().addListener((o, a, w) -> adaptPanels(w.doubleValue()));
        adaptPanels(stage.getWidth());
        stage.heightProperty().addListener((o, a, h) -> {
            int cell = h.doubleValue() > 760 ? 16 : 11;
            if (cell != player.cell()) {
                player.setCell(cell);
                tintChanged();   // redessine l'aperçu
            }
        });
        // Un seul rafraîchissement par image affichée, même si un glissé change 20 cases entre deux images
        root.sceneProperty().addListener((o, oldScene, scene) -> {
            if (scene != null) {
                scene.addPreLayoutPulseListener(() -> {
                    if (refreshPending) {
                        refresh();
                    }
                });
            }
        });
    }

    private void modelChanged() {
        exported = false;
        refreshPending = true;
        if (root.getScene() == null) {
            refresh();
        } else {
            Platform.requestNextPulse();
        }
    }

    private void adaptPanels(double width) {
        boolean compact = width < 1440;
        left.setPrefWidth(width < 1200 ? 250 : 280);
        right.setPrefWidth(width < 1200 ? 320 : compact ? 350 : 400);
    }

    /** Touches qui ne passent pas par les menus : zoom, Ctrl+Maj+Z (rétablir), F6 (barre d'état). */
    private void extraKeys(KeyEvent e) {
        if (e.getCode() == KeyCode.F6) {
            statusBar.requestFocus();
            e.consume();
        } else if (e.isShortcutDown() && e.isShiftDown() && e.getCode() == KeyCode.Z
                && !(e.getTarget() instanceof javafx.scene.control.TextInputControl)) {
            guarded(model::redo);
            e.consume();
        } else {
            zoomKeys(e);
        }
    }

    /** Ctrl+plus (aussi « = » et pavé numérique, pour les claviers AZERTY), Ctrl+moins, Ctrl+0 (UXD § 6.2). */
    private void zoomKeys(KeyEvent e) {
        if (!e.isShortcutDown() || !model.hasPattern()) {
            return;
        }
        KeyCode k = e.getCode();
        if (k == KeyCode.PLUS || k == KeyCode.ADD || k == KeyCode.EQUALS || "+".equals(e.getText())) {
            zoom(+1);
        } else if (k == KeyCode.MINUS || k == KeyCode.SUBTRACT || "-".equals(e.getText())) {
            zoom(-1);
        } else if (k == KeyCode.DIGIT0 || k == KeyCode.NUMPAD0 || "0".equals(e.getText()) || "à".equals(e.getText())) {
            zoom(0);
        } else {
            return;
        }
        e.consume();
    }

    Parent root() {
        return root;
    }

    // ------------------------------------------------------------------ construction

    private MenuBar menus() {
        Menu file = new Menu("Fichier");
        file.getItems().addAll(
                item("Nouveau motif…", "Shortcut+N", this::newPattern),
                item("Ouvrir un projet…", "Shortcut+O", this::openProject),
                item("Enregistrer", "Shortcut+S", this::save),
                item("Enregistrer sous…", "Shortcut+Shift+S", this::saveAs),
                item("Exporter le fichier .bin…", "Shortcut+E", this::export),
                new javafx.scene.control.SeparatorMenuItem(),
                item("Retour à l'accueil", null, () -> {
                    if (confirmDiscard()) {
                        model.closeDocument();   // sinon « Enregistrer ? » serait reposé au prochain « Nouveau »
                        showHome.run();
                    }
                }),
                item("Quitter", "Shortcut+Q", () -> {
                    if (confirmDiscard()) {   // stage.close() ne passe pas par la demande de fermeture
                        stage.close();
                    }
                }));
        Menu edit = new Menu("Édition");
        edit.getItems().addAll(
                item("Annuler", "Shortcut+Z", model::undo),
                item("Rétablir", "Shortcut+Y", model::redo),
                item("Effacer la grille", "Shortcut+DELETE", model::clear),
                item("Inverser", null, model::invert));
        Menu matrix = new Menu("Matrice");
        matrix.getItems().add(item("Changer les dimensions…", null, this::resize));
        Menu view = new Menu("Affichage");
        view.getItems().addAll(item("Zoom avant", "Shortcut+PLUS", () -> zoom(+1)), item("Zoom arrière", "Shortcut+MINUS", () -> zoom(-1)),
                item("Zoom 100 %", "Shortcut+0", () -> zoom(0)));
        CheckMenuItem numbers = new CheckMenuItem("Numéros de lignes et de colonnes");
        numbers.setOnAction(e -> {
            grid.setNumbers(numbers.isSelected());
            refreshGrid();
        });
        view.getItems().addAll(new javafx.scene.control.SeparatorMenuItem(), numbers);
        Menu help = new Menu("Aide");
        help.getItems().add(item("Raccourcis clavier", "F1", this::shortcuts));
        return new MenuBar(file, edit, matrix, view, help);
    }

    private MenuItem item(String text, String accelerator, Runnable action) {
        MenuItem i = new MenuItem(text);
        if (accelerator != null) {
            i.setAccelerator(KeyCombination.keyCombination(accelerator));
        }
        i.setOnAction(e -> guarded(action));
        return i;
    }

    private HBox toolbar() {
        undoButton.setOnAction(e -> guarded(model::undo));
        redoButton.setOnAction(e -> guarded(model::redo));
        Region before = new Region(), after = new Region();
        HBox.setHgrow(before, Priority.ALWAYS);
        HBox.setHgrow(after, Priority.ALWAYS);
        HBox bar = new HBox(
                icon(button(null, this::newPattern), Icons.NEW, "Nouveau motif", "Ctrl+N"),
                icon(button(null, this::openProject), Icons.OPEN, "Ouvrir un projet", "Ctrl+O"),
                icon(button(null, this::save), Icons.SAVE, "Enregistrer le projet", "Ctrl+S"), separator(),
                icon(undoButton, Icons.UNDO, "Annuler", "Ctrl+Z"), icon(redoButton, Icons.REDO, "Rétablir", "Ctrl+Y"),
                before, stepBar(), after);
        bar.getStyleClass().add("barre-outils");
        return bar;
    }

    /** Bouton discret : une icône, sans cadre ; son nom et son raccourci sont dans l'infobulle (et les menus). */
    private static <B extends javafx.scene.control.ButtonBase> B icon(B b, String path, String name, String shortcut) {
        b.setGraphic(Icons.of(path));
        b.setAccessibleText(name);
        b.setTooltip(Dialogs.tooltip(shortcut == null ? name : name + " (" + shortcut + ")"));
        b.getStyleClass().add("outil");
        return b;
    }

    private static Region separator() {
        Region r = new Region();
        r.getStyleClass().add("separateur-outils");
        return r;
    }

    private HBox stepBar() {
        HBox bar = new HBox(step(0, "Matrice", "Choisir la taille de la grille", this::resize), arrow(),
                step(1, "Motif", "Dessiner, charger un modèle ou convertir un texte", this::goToDrawing), arrow(),
                step(2, "Vérifier", "Contrôler l'aperçu et le tableau binaire", this::goToBinary), arrow(),
                step(3, "Exporter", "Créer le fichier .bin", this::export));
        bar.getStyleClass().add("barre-etapes");
        return bar;
    }

    /** Les étapes sont aussi des raccourcis (D-06) : chaque bouton mène à son étape. */
    private Button step(int i, String text, String help, Runnable action) {
        steps[i] = button(text, action);
        steps[i].setTooltip(new Tooltip("Étape " + (i + 1) + " sur 4 : " + help));
        steps[i].getStyleClass().add("etape");
        steps[i].setUserData(text);
        return steps[i];
    }

    /** « › » entre deux étapes : la barre se lit comme un parcours, pas comme des boutons isolés. */
    private static Label arrow() {
        Label l = new Label("›");
        l.getStyleClass().add("fleche-etape");
        return l;
    }

    private void goToDrawing() {
        showBinary(false);
        grid.requestFocus();
    }

    /** Sous l'aperçu : les animations, ou le tableau binaire pendant la vérification (étape 3). */
    private void showBinary(boolean on) {
        showOnly(binaryBox, on);
        showOnly(animationPanel, !on);
    }

    /** Étape 3 : ouvre le tableau binaire et sélectionne la 1re ligne du tableau binaire affiché. */
    private void goToBinary() {
        showBinary(true);
        TableView<?> shown = patternView.isVisible() ? patternTable : table;
        shown.requestFocus();
        shown.getSelectionModel().select(0);
        shown.scrollTo(0);
    }

    /** Barre d'étapes (D-06) : étapes faites cochées, étape en cours encadrée. */
    private void refreshSteps() {
        boolean[] done = {true, model.litCount() > 0, verified || exported, exported};
        int current = -1;
        for (int i = 0; i < 4 && current < 0; i++) {
            if (!done[i]) {
                current = i;
            }
        }
        for (int i = 0; i < 4; i++) {
            String base = (String) steps[i].getUserData();
            steps[i].setText((done[i] ? "✓ " : "") + (i + 1) + " " + base);
            // L'état en toutes lettres reste disponible pour un lecteur d'écran (UXD : « coche et texte fait »)
            steps[i].setAccessibleText("Étape " + (i + 1) + ", " + base + (done[i] ? ", fait" : i == current ? ", en cours" : ", à faire"));
            steps[i].getStyleClass().setAll("button", "etape", i == current ? "etape-active" : done[i] ? "etape-faite" : "etape");
        }
    }

    /** Outils de dessin au-dessus de la grille, toujours visibles : pas d'onglet « Dessiner » (comme dans Paint). */
    private Region drawingBar() {
        Dialogs.keepOneSelected(tools);
        HBox bar = new HBox(2, tool(Icons.PENCIL, "Basculer : change l'état de la LED", "B", Tool.TOGGLE, true),
                tool(Icons.LED_ON, "Allumer", "A", Tool.ON, false),
                tool(Icons.ERASER, "Éteindre (gomme)", "E", Tool.OFF, false), separator(),
                icon(button(null, model::clear), Icons.CLEAR, "Effacer toute la grille", "Ctrl+Suppr"),
                icon(button(null, model::invert), Icons.INVERT, "Inverser allumées et éteintes", null));
        bar.setAlignment(Pos.CENTER);
        bar.setMinHeight(Region.USE_PREF_SIZE);
        return bar;
    }

    /** Écrire un texte, ou choisir une image : les deux ensemble, sans onglets (demande de l'utilisatrice, 16 déc.). */
    private Region leftPanel() {
        ToggleButton replace = new ToggleButton("Remplacer"), add = new ToggleButton("Ajouter après");
        replace.setTooltip(Dialogs.tooltip("Le texte ou l'image remplace le motif"));
        add.setTooltip(Dialogs.tooltip("Le texte ou l'image se met à la suite du motif, pour composer"));
        ToggleGroup mode = new ToggleGroup();
        Dialogs.keepOneSelected(mode);
        replace.setToggleGroup(mode);
        add.setToggleGroup(mode);
        replace.setSelected(true);
        adding = add.selectedProperty();
        HBox modes = new HBox(4, replace, add);
        for (ToggleButton b : List.of(replace, add)) {
            b.setMaxWidth(Double.MAX_VALUE);
            b.setMinWidth(Region.USE_PREF_SIZE);
            HBox.setHgrow(b, Priority.ALWAYS);
        }
        modes.setMinHeight(Region.USE_PREF_SIZE);
        textPanel = new TextPanel(model, adding);
        library = new LibraryPanel(model, stage, adding::get, text -> {
            textPanel.showText(text);
            playCurrent();
        });
        VBox.setVgrow(library, Priority.ALWAYS);
        textPanel.setMinHeight(Region.USE_PREF_SIZE);
        VBox box = new VBox(12, modes, textPanel, library);
        box.getStyleClass().add("panneau");
        left = box;
        return box;
    }

    private ToggleButton tool(String path, String name, String key, Tool tool, boolean selected) {
        ToggleButton t = icon(new ToggleButton(), path, name, key);
        t.setUserData(tool);
        t.setToggleGroup(tools);
        t.setSelected(selected);
        return t;
    }

    /** Un effet, un modèle ou une autre animation vient d'être choisi : l'aperçu le joue depuis le début. */
    private void playCurrent() {
        if (sceneStrip.whole()) {
            sceneStrip.showOne();
            drawPreview();
        }
        player.restart();
    }

    private Tool currentTool() {
        return tools.getSelectedToggle() == null ? Tool.TOGGLE : (Tool) tools.getSelectedToggle().getUserData();
    }

    private Region center() {
        gridHint.getStyleClass().add("secondaire");
        grid.focusedProperty().addListener((o, a, b) -> refreshGrid());
        grid.setOnCell((at, first) -> {
            cursorRow = at[0];
            cursorCol = at[1];
            guarded(() -> {
                if (first) {
                    model.startStroke(at[0], at[1], currentTool());
                } else {
                    model.continueStroke(at[0], at[1]);
                }
            });
        });
        grid.setOnHover(at -> {
            hovered = at;
            hoveredLine.set(at == null ? -1 : at[0]);
            refreshStatus();
        });
        grid.setOnZoom(this::zoom);
        grid.setOnKeyPressed(e -> {
            if (!model.hasPattern()) {
                return;
            }
            if (cursorRow < 0) {
                cursorRow = 0;
                cursorCol = 0;
            }
            boolean edge = e.isShortcutDown();   // Ctrl+flèches : bord de la grille (A11Y-04)
            switch (e.getCode()) {
                case UP -> cursorRow = edge ? 0 : Math.max(0, cursorRow - 1);
                case DOWN -> cursorRow = edge ? model.rows() - 1 : Math.min(model.rows() - 1, cursorRow + 1);
                case LEFT -> cursorCol = edge ? 0 : Math.max(0, cursorCol - 1);
                case RIGHT -> cursorCol = edge ? model.columns() - 1 : Math.min(model.columns() - 1, cursorCol + 1);
                case HOME -> cursorCol = 0;   // Début et Fin : début et fin de ligne (UXD § 6.2)
                case END -> cursorCol = model.columns() - 1;
                case SPACE, ENTER -> guarded(() -> model.startStroke(cursorRow, cursorCol, currentTool()));
                case B -> tools.selectToggle(tools.getToggles().get(0));
                case A -> tools.selectToggle(tools.getToggles().get(1));
                case E -> {
                    if (e.isShortcutDown()) {
                        return;
                    }
                    tools.selectToggle(tools.getToggles().get(2));
                }
                default -> {
                    return;
                }
            }
            grid.ensureVisible(cursorRow, cursorCol);
            refresh();
            e.consume();
        });
        sceneStrip = new SceneStrip(model, () -> {
            model.endAddedText();
            textPanel.showText(null);   // le texte du champ appartient à l'autre animation
            playCurrent();
        }, () -> {
            player.restart();
            drawPreview();
        });
        VBox box = new VBox(8, drawingBar(), gridHint, grid, sceneStrip);
        box.setAlignment(Pos.TOP_CENTER);
        VBox.setVgrow(grid, Priority.ALWAYS);
        box.setPadding(new Insets(10, 12, 8, 12));
        return box;
    }

    private Region rightPanel() {
        HBox previewBar = new HBox(2, tints());
        previewBar.setAlignment(Pos.CENTER_LEFT);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        previewBar.getChildren().addAll(spacer, player.speedButton(), player.button());
        previewBar.setMinHeight(32);
        HBox led = new HBox(preview);
        led.getStyleClass().add("fond-led");
        led.setMaxWidth(Region.USE_PREF_SIZE);
        ScrollPane previewBox = new ScrollPane(led);
        // Hauteur fixe (16 lignes), même pour un motif plus petit : les boutons d'effets, dessous, ne bougent jamais
        previewBox.prefHeightProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(
                () -> stage.getHeight() > 760 ? 276.0 : 196.0, stage.heightProperty()));
        previewBox.setMinHeight(Region.USE_PREF_SIZE);
        previewBox.setMaxHeight(Region.USE_PREF_SIZE);

        Label binaryTitle = new Label("Binaire");
        binaryTitle.getStyleClass().add("titre-panneau");
        Dialogs.keepOneSelected(binaryViews);
        ToggleButton patternButton = new ToggleButton("Motif");
        ToggleButton hardwareButton = new ToggleButton("Montage");
        patternButton.setToggleGroup(binaryViews);
        hardwareButton.setToggleGroup(binaryViews);
        patternButton.setSelected(true);
        patternButton.setTooltip(new Tooltip("Les bits du motif, ligne par ligne"));
        hardwareButton.setTooltip(new Tooltip("Les octets réellement exportés : " + HardwareTexts.names(model.hardware())));
        buildPatternTable();

        // Une colonne par mémoire du montage : leur nombre et leurs titres viennent du profil.
        List<TableColumn<BinaryRow, String>> columns = new java.util.ArrayList<>();
        columns.add(column("Adresse", BinaryRow::address, 70));
        List<HardwareMemory> memories = model.hardware().memories();
        for (int i = 0; i < memories.size(); i++) {
            int index = i;
            HardwareMemory memory = memories.get(i);
            columns.add(column(memory.name() + " (" + memory.leds() + ")", row -> row.bytes().get(index), 122));
        }
        columns.add(column("LED", BinaryRow::leds, 130));
        table.getColumns().setAll(columns);
        table.getStyleClass().add("binaire");
        // Pas de colonnes rétrécies : le tableau défile plutôt que de tronquer les octets.
        table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        tableMessage.setWrapText(true);
        tableMessage.getStyleClass().add("message-erreur");
        tableMessage.setPadding(new Insets(8));
        table.setPlaceholder(tableMessage);
        table.setFixedCellSize(ROW_HEIGHT);
        table.getSelectionModel().selectedIndexProperty().addListener((o, a, i) -> {
            rowChosen(i.intValue());
        });

        // Image du montage à afficher (un défilement en compte colonnes + 16).
        imageSpinner.setEditable(true);
        imageSpinner.setPrefWidth(90);
        imageSpinner.valueProperty().addListener((o, a, v) -> {
            if (shownOutput != null && v != null) {
                refreshTable(shownOutput, v - 1);
            }
        });
        imageInfo.getStyleClass().add("secondaire");
        Label imageLabel = new Label("Image");
        imageLabel.setMinWidth(Region.USE_PREF_SIZE);
        imageSpinner.setMinWidth(Region.USE_PREF_SIZE);
        HBox imageBar = new HBox(8, imageLabel, imageSpinner, imageInfo);
        imageBar.setAlignment(Pos.CENTER_LEFT);

        binarySize.getStyleClass().add("secondaire");
        Dialogs.wrap(binarySize, legend, exportMessage);
        legend.getStyleClass().add("secondaire");
        legend.setTooltip(new Tooltip("De haut en bas et de gauche à droite ; 1er bit = poids fort ; 1 = LED allumée"));
        hardwareView.getChildren().setAll(imageBar, table, binarySize);
        patternView.getChildren().setAll(patternTable, legend);
        VBox.setVgrow(table, Priority.ALWAYS);
        VBox.setVgrow(patternTable, Priority.ALWAYS);
        patternView.setMaxHeight(Region.USE_PREF_SIZE);
        hardwareView.setMaxHeight(Region.USE_PREF_SIZE);
        showOnly(patternView, true);
        showOnly(hardwareView, false);
        patternButton.selectedProperty().addListener((o, a, on) -> {
            showOnly(patternView, on);
            showOnly(hardwareView, !on);
        });

        Button close = icon(button(null, () -> showBinary(false)), Icons.CLOSE, "Fermer les données binaires", null);
        binaryBox.getChildren().setAll(header(binaryTitle, new HBox(4, patternButton, hardwareButton, close)), patternView, hardwareView);
        animationPanel = new AnimationPanel(model, this::playCurrent);
        showBinary(false);

        Button export = button("Exporter", this::export);
        export.setTooltip(new Tooltip("Créer le fichier .bin (Ctrl+E)"));
        export.getStyleClass().add("primaire");
        export.setMaxWidth(Double.MAX_VALUE);
        export.setMinHeight(Region.USE_PREF_SIZE);
        Region bottom = new Region();   // pousse « Exporter » en bas
        VBox.setVgrow(bottom, Priority.SOMETIMES);
        VBox.setVgrow(binaryBox, Priority.ALWAYS);
        binaryBox.setMaxHeight(Region.USE_PREF_SIZE);
        VBox box = new VBox(10, previewBar, previewBox, animationPanel, binaryBox, bottom, exportMessage, export);
        VBox.setVgrow(patternView, Priority.ALWAYS);
        VBox.setVgrow(hardwareView, Priority.ALWAYS);
        box.getStyleClass().add("panneau-droit");
        right = box;
        return box;
    }

    /** Teinte des LED de l'aperçu : quatre pastilles ; le fichier .bin ne change pas. */
    private HBox tints() {
        ToggleGroup group = new ToggleGroup();
        Dialogs.keepOneSelected(group);
        HBox bar = new HBox(2);
        for (Theme.Tint t : Theme.Tint.values()) {
            ToggleButton b = new ToggleButton(null, new javafx.scene.shape.Circle(6, t.on));
            b.setToggleGroup(group);
            b.setSelected(t == Theme.tint().get());
            b.setAccessibleText("Teinte de l'aperçu : " + t);
            b.setTooltip(new Tooltip(t + " (aperçu seulement)"));
            b.getStyleClass().addAll("outil", "teinte");
            b.setOnAction(e -> Theme.tint().set(t));
            bar.getChildren().add(b);
        }
        return bar;
    }

    private static final double ROW_HEIGHT = 20;

    private static void showOnly(Region view, boolean visible) {
        view.setVisible(visible);
        view.setManaged(visible);
    }

    /** Le tableau prend la hauteur de ses lignes, puis défile si la place manque : l'export reste visible. */
    private static void fitHeight(TableView<?> t, int rows) {
        double h = 24 + Math.max(2, rows) * ROW_HEIGHT + 4;
        t.setPrefHeight(h);
        t.setMaxHeight(h);
        t.setMinHeight(Math.min(h, 110));
    }

    /** Colonnes L. / Bits / Hex (SCR-03) ; survoler une ligne entoure la même ligne de la grille (SCR-07). */
    private void buildPatternTable() {
        TableColumn<LogicalRows.Row, String> line = textColumn("L.", row -> Integer.toString(row.line()), 46);
        TableColumn<LogicalRows.Row, LogicalRows.Row> bits = new TableColumn<>("Bits");
        bits.setSortable(false);
        bits.setCellValueFactory(d -> new javafx.beans.property.ReadOnlyObjectWrapper<>(d.getValue()));
        bits.setCellFactory(c -> new BitsCell());
        patternTable.getColumns().setAll(List.of(line, bits, textColumn("Hex", LogicalRows.Row::hex, 80)));
        patternTable.getStyleClass().add("binaire");
        patternTable.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        patternTable.setFixedCellSize(ROW_HEIGHT);
        patternTable.setRowFactory(t -> {
            TableRow<LogicalRows.Row> row = new TableRow<>();
            row.hoverProperty().addListener((o, a, on) -> grid.highlightRow(on && !row.isEmpty() ? row.getIndex() : -1));
            Runnable link = () -> row.pseudoClassStateChanged(LINKED, !row.isEmpty() && row.getIndex() == hoveredLine.get());
            hoveredLine.addListener((o, a, b) -> link.run());
            row.indexProperty().addListener((o, a, b) -> link.run());
            return row;
        });
        patternTable.getSelectionModel().selectedIndexProperty().addListener((o, a, i) -> rowChosen(i.intValue()));
    }

    private static final PseudoClass LINKED = PseudoClass.getPseudoClass("reliee");

    /** Choisir une ligne de l'un des tableaux coche l'étape 3. */
    private void rowChosen(int index) {
        if (index >= 0 && !verified) {
            verified = true;
            refreshSteps();
        }
    }

    /** Bits du motif, puis bits de remplissage entre parenthèses en texte secondaire (UXD § 6.8). */
    private static final class BitsCell extends TableCell<LogicalRows.Row, LogicalRows.Row> {
        private final Label bits = new Label();
        private final Label padding = new Label();
        private final HBox content = new HBox(8, bits, padding);

        BitsCell() {
            padding.getStyleClass().add("remplissage");
            content.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(LogicalRows.Row row, boolean empty) {
            super.updateItem(row, empty);
            if (!empty && row != null) {
                bits.setText(row.bits());
                padding.setText(row.padding());
            }
            setGraphic(empty || row == null ? null : content);
        }
    }

    private HBox header(Label title, Region control) {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(title, spacer, control);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setMinHeight(Region.USE_PREF_SIZE);
        return bar;
    }

    private static TableColumn<BinaryRow, String> column(String title, java.util.function.Function<BinaryRow, String> value, int width) {
        return textColumn(title, value, width);
    }

    private static <R> TableColumn<R, String> textColumn(String title, java.util.function.Function<R, String> value, int width) {
        TableColumn<R, String> c = new TableColumn<>(title);
        c.setCellValueFactory(d -> new javafx.beans.property.ReadOnlyStringWrapper(value.apply(d.getValue())));
        c.setPrefWidth(width);
        c.setSortable(false);
        return c;
    }

    private HBox statusBar() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button zoomOut = button("−", () -> zoom(-1)), zoomIn = button("+", () -> zoom(+1));
        zoomOut.setAccessibleText("Zoom arrière");
        zoomOut.setTooltip(new Tooltip("Zoom arrière (Ctrl+moins)"));
        zoomIn.setAccessibleText("Zoom avant");
        zoomIn.setTooltip(new Tooltip("Zoom avant (Ctrl+plus)"));
        zoomOut.getStyleClass().add("outil");
        zoomIn.getStyleClass().add("outil");
        HBox bar = new HBox(2, status, spacer, zoomOut, zoomLabel, zoomIn);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("barre-etat");
        bar.setFocusTraversable(true);   // F6 : lisible au clavier et par un lecteur d'écran
        bar.setAccessibleRole(javafx.scene.AccessibleRole.TEXT);
        bar.accessibleTextProperty().bind(status.textProperty());
        return bar;
    }

    private Button button(String text, Runnable action) {
        Button b = new Button(text);
        b.setOnAction(e -> guarded(action));
        return b;
    }

    // ------------------------------------------------------------------ affichage

    /** +1 zoom avant, −1 zoom arrière, 0 retour à 100 % (de 50 % à 400 %, UXD § 6.2). */
    private void zoom(int direction) {
        if (direction > 0) {
            zoom.in();
        } else if (direction < 0) {
            zoom.out();
        } else {
            zoom.reset();
        }
        refresh();
    }

    private void refreshGrid() {
        if (model.hasPattern()) {
            grid.show(MatrixCanvas.Grid.of(model), zoom.cell(), cursorRow, cursorCol,
                    model.isBand() ? model.matrix().columns() : 0);
        }
    }

    void refresh() {
        refreshPending = false;
        if (!model.hasPattern()) {
            return;
        }
        if (cursorRow >= model.rows() || cursorCol >= model.columns()) {
            cursorRow = cursorCol = -1;
        }
        refreshGrid();
        if (adding.get() && model.columns() > shownColumns) {
            grid.ensureVisible(0, model.columns() - 1);   // montre ce qui vient d'être ajouté
        }
        shownColumns = model.columns();
        sceneStrip.refresh();
        drawPreview();
        animationPanel.refresh();
        library.load();
        textPanel.refresh();
        gridHint.setText(model.litCount() == 0 ? "Cliquez ou glissez pour dessiner"
                : model.isBand() ? "Cadre orange : taille de la matrice" : "");
        MatrixConfiguration m = model.matrix();
        refreshPatternTable();
        refreshBinary();
        refreshStatus();

        undoButton.setDisable(!model.canUndo());
        redoButton.setDisable(!model.canRedo());
        zoomLabel.setText(zoom.percent() + " %");
        refreshSteps();
        stage.setTitle((model.isDirty() ? "• " : "") + model.suggestedBaseName() + ", " + model.rows() + " × " + model.columns()
                + " — " + LedMatrixApp.NAME);
        if (!m.equals(shownMatrix)) {   // la matrice, pas la bande : sinon l'explication du texte converti s'effacerait
            shownMatrix = m;
            library.matrixChanged();
            textPanel.matrixChanged();
        }
    }

    /** Sans effet : le motif (ou la bande). Avec un effet : le panneau du montage, animé. */
    private void drawPreview() {
        int total = model.hardware().imagesRead();
        List<com.ledmatrix.domain.Pattern> images = sceneStrip.whole() ? model.loopFrames() : model.animationFrames();
        if (!images.isEmpty()) {
            player.play(images, sceneStrip.whole() ? total : model.screens(), model.hardware().imageSeconds());
            return;
        }
        player.stop();
        int columns = model.columns();
        preview.drawLeds(MatrixCanvas.Grid.of(model), columns > 64 ? 5 : columns > 28 ? 8 : columns > 16 ? Math.min(12, player.cell()) : player.cell(), model.isBand() ? model.matrix().columns() : 0);
    }

    /** « 8 × 8 · 28 LED allumées · Non enregistré », puis la cellule survolée ou celle du clavier. */
    private void refreshStatus() {
        if (!model.hasPattern()) {
            return;
        }
        int lit = model.litCount();
        String saved = exported ? "Fichier exporté : " + exportedNames
                : !model.isDirty() && model.projectFile().isPresent() ? "Enregistré" : "Non enregistré";
        int[] at = hovered != null ? hovered : cursorRow >= 0 ? new int[] {cursorRow, cursorCol} : null;
        status.setText(model.rows() + " × " + model.columns() + " · " + lit + (lit > 1 ? " LED allumées" : " LED allumée") + " · " + saved
                + (at == null ? "" : " · ligne " + (at[0] + 1) + ", colonne " + (at[1] + 1)));
    }

    /** Teinte des LED changée : redessine les aperçus. */
    void tintChanged() {
        if (model.hasPattern()) {
            drawPreview();
        }
    }

    private void refreshPatternTable() {
        List<LogicalRows.Row> rows = LogicalRows.of(model.binary());
        update(patternTable, rows);
        fitHeight(patternTable, rows.size());
        LogicalRows.Row first = rows.getFirst();
        patternTable.getColumns().get(1).setPrefWidth(Math.max(150, (first.bits().length() + first.padding().length()) * CHAR_WIDTH + 30));
        patternTable.getColumns().get(2).setPrefWidth(Math.max(70, first.hex().length() * CHAR_WIDTH + 14));
        int bytes = model.rows() * ((model.columns() + 7) / 8);
        legend.setText(HardwareTexts.thousands(bytes) + (bytes > 1 ? " octets" : " octet"));
        exportMessage.setText("");   // MSG-12 (aucune LED allumée) est donné dans le dialogue d'export
    }

    /** Largeur d'un caractère de la police à chasse fixe de 13 px. */
    private static final double CHAR_WIDTH = 7.9;

    /**
     * Étape 3 : les octets réellement exportés pour le montage. Si le motif dépasse les limites du
     * montage (trop de lignes ou de colonnes), le tableau affiche pourquoi.
     */
    private void refreshBinary() {
        HardwareAdaptedOutput output;
        try {
            output = model.adapted();
        } catch (OperationException e) {
            shownOutput = null;
            binarySize.setText("");
            exportMessage.setText(Dialogs.MESSAGES.message(e.error()));
            exportMessage.getStyleClass().setAll("label", "message-erreur");
            showOnly(exportMessage, true);
            tableMessage.setText(Dialogs.MESSAGES.message(e.error()));
            table.getItems().clear();
            fitHeight(table, 4);
            imageSpinner.setDisable(true);
            imageInfo.setText("");
            return;
        }
        shownOutput = output;
        binarySize.setText("Fichier exporté, " + HardwareTexts.size(output.profile()) + ".");
        showOnly(exportMessage, !exportMessage.getText().isEmpty());
        var factory = (javafx.scene.control.SpinnerValueFactory.IntegerSpinnerValueFactory) imageSpinner.getValueFactory();
        int images = output.scrolling() ? output.cycleImages() : 1;
        factory.setMax(images);
        imageSpinner.setDisable(images == 1);
        imageInfo.setText(output.scrolling() ? "/ " + images + (!model.severalScenes() && model.animationFrames().isEmpty() ? " · défilement" : " · animation") : "fixe");
        imageInfo.setTooltip(new javafx.scene.control.Tooltip(!model.animationFrames().isEmpty()
                ? "Les images de l'animation se partagent les " + images + " écrans lus par le montage." : output.scrolling()
                ? "Un passage du texte dure " + images + " images" + (output.repetitions() > 1 ? " ; il est répété " + output.repetitions() + " fois" : "")
                        + " dans les " + output.profile().imagesRead() + " images lues par le montage."
                : "La même image est recopiée dans toute la mémoire."));
        refreshTable(output, Math.min(imageSpinner.getValue(), images) - 1);
    }

    /** Ne remplace que les lignes qui ont changé : la sélection et le défilement du tableau sont conservés. */
    private void refreshTable(HardwareAdaptedOutput output, int image) {
        List<BinaryRow> rows = BinaryRows.of(output, image);
        update(table, rows);
        fitHeight(table, rows.size());
    }

    private static <R> void update(TableView<R> t, List<R> rows) {
        if (t.getItems().size() != rows.size()) {
            t.setItems(FXCollections.observableArrayList(rows));
            return;
        }
        for (int i = 0; i < rows.size(); i++) {
            if (!rows.get(i).equals(t.getItems().get(i))) {
                t.getItems().set(i, rows.get(i));
            }
        }
    }

    // ------------------------------------------------------------------ actions

    /**
     * Exécute une action. Erreur prévue (OperationException) : message MSG-xx. Erreur imprévue :
     * message générique et journal (ErrorReporter). Dans les deux cas, le modèle a gardé son
     * dernier état valide, et la fenêtre reste utilisable (PR-07).
     */
    private void guarded(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            errors.report(e);
        }
    }

    /** Avant de remplacer le document : propose d'enregistrer (SCR-11). Renvoie false si l'utilisateur annule. */
    boolean confirmDiscard() {
        if (!model.hasPattern() || !model.isDirty()) {
            return true;
        }
        return switch (Dialogs.unsaved(stage, model.documentName())) {
            case CANCEL -> false;
            case DISCARD -> true;
            case SAVE -> {
                save();
                yield !model.isDirty();
            }
        };
    }

    /** Renvoie vrai si un nouveau motif a été créé (l'accueil passe alors à l'espace de travail). */
    boolean newPattern() {
        if (!confirmDiscard()) {
            return false;
        }
        int r = model.hasPattern() ? model.matrix().rows() : 8, c = model.hasPattern() ? model.matrix().columns() : 8;
        NewMatrixDialog dialog = new NewMatrixDialog(model, r, c);
        dialog.initOwner(stage);
        var d = dialog.showAndWait();
        if (d.isEmpty()) {
            return false;
        }
        try {
            model.newMatrix(d.get().rows(), d.get().columns());
            return true;
        } catch (OperationException e) {
            Dialogs.error(stage, "Opération impossible", e);
            return false;
        }
    }

    /** SCR-09 : le dialogue annonce lui-même les LED perdues ; le changement est annulable. */
    private void resize() {
        ResizeDialog dialog = new ResizeDialog(model);
        dialog.initOwner(stage);
        dialog.showAndWait().ifPresent(c -> guarded(() -> model.resize(c.size().rows(), c.size().columns(), c.anchor())));
    }

    /** Renvoie vrai si un projet a été ouvert. */
    boolean openProject() {
        if (!confirmDiscard()) {
            return false;
        }
        FileChooser chooser = chooser("Ouvrir un projet", "Projet LED (*.ledproj)", "*.ledproj");
        File f = chooser.showOpenDialog(stage);
        return f != null && openFile(f.toPath());
    }

    /** Ouvre un .ledproj ; une erreur (MSG-08, MSG-09, MSG-15) est affichée et le document courant reste intact. */
    boolean openFile(Path path) {
        try {
            model.open(path);
            return true;
        } catch (OperationException e) {
            Dialogs.error(stage, "Ouverture impossible", e);
            return false;
        }
    }

    /** Le format .ledproj du SDD ne contient qu'un motif : le dire avant que les autres animations soient perdues. */
    private boolean confirmSingleSave() {
        return !model.severalScenes() || Dialogs.confirm(stage, "Enregistrer une seule animation ?",
                "Le projet ne peut garder que le motif affiché (animation " + (model.currentScene() + 1) + " sur " + model.sceneCount()
                        + "), sans son effet. Les autres restent ouvertes, mais ne seront pas dans le fichier. "
                        + "Pour tout garder ensemble, exportez le fichier .bin.", "Enregistrer");
    }

    private void save() {
        if (model.projectFile().isPresent()) {
            if (confirmSingleSave()) {
                guarded(() -> model.save(model.projectFile().get()));
            }
        } else {
            saveAs();
        }
    }

    private void saveAs() {
        if (!confirmSingleSave()) {
            return;
        }
        FileChooser chooser = chooser("Enregistrer le projet", "Projet LED (*.ledproj)", "*.ledproj");
        chooser.setInitialFileName(model.suggestedBaseName() + ".ledproj");
        File f = chooser.showSaveDialog(stage);
        if (f != null) {
            withExtension(f.toPath(), ".ledproj", path -> guarded(() -> model.save(path)));
        }
    }

    private Path exportFolder() {
        return lastExportFolder != null ? lastExportFolder
                : model.projectFile().map(p -> p.toAbsolutePath().getParent()).orElse(Path.of(System.getProperty("user.home")));
    }

    /** Étape 4 : dialogue d'export de la maquette 10 (ExportDialog). */
    private void export() {
        Path folder = exportFolder();
        ExportDialog dialog = new ExportDialog(model, folder, openFolder);
        dialog.initOwner(stage);
        dialog.showAndWait().ifPresent(files -> {
            lastExportFolder = files.paths().getFirst().toAbsolutePath().getParent();
            exported = true;
            exportedNames = String.join(", ", files.paths().stream().map(f -> f.getFileName().toString()).toList());
            refresh();
        });
    }

    /**
     * Ajoute l'extension si l'utilisateur l'a oubliée (question 6 de Tasse, tranchée par sa maquette 10).
     * Le sélecteur du système ne voit pas le nom complété : on confirme nous-mêmes le remplacement (MSG-17).
     */
    private void withExtension(Path chosen, String extension, Consumer<Path> action) {
        if (chosen.getFileName().toString().toLowerCase().endsWith(extension)) {
            action.accept(chosen);
            return;
        }
        Path target = chosen.resolveSibling(chosen.getFileName() + extension);
        if (Files.exists(target) && !Dialogs.confirm(stage, "Remplacer le fichier ?",
                "« " + target.getFileName() + " » existe déjà. Le remplacer ?", "Remplacer")) {
            return;
        }
        action.accept(target);
    }

    private FileChooser chooser(String title, String description, String pattern) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(description, pattern));
        model.projectFile().map(Path::getParent).map(Path::toFile).filter(File::isDirectory).ifPresent(chooser::setInitialDirectory);
        return chooser;
    }

    private void shortcuts() {
        HelpDialog help = new HelpDialog();
        help.initOwner(stage);
        help.showAndWait();
    }
}
