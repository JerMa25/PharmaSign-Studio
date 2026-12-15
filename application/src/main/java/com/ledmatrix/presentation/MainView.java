package com.ledmatrix.presentation;

import com.ledmatrix.application.validation.Dimensions;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.HardwareAdaptedOutput;
import com.ledmatrix.domain.HardwareMemory;
import com.ledmatrix.domain.HardwareProfile;
import com.ledmatrix.presentation.WorkspaceModel.Tool;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.ToolBar;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

/**
 * Espace de travail (SCR-03, maquettes 3, 4 et 7). Reprend la disposition du prototype de Tasse
 * (outils à gauche, grille au centre, aperçu et binaire à droite) et la complète d'après ses
 * maquettes : menus, barre d'outils, étapes 1 à 4, tableau Ligne / Bits / Hexadécimal, barre
 * d'état, enregistrer / ouvrir, rétablir. Toute action passe par WorkspaceModel.
 */
final class MainView {

    /** Une ligne du tableau « Données binaires » : une adresse de l'image affichée, un octet par mémoire du montage. */
    record BinaryRow(String address, List<String> bytes, String leds) {
    }

    private final Stage stage;
    private final WorkspaceModel model;
    private final BorderPane root = new BorderPane();
    private final GridView grid = new GridView();
    private final MatrixCanvas preview = new MatrixCanvas(true);
    private final TableView<BinaryRow> table = new TableView<>();
    private final ToggleGroup tools = new ToggleGroup();
    private final Label gridTitle = new Label();
    private final Label previewCount = new Label();
    private final Label binarySize = new Label();
    /** Image du montage affichée dans le tableau (défilement : 1 à la longueur du cycle). */
    private final javafx.scene.control.Spinner<Integer> imageSpinner = new javafx.scene.control.Spinner<>(1, 1, 1);
    private final Label imageInfo = new Label();
    private final Label tableMessage = new Label();
    private HardwareAdaptedOutput shownOutput;
    private final ComboBox<String> montageChoice = new ComboBox<>();
    private MenuItem exportItem;
    private int shownHardware = -1;
    private final LocalPreferences preferences;
    private final Label statusMatrix = new Label();
    private final Label statusLit = new Label();
    private final Label statusPosition = new Label();
    private final Label statusSaved = new Label();
    private final Label zoomLabel = new Label();
    private final Button undoButton = new Button("↶");
    private final Button redoButton = new Button("↷");
    private final Consumer<Path> openFolder;
    private final Runnable showHome;
    private final ErrorReporter errors;
    private final Button[] steps = new Button[4];
    private final Zoom zoom = new Zoom();
    private TabPane tabs;
    private LibraryPanel library;
    private TextPanel textPanel;
    private AnimationPanel animationPanel;
    /** Aperçu animé (onglet Animation) : joue les étapes à la cadence du montage. */
    private final javafx.beans.property.BooleanProperty playing = new javafx.beans.property.SimpleBooleanProperty();
    private final javafx.animation.Timeline player = new javafx.animation.Timeline();
    private List<com.ledmatrix.domain.BinaryRepresentation> playSteps = List.of();
    private int playIndex;
    private Region left;
    private Region right;
    private Path lastExportFolder;
    /** Vrai après un export réussi, jusqu'à la prochaine modification (étape 4 cochée). */
    private boolean exported;
    private boolean refreshPending;
    private int shownRows = -1;
    private int shownColumns = -1;
    private int cursorRow = -1;
    private int cursorCol = -1;
    /** Vrai quand l'utilisateur a choisi une ligne du tableau (étape 3 cochée). */
    private boolean verified;

    MainView(Stage stage, WorkspaceModel model, Consumer<Path> openFolder, Runnable showHome, ErrorReporter errors,
             LocalPreferences preferences) {
        this.errors = errors;
        this.stage = stage;
        this.model = model;
        this.preferences = preferences;
        // Montage choisi lors de la dernière session (UXD D-19), s'il est toujours proposé.
        preferences.hardwareProfile().ifPresent(name -> {
            int index = model.hardwareChoices().stream().map(HardwareProfile::name).toList().indexOf(name);
            if (index >= 0) {
                model.selectHardware(index);
            }
        });
        // Horloges réglées pour chaque montage (UXD D-23) ; sans réglage, celle du schéma.
        List<HardwareProfile> montages = model.hardwareChoices();
        for (int i = 0; i < montages.size(); i++) {
            int index = i;
            preferences.clock(montages.get(i).name()).ifPresent(c -> model.useClock(index, c.clock()));
        }
        this.openFolder = openFolder;
        this.showHome = showHome;
        root.setTop(new VBox(menus(), toolbar()));
        root.setLeft(leftPanel());
        root.setCenter(center());
        root.setRight(rightPanel());
        root.setBottom(statusBar());
        model.addListener(this::modelChanged);
        player.setCycleCount(javafx.animation.Animation.INDEFINITE);
        playing.addListener((o, was, on) -> {
            if (on) {
                guarded(this::startPlayback);
            } else {
                player.stop();
                refresh();
            }
        });
        root.addEventFilter(KeyEvent.KEY_PRESSED, this::zoomKeys);
        // UXD tableau 11 : de 1024 à 1440 px, panneaux latéraux de largeur réduite
        stage.widthProperty().addListener((o, a, w) -> adaptPanels(w.doubleValue()));
        adaptPanels(stage.getWidth());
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
        left.setPrefWidth(compact ? 320 : 340);
        right.setPrefWidth(compact ? 320 : 400);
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

    // ================================================================== construction

    private MenuBar menus() {
        Menu file = new Menu(Texts.get("menu.file"));
        file.getItems().addAll(
                item(Texts.get("menu.new"), "Shortcut+N", this::newPattern),
                item(Texts.get("menu.open"), "Shortcut+O", this::openProject),
                item(Texts.get("dialog.save"), "Shortcut+S", this::save),
                item(Texts.get("menu.saveAs"), "Shortcut+Shift+S", this::saveAs),
                exportItem = item(exportLabel(), "Shortcut+E", this::export),
                new javafx.scene.control.SeparatorMenuItem(),
                item(Texts.get("menu.home"), null, () -> {
                    if (confirmDiscard()) {
                        model.closeDocument();   // sinon « Enregistrer ? » serait reposé au prochain « Nouveau »
                        showHome.run();
                    }
                }),
                item(Texts.get("menu.quit"), "Shortcut+Q", () -> {
                    if (confirmDiscard()) {   // stage.close() ne passe pas par la demande de fermeture
                        stage.close();
                    }
                }));
        Menu edit = new Menu(Texts.get("menu.edit"));
        edit.getItems().addAll(
                item(Texts.get("menu.undo"), "Shortcut+Z", model::undo),
                item(Texts.get("menu.redo"), "Shortcut+Y", model::redo),
                item(Texts.get("menu.clear"), null, model::clear),
                item(Texts.get("menu.invert"), null, model::invert));
        Menu matrix = new Menu(Texts.get("menu.matrix"));
        matrix.getItems().addAll(item(Texts.get("menu.resize"), null, this::resize), item(Texts.get("menu.clock"), null, this::editClock));
        Menu view = new Menu(Texts.get("menu.view"));
        view.getItems().addAll(item(Texts.get("menu.zoomIn"), "Shortcut+PLUS", () -> zoom(+1)), item(Texts.get("menu.zoomOut"), "Shortcut+MINUS", () -> zoom(-1)),
                item(Texts.get("menu.zoomReset"), "Shortcut+0", () -> zoom(0)), new javafx.scene.control.SeparatorMenuItem(), ledTintMenu());
        Menu help = new Menu(Texts.get("menu.help"));
        help.getItems().add(item(Texts.get("menu.shortcuts"), "F1", this::shortcuts));
        return new MenuBar(file, edit, matrix, view, help);
    }

    /**
     * Teinte des LED de l'aperçu, celle des matrices de Proteus (UXD D-20). Préférence locale : elle
     * ne change ni le projet ni les fichiers exportés.
     */
    private Menu ledTintMenu() {
        Menu menu = new Menu(Texts.get("menu.ledTint"));
        ToggleGroup group = new ToggleGroup();
        for (LedTint tint : LedTint.values()) {
            javafx.scene.control.RadioMenuItem choice = new javafx.scene.control.RadioMenuItem(tint.label());
            choice.setToggleGroup(group);
            choice.setSelected(tint == Appearance.palette().tint());
            choice.setOnAction(e -> guarded(() -> {
                Appearance.tint(tint);
                preferences.ledTint(tint);
            }));
            menu.getItems().add(choice);
        }
        return menu;
    }

    private String exportLabel() {
        return Texts.get("menu.export", "memories", HardwareTexts.names(model.hardware()));
    }

    private MenuItem item(String text, String accelerator, Runnable action) {
        MenuItem i = new MenuItem(text);
        if (accelerator != null) {
            i.setAccelerator(KeyCombination.keyCombination(accelerator));
        }
        i.setOnAction(e -> guarded(action));
        return i;
    }

    private ToolBar toolbar() {
        undoButton.setOnAction(e -> guarded(model::undo));
        redoButton.setOnAction(e -> guarded(model::redo));
        undoButton.setAccessibleText(Texts.get("menu.undo"));
        redoButton.setAccessibleText(Texts.get("menu.redo"));
        Help.tip(undoButton, Texts.get("main.undo.tip"));
        Help.tip(redoButton, Texts.get("main.redo.tip"));
        Help.tip(zoomLabel, Texts.get("main.zoom.tip"));
        Button zoomOut = Help.tip(button("−", () -> zoom(-1)), Texts.get("main.zoomOut.tip"));
        Button zoomIn = Help.tip(button("+", () -> zoom(+1)), Texts.get("main.zoomIn.tip"));
        zoomOut.setAccessibleText(Texts.get("menu.zoomOut"));
        zoomIn.setAccessibleText(Texts.get("menu.zoomIn"));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return new ToolBar(
                Help.tip(button(Texts.get("main.new"), this::newPattern), Texts.get("main.new.tip")),
                Help.tip(button(Texts.get("main.open"), this::openProject), Texts.get("main.open.tip")),
                Help.tip(button(Texts.get("dialog.save"), this::save), Texts.get("main.save.tip")),
                new Separator(), undoButton, redoButton,
                new Separator(), zoomOut, zoomLabel, zoomIn,
                spacer, step(0, "main.step.matrix", "main.step.matrix.tip", this::resize),
                step(1, "main.step.pattern", "main.step.pattern.tip", this::goToDrawing),
                step(2, "main.step.check", "main.step.check.tip", this::goToBinary),
                step(3, "main.step.export", "main.step.export.tip", this::export));
    }

    /** Les étapes sont aussi des raccourcis (D-06) : chaque bouton mène à son étape. */
    private Button step(int i, String key, String tipKey, Runnable action) {
        String text = Texts.get(key);
        steps[i] = Help.tip(button(text, action), Texts.get(tipKey));
        steps[i].getStyleClass().add("etape");
        steps[i].setUserData(text);
        return steps[i];
    }

    private void goToDrawing() {
        tabs.getSelectionModel().select(0);
        grid.requestFocus();
    }

    /** Étape 3 : sélectionne la 1re ligne du tableau des octets du montage. */
    private void goToBinary() {
        table.requestFocus();
        table.getSelectionModel().select(0);
        table.scrollTo(0);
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
            steps[i].setText(done[i] ? "✓ " + base : base);
            steps[i].getStyleClass().setAll("button", "etape", i == current ? "etape-active" : done[i] ? "etape-faite" : "etape");
        }
    }

    private Region leftPanel() {
        Label toolsTitle = new Label(Texts.get("main.tool"));
        VBox draw = new VBox(8, toolsTitle,
                tool("main.tool.toggle", "main.tool.toggle.tip", Tool.TOGGLE, true),
                tool("main.tool.on", "main.tool.on.tip", Tool.ON, false),
                tool("main.tool.off", "main.tool.off.tip", Tool.OFF, false),
                new Separator(), new Label(Texts.get("main.quickActions")),
                Help.tip(button(Texts.get("menu.invert"), model::invert), Texts.get("main.invert.tip")),
                Help.tip(button(Texts.get("menu.clear"), model::clear), Texts.get("main.clear.tip")));
        draw.getStyleClass().add("panneau");
        draw.getChildren().stream().filter(n -> n instanceof Region).forEach(n -> ((Region) n).setMaxWidth(Double.MAX_VALUE));
        Tab drawTab = Help.tip(new Tab(Texts.get("main.tab.draw"), scrollable(draw)), Texts.get("main.tab.draw.tip"));
        library = new LibraryPanel(model, stage);
        Tab libraryTab = Help.tip(new Tab(Texts.get("main.tab.library"), scrollable(library)), Texts.get("main.tab.library.tip"));
        libraryTab.setOnSelectionChanged(e -> {
            if (libraryTab.isSelected()) {
                library.reload();
            }
        });
        textPanel = new TextPanel(model);
        Tab textTab = Help.tip(new Tab(Texts.get("main.tab.text"), scrollable(textPanel)), Texts.get("main.tab.text.tip"));
        animationPanel = new AnimationPanel(model, this::guarded, playing, this::editClock);
        Tab animationTab = Help.tip(new Tab(Texts.get("main.tab.animation"), scrollable(animationPanel)), Texts.get("main.tab.animation.tip"));
        tabs = new TabPane(drawTab, libraryTab, textTab, animationTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        left = tabs;
        return tabs;
    }

    /** Petite fenêtre (1024 × 640) : le contenu se resserre, puis défile ; rien ne disparaît sous le bord. */
    private static ScrollPane scrollable(Region content) {
        ScrollPane s = new ScrollPane(content);
        s.setFitToWidth(true);
        s.setFitToHeight(true);
        s.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return s;
    }

    private ToggleButton tool(String key, String tipKey, Tool tool, boolean selected) {
        ToggleButton t = Help.tip(new ToggleButton(Texts.get(key)), Texts.get(tipKey));
        t.setUserData(tool);
        t.setToggleGroup(tools);
        t.setSelected(selected);
        t.setMaxWidth(Double.MAX_VALUE);
        return t;
    }

    private Tool currentTool() {
        return tools.getSelectedToggle() == null ? Tool.TOGGLE : (Tool) tools.getSelectedToggle().getUserData();
    }

    private Region center() {
        gridTitle.getStyleClass().add("titre-panneau");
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
        VBox box = new VBox(8, Help.titled(gridTitle, Help.bubble(Texts.get("main.drawHelp"))), grid);
        VBox.setVgrow(grid, Priority.ALWAYS);
        box.setPadding(new Insets(12, 12, 8, 12));
        return box;
    }

    private Region rightPanel() {
        Label previewTitle = new Label(Texts.get("main.preview"));
        previewTitle.getStyleClass().add("titre-panneau");
        ScrollPane previewBox = new ScrollPane(new StackPane(preview));
        previewBox.setPrefViewportHeight(180);
        previewBox.setMinHeight(Region.USE_PREF_SIZE);   // c'est le tableau qui rétrécit, pas l'aperçu
        previewBox.setFitToWidth(true);
        previewBox.getStyleClass().add("fond-apercu");   // jeton couleur/aperçu-fond (theme.css)

        Label binaryTitle = new Label(Texts.get("main.binary"));
        binaryTitle.getStyleClass().add("titre-panneau");
        binarySize.getStyleClass().add("binaire");
        rebuildColumns();
        table.getStyleClass().add("binaire");
        // Pas de colonnes rétrécies : le tableau défile plutôt que de tronquer les octets.
        table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        tableMessage.setWrapText(true);
        tableMessage.getStyleClass().add("message-erreur");
        tableMessage.setPadding(new Insets(8));
        table.setPlaceholder(tableMessage);
        table.getSelectionModel().selectedIndexProperty().addListener((o, a, i) -> {
            if (i.intValue() >= 0 && !verified) {
                verified = true;
                refreshSteps();
            }
        });
        VBox.setVgrow(table, Priority.ALWAYS);

        // Image du montage à afficher (un défilement en compte colonnes + 16).
        imageSpinner.setEditable(true);
        imageSpinner.setPrefWidth(90);
        imageSpinner.valueProperty().addListener((o, a, v) -> {
            if (shownOutput != null && v != null) {
                refreshTable(shownOutput, v - 1);
            }
        });
        imageInfo.getStyleClass().add("secondaire");
        Label imageLabel = new Label(Texts.get("main.image"));
        imageLabel.setMinWidth(Region.USE_PREF_SIZE);
        imageSpinner.setMinWidth(Region.USE_PREF_SIZE);
        HBox imageBar = new HBox(8, imageLabel, imageSpinner, imageInfo);
        imageBar.setAlignment(Pos.CENTER_LEFT);

        Button export = Help.tip(button(Texts.get("main.export"), this::export), Texts.get("main.export.tip"));
        export.getStyleClass().add("primaire");
        export.setMaxWidth(Double.MAX_VALUE);
        // Titre, montage et taille sur des lignes distinctes : rien n'est tronqué dans un panneau étroit (1024 px).
        binarySize.getStyleClass().add("secondaire");
        VBox box = new VBox(8, header(Help.titled(previewTitle, Help.bubble(Texts.get("main.preview.help"))), previewCount), previewBox,
                Help.titled(binaryTitle, Help.bubble(Texts.get("main.binary.help"))),
                montageBar(), binarySize, imageBar, table, export);
        box.setPadding(new Insets(12));
        right = box;
        return box;
    }

    /**
     * Choix du montage pour lequel on exporte (U7 seule, ou U4 et U5). Caché s'il n'y en a qu'un.
     * Le choix est gardé pour la prochaine session (UXD D-19).
     */
    private VBox montageBar() {
        Label label = new Label(Texts.get("main.montage"));
        label.setMinWidth(Region.USE_PREF_SIZE);
        label.setLabelFor(montageChoice);
        List<HardwareProfile> choices = model.hardwareChoices();
        montageChoice.getItems().setAll(choices.stream().map(HardwareTexts::label).toList());
        montageChoice.getSelectionModel().select(model.hardwareIndex());
        montageChoice.setMaxWidth(Double.MAX_VALUE);
        montageChoice.setAccessibleText(Texts.get("main.montage.accessible"));
        Help.tip(montageChoice, Texts.get("main.montage.tooltip"));
        montageChoice.getSelectionModel().selectedIndexProperty().addListener((o, a, i) -> {
            int index = i.intValue();
            if (index >= 0 && index != model.hardwareIndex()) {
                guarded(() -> {
                    model.selectHardware(index);
                    preferences.hardwareProfile(choices.get(index).name());
                });
            }
        });
        VBox bar = new VBox(4, label, montageChoice);
        bar.setVisible(choices.size() > 1);
        bar.setManaged(choices.size() > 1);
        return bar;
    }

    /** Une colonne par mémoire du montage choisi : leur nombre et leurs titres viennent du profil. */
    private void rebuildColumns() {
        List<TableColumn<BinaryRow, String>> columns = new java.util.ArrayList<>();
        columns.add(column(Texts.get("main.column.address"), BinaryRow::address, 70));
        List<HardwareMemory> memories = model.hardware().memories();
        for (int i = 0; i < memories.size(); i++) {
            int index = i;
            HardwareMemory memory = memories.get(i);
            columns.add(column(memory.name() + " (" + memory.leds() + ")", row -> row.bytes().get(index), 122));
        }
        columns.add(column(Texts.get("main.column.leds"), BinaryRow::leds, 130));
        table.getColumns().setAll(columns);
        shownHardware = model.hardwareIndex();
    }

    private HBox header(javafx.scene.Node title, Label info) {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        info.getStyleClass().add("secondaire");
        return new HBox(title, spacer, info);
    }

    private static TableColumn<BinaryRow, String> column(String title, java.util.function.Function<BinaryRow, String> value, int width) {
        TableColumn<BinaryRow, String> c = new TableColumn<>(title);
        c.setCellValueFactory(d -> new javafx.beans.property.ReadOnlyStringWrapper(value.apply(d.getValue())));
        c.setPrefWidth(width);
        c.setSortable(false);
        return c;
    }

    private Region statusBar() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(statusMatrix, statusLit, statusPosition, spacer, statusSaved);
        bar.getStyleClass().add("barre-etat");
        return bar;
    }

    private Button button(String text, Runnable action) {
        Button b = new Button(text);
        b.setOnAction(e -> guarded(action));
        return b;
    }

    // ================================================================== affichage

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
            grid.show(MatrixCanvas.Grid.of(model), zoom.cell(), cursorRow, cursorCol, -1,
                    model.isBand() ? model.matrix().columns() : 0);
        }
    }

    void refresh() {
        refreshPending = false;
        if (!model.hasPattern()) {
            playing.set(false);
            return;
        }
        if (cursorRow >= model.rows() || cursorCol >= model.columns()) {
            cursorRow = cursorCol = -1;
        }
        boolean resized = model.rows() != shownRows || model.columns() != shownColumns;
        animationPanel.refresh();
        if (model.hardwareIndex() != shownHardware) {   // autre montage : autres mémoires, donc autres colonnes
            table.getItems().clear();
            rebuildColumns();
            exportItem.setText(exportLabel());
            montageChoice.getSelectionModel().select(shownHardware);
        }
        refreshGrid();
        if (playing.get()) {
            guarded(this::startPlayback);   // le document a changé : on rejoue ce qu'il est devenu
        } else {
            preview.drawLeds(MatrixCanvas.Grid.of(model), model.columns() > 32 ? 5 : 10, model.isBand() ? model.matrix().columns() : 0);
        }

        int lit = model.litCount(), total = model.rows() * model.columns();
        gridTitle.setText(Texts.get("main.gridTitle", "rows", model.rows(), "columns", model.columns()));
        previewCount.setText(Texts.count("main.lit", lit));
        refreshBinary();

        statusMatrix.setText(Texts.get("main.status.matrix", "rows", model.matrix().rows(), "columns", model.matrix().columns())
                + (model.isBand() ? " · " + Texts.get("main.status.band", "columns", model.columns()) : ""));
        statusLit.setText(Texts.get("main.status.lit", "lit", lit, "total", total));
        statusPosition.setText(Texts.get("main.status.position", "position", cursorRow < 0 ? Texts.get("main.status.noPosition")
                : Texts.get("main.status.cell", "row", cursorRow + 1, "column", cursorCol + 1)));
        statusSaved.setText(exported ? Texts.get("main.status.exported") : model.isDirty() ? Texts.get("dialog.unsaved")
                : model.projectFile().isPresent() ? Texts.get("main.status.saved") : Texts.get("main.status.new"));
        statusSaved.getStyleClass().setAll("label", model.isDirty() && !exported ? "message-erreur" : "message-succes");
        undoButton.setDisable(!model.canUndo());
        redoButton.setDisable(!model.canRedo());
        zoomLabel.setText(Texts.get("main.zoom", "percent", zoom.percent()));
        refreshSteps();
        stage.setTitle(Texts.get("main.windowTitle", "document", model.isDirty() ? model.documentName() + "*" : model.documentName(),
                "app", Texts.get("app.name")));
        if (resized) {
            shownRows = model.rows();
            shownColumns = model.columns();
            library.matrixChanged();
            textPanel.matrixChanged();
        }
    }

    /**
     * Joue dans l'aperçu ce que montrera le panneau : chaque étape tenue autant d'images que dans les
     * fichiers exportés, à la durée d'une image du montage (100 ms, indicatif, si elle est inconnue).
     * Lecture lancée par l'utilisateur et arrêtable à tout moment (WCAG 2.2.2).
     */
    private void startPlayback() {
        player.stop();
        HardwareAdaptedOutput output;
        try {
            output = model.adapted();
        } catch (OperationException e) {
            playing.set(false);
            throw e;
        }
        playSteps = model.playbackSteps();
        int hold = Math.max(1, output.cycleImages() / Math.max(1, output.steps()));
        java.time.Duration image = output.profile().imageDuration().orElse(java.time.Duration.ofMillis(100));
        double millis = image.toNanos() / 1e6 * hold;
        playIndex = 0;
        player.getKeyFrames().setAll(new javafx.animation.KeyFrame(javafx.util.Duration.millis(millis), e -> showStep()));
        showStep();
        player.play();
    }

    private void showStep() {
        if (playSteps.isEmpty()) {
            return;
        }
        var step = playSteps.get(playIndex % playSteps.size());
        preview.drawLeds(MatrixCanvas.Grid.of(step), step.columns() > 32 ? 5 : 10);
        playIndex = (playIndex + 1) % playSteps.size();
    }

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
            binarySize.setText(Texts.get("main.notExportable"));
            tableMessage.setText(Dialogs.MESSAGES.message(e.error()));
            table.getItems().clear();
            imageSpinner.setDisable(true);
            imageInfo.setText("");
            return;
        }
        shownOutput = output;
        binarySize.setText(HardwareTexts.size(output.profile()));
        var factory = (javafx.scene.control.SpinnerValueFactory.IntegerSpinnerValueFactory) imageSpinner.getValueFactory();
        int images = output.scrolling() ? output.cycleImages() : 1;
        factory.setMax(images);
        imageSpinner.setDisable(images == 1);
        boolean animated = model.isAnimated();
        imageInfo.setText(output.scrolling() ? Texts.get(animated ? "main.imageInfo.animation" : "main.imageInfo.scroll", "images", images)
                : Texts.get("main.imageInfo.fixed"));
        imageInfo.setTooltip(Help.tooltip(output.scrolling()
                ? Texts.get(animated ? "main.imageInfo.cycle" : "main.imageInfo.pass", "images", images)
                        + (output.repetitions() > 1 ? Texts.get("main.imageInfo.repeated", "repetitions", output.repetitions()) : "")
                        + Texts.get("main.imageInfo.read", "read", output.profile().imagesRead())
                : Texts.get("main.imageInfo.copied")));
        refreshTable(output, Math.min(imageSpinner.getValue(), images) - 1);
    }

    /** Ne remplace que les lignes qui ont changé : la sélection et le défilement du tableau sont conservés. */
    private void refreshTable(HardwareAdaptedOutput output, int image) {
        List<BinaryRow> rows = BinaryRows.of(output, image);
        if (table.getItems().size() != rows.size()) {
            table.setItems(FXCollections.observableArrayList(rows));
            return;
        }
        for (int i = 0; i < rows.size(); i++) {
            if (!rows.get(i).equals(table.getItems().get(i))) {
                table.getItems().set(i, rows.get(i));
            }
        }
    }

    // ================================================================== actions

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
        NewMatrixDialog dialog = new NewMatrixDialog(model, Texts.get("newMatrix.title"), r, c);
        dialog.initOwner(stage);
        var d = dialog.showAndWait();
        if (d.isEmpty()) {
            return false;
        }
        try {
            model.newMatrix(d.get().rows(), d.get().columns());
            return true;
        } catch (OperationException e) {
            Dialogs.error(stage, Texts.get("dialog.operationImpossible"), e);
            return false;
        }
    }

    /** Horloge du montage choisi : fréquence et diviseur (UXD D-23). Préférence du poste. */
    private void editClock() {
        int index = model.hardwareIndex();
        String name = model.hardware().name();
        ClockDialog dialog = new ClockDialog(model.hardware(), model.schematicClock());
        dialog.initOwner(stage);
        dialog.showAndWait().ifPresent(choice -> guarded(() -> {
            if (choice.schematic()) {
                model.useSchematicClock(index);
                preferences.forgetClock(name);
            } else {
                model.useClock(index, choice.setting().clock());
                preferences.clock(name, choice.setting());
            }
        }));
    }

    private void resize() {
        NewMatrixDialog dialog = new NewMatrixDialog(model, Texts.get("resize.title"), model.matrix().rows(), model.matrix().columns());
        dialog.initOwner(stage);
        dialog.showAndWait().ifPresent(this::resizeTo);
    }

    /** SCR-09 (maquette 9) : annonce les LED perdues avant de couper. */
    private void resizeTo(Dimensions d) {
        int lost = model.ledsLostByResize(d.rows(), d.columns());
        if (lost > 0 && !Dialogs.confirm(stage, Texts.get("resize.lost.title", "lost", lost),
                Texts.get("resize.lost.text", "rows", d.rows(), "columns", d.columns()), Texts.get("resize.confirm"))) {
            return;
        }
        guarded(() -> model.resize(d.rows(), d.columns()));
    }

    /** Renvoie vrai si un projet a été ouvert. */
    boolean openProject() {
        if (!confirmDiscard()) {
            return false;
        }
        FileChooser chooser = chooser(Texts.get("main.openProject"), Texts.get("main.projectFilter"), "*.ledproj");
        File f = chooser.showOpenDialog(stage);
        return f != null && openFile(f.toPath());
    }

    /** Ouvre un .ledproj ; une erreur (MSG-08, MSG-09, MSG-15) est affichée et le document courant reste intact. */
    boolean openFile(Path path) {
        try {
            model.open(path);
            return true;
        } catch (OperationException e) {
            Dialogs.error(stage, Texts.get("main.openFailed"), e);
            return false;
        }
    }

    private void save() {
        if (model.projectFile().isPresent()) {
            guarded(() -> model.save(model.projectFile().get()));
        } else {
            saveAs();
        }
    }

    private void saveAs() {
        FileChooser chooser = chooser(Texts.get("main.saveProject"), Texts.get("main.projectFilter"), "*.ledproj");
        chooser.setInitialFileName(model.suggestedBaseName() + ".ledproj");
        File f = chooser.showSaveDialog(stage);
        if (f != null) {
            withExtension(f.toPath(), ".ledproj", path -> guarded(() -> model.save(path)));
        }
    }

    /** Étape 4 : dialogue d'export de la maquette 10 (ExportDialog). */
    private void export() {
        Path folder = lastExportFolder != null ? lastExportFolder
                : model.projectFile().map(p -> p.toAbsolutePath().getParent()).orElse(Path.of(System.getProperty("user.home")));
        ExportDialog dialog = new ExportDialog(model, folder, openFolder);
        dialog.initOwner(stage);
        dialog.showAndWait().ifPresent(files -> {
            lastExportFolder = files.paths().getFirst().toAbsolutePath().getParent();
            exported = true;
            refresh();
            statusSaved.setText(Texts.get("main.status.exportedFiles", "files",
                    String.join(", ", files.paths().stream().map(f -> f.getFileName().toString()).toList())));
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
        if (Files.exists(target) && !Dialogs.confirm(stage, Texts.get("dialog.replaceFile"),
                Texts.get("dialog.replaceFile.text", "name", target.getFileName()), Texts.get("dialog.replace"))) {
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
