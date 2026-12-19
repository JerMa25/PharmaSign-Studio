package com.ledmatrix.presentation;

import com.ledmatrix.application.port.RecentProject;
import com.ledmatrix.application.usecase.ExportedFiles;
import com.ledmatrix.application.validation.Dimensions;
import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.MatrixLimits;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.application.validation.ValidationResult;
import com.ledmatrix.domain.AnimatedPattern;
import com.ledmatrix.domain.AnimationComposer;
import com.ledmatrix.domain.AnimationEffect;
import com.ledmatrix.domain.BinaryRepresentation;
import com.ledmatrix.domain.CellState;
import com.ledmatrix.domain.HardwareAdaptedOutput;
import com.ledmatrix.domain.HardwareProfile;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternAnimator;
import com.ledmatrix.domain.PatternCategory;
import com.ledmatrix.domain.PatternOrigin;
import com.ledmatrix.domain.PatternSummary;
import com.ledmatrix.domain.Project;
import com.ledmatrix.domain.ScreenSharing;
import com.ledmatrix.domain.TextInput;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Modèle de l'espace de travail (SCR-03) : l'état de l'écran et sa logique, SANS JavaFX.
 *
 * <p>Repris du prototype de Tasse (outils Basculer / Allumer / Éteindre, glissé, annuler limité à
 * 50, inverser, effacer), mais branché sur les cas d'utilisation : le binaire vient de
 * GenerateBinaryUseCase (moteur), les fichiers de Save/Open/ExportBinaryUseCase, le texte de
 * ConvertTextToPatternUseCase, la bibliothèque de BrowsePatternLibrary/LoadPatternUseCase.</p>
 *
 * <p>Deux notions distinctes : la MATRICE (taille du panneau, choisie par l'utilisateur) et le
 * MOTIF (ce qui est dessiné). Elles ne diffèrent que pour un texte plus large que la matrice,
 * qui devient une bande (UXD D-02). L'historique mémorise les deux.</p>
 *
 * <p>Annuler / rétablir (D-04), redimensionner (SCR-09), adapter un motif (SCR-08) : propositions
 * de l'UXD absentes du SDD ; elles sont faites ici, côté interface, par copie de motifs.</p>
 */
public final class WorkspaceModel {

    /** Outil de clic sur la grille (UXD CMP-03). */
    public enum Tool { TOGGLE, ON, OFF }

    /** Les trois choix du dialogue « Adapter un motif » (SCR-08, maquette 8). */
    public enum Placement { CENTER, TOP_LEFT, RESIZE_MATRIX }

    /** Point fixe quand on change les dimensions (SCR-09). */
    public enum Anchor { TOP_LEFT, CENTER }

    /** Taille double (UXD SCR-06, D-09) : proposée à partir de 16 lignes ; chaque LED devient un carré de 2 × 2. */
    static final int DOUBLE_MIN_ROWS = 16;
    private static final int GLYPH_ROWS = 7;

    /** Colonnes vides entre deux éléments d'une composition. */
    static final int GAP = 2;

    /** Une entrée d'historique : le motif, la matrice, l'effet et le texte en cours d'ajout d'alors. */
    private record Snapshot(Pattern pattern, MatrixConfiguration matrix, AnimationEffect effect, AddedText added,
                            List<Scene> scenes, int scene) {
    }

    /**
     * Une animation du fichier (demande du 16 déc. 2026) : elles se jouent l'une après l'autre. Son motif n'est
     * jamais modifié ici : celle que l'on édite est copiée dans pattern / matrix / effect.
     */
    private record Scene(Pattern pattern, MatrixConfiguration matrix, AnimationEffect effect) {
    }

    /**
     * Texte en cours d'ajout, et ce qu'il y avait avant lui : chaque lettre tapée refait « avant + texte »,
     * au lieu d'ajouter le texte une deuxième fois.
     */
    private record AddedText(Pattern before, MatrixConfiguration matrix, String text, boolean doubled) {
    }

    static final int HISTORY_LIMIT = 50;
    static final String UNTITLED = "Sans titre";
    static final String PROJECT_EXTENSION = ".ledproj";

    private final ApplicationServices app;
    private final List<Runnable> listeners = new ArrayList<>();
    private final Deque<Snapshot> undoStack = new ArrayDeque<>();
    private final Deque<Snapshot> redoStack = new ArrayDeque<>();

    private static final System.Logger LOG = System.getLogger(WorkspaceModel.class.getName());

    private Pattern pattern;
    private MatrixConfiguration matrix;
    private AnimationEffect effect = AnimationEffect.NONE;
    /** Images calculées pour le motif et l'effet courants ; null après un changement. */
    private List<Pattern> frames;
    /** Toutes les animations ; celle d'indice {@code scene} y est périmée, voir {@link #allScenes}. Null : une seule. */
    private List<Scene> scenes;
    private int scene;
    /** Images des animations que l'on n'édite pas : elles ne changent pas, inutile de les recalculer à chaque LED. */
    private final Map<Scene, Map<Integer, List<Pattern>>> otherFrames = new WeakHashMap<>();
    /** null dès que le motif change autrement que par ce texte. */
    private AddedText added;
    private Path projectFile;
    private UUID projectId;
    private Instant createdAt;
    private boolean dirty;
    private CellState strokeState;
    private boolean strokeRemembered;

    public WorkspaceModel(ApplicationServices app) {
        this.app = Objects.requireNonNull(app);
    }

    // ------------------------------------------------------------------ écouteurs

    /** La vue s'abonne ici pour se redessiner après chaque changement. */
    public void addListener(Runnable listener) {
        listeners.add(Objects.requireNonNull(listener));
    }

    /** Prévient toutes les vues, même si l'une d'elles échoue (la 1re erreur est relancée ensuite). */
    private void changed() {
        frames = null;
        RuntimeException first = null;
        for (Runnable listener : listeners) {
            try {
                listener.run();
            } catch (RuntimeException e) {
                if (first == null) {
                    first = e;
                }
            }
        }
        if (first != null) {
            throw first;
        }
    }

    // ------------------------------------------------------------------ étape 1 : matrice

    /** Bornes des dimensions (R-03, provisoires), pour les aides sous les champs. */
    public MatrixLimits limits() {
        return app.limits();
    }

    /** Contrôle des champs du dialogue « Nouvelle matrice » (MSG-01, MSG-02), sans exception. */
    public ValidationResult<Dimensions> validateDimensions(String rows, String columns) {
        return app.dimensionValidator().validate(rows, columns);
    }

    /** Nouveau motif vide (ConfigureMatrix puis CreateOrEditPattern). Lève OperationException si hors bornes. */
    public void newMatrix(int rows, int columns) {
        MatrixConfiguration config = app.configureMatrix().execute(rows, columns);
        replaceDocument(app.editPattern().create(config), null, null, null);
    }

    public boolean hasPattern() {
        return pattern != null;
    }

    public Pattern pattern() {
        return requirePattern();
    }

    /** La matrice choisie par l'utilisateur (le panneau). */
    public MatrixConfiguration matrix() {
        requirePattern();
        return matrix;
    }

    /** Vrai si le motif est une bande plus large que la matrice (texte trop long, D-02). */
    public boolean isBand() {
        return columns() > matrix().columns();
    }

    /** Lignes du motif affiché. */
    public int rows() {
        return requirePattern().matrixConfiguration().rows();
    }

    /** Colonnes du motif affiché (celles de la bande, s'il y en a une). */
    public int columns() {
        return requirePattern().matrixConfiguration().columns();
    }

    public boolean isOn(int row, int column) {
        return requirePattern().cellAt(row, column).isOn();
    }

    public int litCount() {
        return countLit(requirePattern(), 0, 0, rows(), columns());
    }

    // ------------------------------------------------------------------ étape 2 : dessin

    /** Début d'un clic ou d'un glissé : une seule entrée d'historique pour tout le glissé. */
    public void startStroke(int row, int column, Tool tool) {
        if (!requirePattern().matrixConfiguration().contains(row, column)) {
            strokeState = null;
            return;
        }
        strokeState = switch (Objects.requireNonNull(tool)) {
            case ON -> CellState.ON;
            case OFF -> CellState.OFF;
            case TOGGLE -> isOn(row, column) ? CellState.OFF : CellState.ON;
        };
        strokeRemembered = false;
        paint(row, column);
    }

    /** Suite du glissé : même état que la 1re cellule. Hors grille : ignoré. */
    public void continueStroke(int row, int column) {
        if (strokeState != null && requirePattern().matrixConfiguration().contains(row, column)) {
            paint(row, column);
        }
    }

    /**
     * Photographie prise au 1er changement RÉUSSI du glissé : un glissé sans effet, ou dont la
     * 1re cellule échoue, ne laisse aucune trace dans l'historique.
     */
    private void paint(int row, int column) {
        if ((strokeState == CellState.ON) != isOn(row, column)) {
            Snapshot before = strokeRemembered ? null : snapshot();
            app.editPattern().changeCellState(pattern, row, column, strokeState);   // une seule cellule : tout ou rien
            if (before != null) {
                remember(before);
                strokeRemembered = true;
            }
            added = null;
            dirty = true;
            changed();
        }
    }

    public void clear() {
        requirePattern();
        modify(() -> app.editPattern().clear(pattern));
    }

    /** Inverser le motif (D-05) : pas d'opération dans le SDD, donc cellule par cellule via le cas d'utilisation. */
    public void invert() {
        requirePattern();
        modify(() -> {
            for (int r = 0; r < rows(); r++) {
                for (int c = 0; c < columns(); c++) {
                    app.editPattern().changeCellState(pattern, r, c, isOn(r, c) ? CellState.OFF : CellState.ON);
                }
            }
        });
    }

    // ------------------------------------------------------------------ texte (C06)

    /** Caractères absents de la police, à surligner (MSG-03) ; n'empêchent pas la conversion. */
    public List<OperationError> textWarnings(String text) {
        return app.convertText().warnings(new TextInput(text));
    }

    /**
     * Convertit le texte pour la matrice courante (ConvertTextToPatternUseCase) et remplace le motif
     * (annulable). Erreurs MSG-04, MSG-13, MSG-14 : OperationException, motif intact.
     */
    public void convertText(String text) {
        Pattern converted = app.convertText().execute(new TextInput(text), matrix());
        modify(() -> pattern = converted);
    }

    /** Vrai si la matrice a assez de lignes pour un texte en taille double. */
    public boolean canDoubleText() {
        return matrix().rows() >= DOUBLE_MIN_ROWS;
    }

    /** Nombre de caractères qui tiennent dans la largeur maximale : 42 en normal, 21 en double (UXD § 6.6). */
    public int maxCharacters(boolean doubled) {
        return (limits().maxColumns() / (doubled ? 2 : 1) + 1) / 6;   // 5 colonnes + 1 vide par caractère
    }

    /**
     * Convertit le texte en taille double (TC-14). Le convertisseur du SDD n'a pas ce paramètre : on lui
     * demande le texte normal, sur 7 lignes, puis chaque LED est agrandie ici en 2 × 2 (côté interface,
     * comme SCR-08 et SCR-09). Mêmes règles ensuite : centré en hauteur, bande si trop large.
     */
    public void convertTextDoubled(String text) {
        Pattern doubled = doubledText(text, matrix());
        modify(() -> pattern = doubled);
    }

    /** Texte en taille double, sur deux fois la hauteur de la police : décor de l'accueil ; ne touche pas au document. */
    Pattern sign(String text) {
        return doubledText(text, new MatrixConfiguration(DOUBLE_MIN_ROWS, 1));
    }

    private Pattern doubledText(String text, MatrixConfiguration panel) {
        Pattern normal = app.convertText().execute(new TextInput(text), new MatrixConfiguration(GLYPH_ROWS, 1));
        if (panel.rows() < DOUBLE_MIN_ROWS) {
            throw new OperationException(OperationError.of(ErrorCode.MATRIX_TOO_SHORT, "required", DOUBLE_MIN_ROWS));
        }
        int width = 2 * normal.matrixConfiguration().columns();
        if (width > limits().maxColumns()) {
            throw new OperationException(OperationError.of(ErrorCode.TEXT_TOO_WIDE, "n", width, "max", limits().maxColumns()));
        }
        MatrixConfiguration target = new MatrixConfiguration(panel.rows(), Math.max(panel.columns(), width));
        return PatternCopies.doubled(normal, target, (panel.rows() - 2 * GLYPH_ROWS) / 2);
    }

    // ------------------------------------------------------------------ composition (demande du 16 déc. 2026)

    /**
     * Écrit un texte APRÈS le motif (annulable). Rappelée pendant la frappe, elle remplace le texte en cours
     * d'ajout ; {@link #endAddedText} le rend définitif. Texte vide : le motif revient comme avant.
     */
    public void addText(String text, boolean doubled) {
        requirePattern();
        if (added == null ? text.isEmpty() : added.text().equals(text) && added.doubled() == doubled) {
            return;
        }
        AddedText run = added != null ? added : new AddedText(pattern, matrix, "", doubled);
        modify(() -> writeAfter(run.before(), run.matrix(), text, doubled));
    }

    /** Le texte en cours d'ajout, ou "" s'il n'y en a pas : c'est ce que doit montrer le champ de texte. */
    public String addedText() {
        return added == null ? "" : added.text();
    }

    public boolean addedTextDoubled() {
        return added != null && added.doubled();
    }

    /** Le texte ajouté fait maintenant partie du motif : le prochain s'écrira après lui. */
    public void endAddedText() {
        added = null;
    }

    /** Pose une image APRÈS le motif (annulable) ; sur une grille vide, la charge simplement. */
    public void addLibraryPattern(Pattern source) {
        if (litCount() == 0) {
            loadLibraryPattern(source);
            return;
        }
        modify(() -> drawAfter(source));
    }

    /** Ajoute un modèle animé APRÈS le motif (annulable). L'effet déjà choisi est gardé. */
    void add(AnimatedStart start) {
        if (litCount() == 0) {
            start(start);
            return;
        }
        modify(() -> {
            if (start.text() == null) {
                drawAfter(libraryPattern(start.patternId()));
            } else {
                writeAfter(pattern, matrix, start.text(), false);
            }
            if (effect == AnimationEffect.NONE) {
                effect = start.effect();
            }
        });
    }

    private void writeAfter(Pattern before, MatrixConfiguration panel, String text, boolean doubled) {
        matrix = panel;
        if (text.isEmpty()) {
            pattern = PatternCopies.copy(before);
        } else {
            boolean blank = PatternCopies.litColumns(before) == null;
            MatrixConfiguration size = blank ? panel : new MatrixConfiguration(Math.max(GLYPH_ROWS, panel.rows()), 1);
            Pattern written = doubled ? doubledText(text, size) : app.convertText().execute(new TextInput(text), size);
            if (blank) {
                pattern = written;
            } else {
                join(before, panel, written, 0, written.matrixConfiguration().columns(), panel.columns());
            }
        }
        added = new AddedText(before, panel, text, doubled);
    }

    private void drawAfter(Pattern source) {
        int[] lit = PatternCopies.litColumns(source);
        if (lit != null) {
            int width = PatternCopies.litColumns(pattern)[1] + 1 + GAP + lit[1] - lit[0] + 1;
            if (width > limits().maxColumns()) {
                throw new OperationException(OperationError.of(ErrorCode.CIRCUIT_TOO_LONG,
                        "columns", width, "max", hardware().maxColumns()));
            }
            join(pattern, matrix, source, lit[0], lit[1] - lit[0] + 1,
                    Math.max(matrix.columns(), source.matrixConfiguration().columns()));
        }
    }

    /** Colle {@code width} colonnes de {@code next} après la dernière colonne allumée de {@code before}, centrées en hauteur. */
    private void join(Pattern before, MatrixConfiguration panel, Pattern next, int from, int width, int panelColumns) {
        int rows = Math.max(panel.rows(), next.matrixConfiguration().rows());
        int at = PatternCopies.litColumns(before)[1] + 1 + GAP;
        if (at + width > limits().maxColumns()) {
            throw new OperationException(OperationError.of(ErrorCode.TEXT_TOO_WIDE, "n", at + width, "max", limits().maxColumns()));
        }
        MatrixConfiguration target = app.configureMatrix().execute(rows, Math.max(panelColumns, at + width));
        Pattern joined = PatternCopies.placed(before, target, (rows - panel.rows()) / 2, 0, before.name(), PatternOrigin.GRAPHICAL, null);
        PatternCopies.draw(next, joined, (rows - next.matrixConfiguration().rows()) / 2, at - from);
        pattern = joined;
        matrix = new MatrixConfiguration(rows, panelColumns);
    }

    // ------------------------------------------------------------------ bibliothèque (C04)

    public List<PatternCategory> libraryCategories() {
        return app.browseLibrary().findCategories();
    }

    public List<PatternSummary> libraryPatterns(String categoryId) {
        return app.browseLibrary().findPatterns(categoryId);
    }

    /** Un motif de la bibliothèque, pour l'aperçu ou pour le poser (LoadPatternUseCase). */
    public Pattern libraryPattern(String patternId) {
        return app.loadPattern().execute(patternId);
    }

    /** Vrai si le motif n'a pas la taille de la matrice : il faut alors le dialogue SCR-08. */
    public boolean needsAdaptation(Pattern libraryPattern) {
        return !libraryPattern.matrixConfiguration().equals(matrix());
    }

    /** LED allumées qui seraient coupées (SCR-08 : « en cas de recadrage, le nombre de LED perdues est annoncé »). */
    public int ledsLostByPlacement(Pattern source, Placement placement) {
        if (placement == Placement.RESIZE_MATRIX) {
            return 0;
        }
        MatrixConfiguration from = source.matrixConfiguration();
        int[] at = origin(source, placement);
        int top = Math.max(0, -at[0]), left = Math.max(0, -at[1]);
        int bottom = Math.min(from.rows(), matrix().rows() - at[0]);
        int right = Math.min(from.columns(), matrix().columns() - at[1]);
        int kept = bottom > top && right > left ? countLit(source, top, left, bottom, right) : 0;
        return countLit(source, 0, 0, from.rows(), from.columns()) - kept;
    }

    /** Aperçu du résultat dans le dialogue SCR-08, sans rien changer au document. */
    public Pattern previewPlacement(Pattern source, Placement placement) {
        if (placement == Placement.RESIZE_MATRIX) {
            return source;
        }
        int[] at = origin(source, placement);
        return PatternCopies.placed(source, matrix(), at[0], at[1], source.name(), source.origin(), source.sourceText());
    }

    /**
     * Chargement en un clic (annulable) : le motif est centré ; s'il est plus grand que la matrice, elle prend
     * sa taille, pour ne couper aucune LED.
     */
    public void loadLibraryPattern(Pattern source) {
        MatrixConfiguration from = source.matrixConfiguration();
        boolean fits = from.rows() <= matrix().rows() && from.columns() <= matrix().columns();
        placeLibraryPattern(source, fits ? Placement.CENTER : Placement.RESIZE_MATRIX);
    }

    /** Pose un motif de la bibliothèque dans la matrice (annulable). RESIZE_MATRIX passe par ConfigureMatrixUseCase. */
    public void placeLibraryPattern(Pattern source, Placement placement) {
        Objects.requireNonNull(source);
        MatrixConfiguration target = placement == Placement.RESIZE_MATRIX
                ? app.configureMatrix().execute(source.matrixConfiguration().rows(), source.matrixConfiguration().columns())
                : matrix();
        int[] at = placement == Placement.RESIZE_MATRIX ? new int[] {0, 0} : origin(source, placement);
        modify(() -> {
            pattern = PatternCopies.placed(source, target, at[0], at[1], source.name(), source.origin(), source.sourceText());
            matrix = target;
        });
    }

    /** Coin haut gauche du motif dans la matrice : centré (négatif s'il dépasse) ou (0, 0). */
    private int[] origin(Pattern source, Placement placement) {
        if (placement != Placement.CENTER) {
            return new int[] {0, 0};
        }
        MatrixConfiguration from = source.matrixConfiguration();
        return new int[] {Math.floorDiv(matrix().rows() - from.rows(), 2), Math.floorDiv(matrix().columns() - from.columns(), 2)};
    }

    // ------------------------------------------------------------------ animations (proposition du 16 déc. 2026)

    /** L'effet choisi ; il s'applique au motif entier, sans le modifier. Le projet le garde (propriété facultative). */
    public AnimationEffect effect() {
        return effect;
    }

    /** Change d'effet (annulable). */
    public void setEffect(AnimationEffect newEffect) {
        requirePattern();
        if (effect != Objects.requireNonNull(newEffect)) {
            remember(snapshot());
            effect = newEffect;
            dirty = true;
            changed();
        }
    }

    /** Vrai si le motif est trop long pour l'effet choisi : il défilera simplement. */
    public boolean effectFallsBack() {
        return fitsPanelHeight(requirePattern()) && animator().fallsBackToScrolling(pattern, effect, maxPages(screens()));
    }

    /**
     * Ce que montre le panneau, image par image. Sans effet : un motif trop large y défile, un petit y est centré (une
     * seule image). Vide si le motif a déjà la taille du panneau, s'il est trop haut ou tout éteint.
     */
    public List<Pattern> animationFrames() {
        if (frames == null) {
            frames = !fitsPanelHeight(requirePattern()) ? List.of()
                    : severalScenes() || effect == AnimationEffect.NONE && !fillsPanel(pattern) ? framesOrStill(pattern, effect, screens())
                    : paced(animator().frames(pattern, effect, maxPages(screens())), pattern, effect, screens());
        }
        return frames;
    }

    /** Une image caractéristique d'un point de départ animé, pour sa vignette. */
    Pattern thumbnail(AnimatedStart start) {
        List<Pattern> images = animator().frames(source(start), start.effect());
        return images.get(images.size() / 5);   // en plein mouvement : les croix se distinguent
    }

    /** Charge un motif ou un texte de pharmacie avec son effet, sur une matrice de la taille du panneau (annulable). */
    void start(AnimatedStart start) {
        Pattern source = source(start);
        MatrixConfiguration panel = app.configureMatrix().execute(hardware().panelRows(), hardware().panelColumns());
        modify(() -> {
            pattern = source;
            matrix = panel;
            effect = start.effect();
        });
    }

    private Pattern source(AnimatedStart start) {
        return start.text() == null ? libraryPattern(start.patternId())
                : app.convertText().execute(new TextInput(start.text()),
                        new MatrixConfiguration(hardware().panelRows(), hardware().panelColumns()));
    }

    private boolean fitsPanelHeight(Pattern p) {
        return p.matrixConfiguration().rows() <= hardware().panelRows();
    }

    private boolean fillsPanel(Pattern p) {
        return p.matrixConfiguration().rows() == hardware().panelRows() && p.matrixConfiguration().columns() == hardware().panelColumns();
    }

    private PatternAnimator animator() {
        return new PatternAnimator(hardware().panelRows(), hardware().panelColumns());
    }

    /** Ce qui sera exporté : l'animation, ou toutes les animations à la suite. Vide pour un motif fixe qui remplit le panneau. */
    private List<BinaryRepresentation> exportedBinaries() {
        Map<Pattern, BinaryRepresentation> known = new IdentityHashMap<>();
        return (severalScenes() ? loopFrames() : animationFrames()).stream()
                .map(f -> known.computeIfAbsent(f, app.generateBinary()::execute)).toList();
    }

    // ------------------------------------------------------------------ plusieurs animations dans un fichier

    public int sceneCount() {
        return scenes == null ? 1 : scenes.size();
    }

    /** Vrai si le fichier contiendra plusieurs animations. */
    public boolean severalScenes() {
        return sceneCount() > 1;
    }

    /** Animations réellement jouées : les grilles vides n'en font pas partie. */
    public int playedScenes() {
        return (int) allScenes().stream().filter(s -> playable(s.pattern())).count();
    }

    public int currentScene() {
        return scene;
    }

    public int maxScenes() {
        return ScreenSharing.maxAnimations(hardware().imagesRead());
    }

    /** Ajoute une animation vide après celle que l'on édite, et passe à elle (annulable). */
    public void addScene() {
        requirePattern();
        if (sceneCount() >= maxScenes()) {
            return;
        }
        modify(() -> {
            List<Scene> all = new ArrayList<>(allScenes());
            Scene empty = new Scene(app.editPattern().create(matrix), matrix, AnimationEffect.NONE);
            all.add(scene + 1, empty);
            show(all, scene + 1);
        });
    }

    /** Supprime l'animation que l'on édite (annulable) ; la dernière ne se supprime pas. */
    public void removeScene() {
        if (severalScenes()) {
            modify(() -> {
                List<Scene> all = new ArrayList<>(allScenes());
                all.remove(scene);
                show(all, Math.min(scene, all.size() - 1));
            });
        }
    }

    /** Passe à une autre animation pour la voir ou la modifier. Rien ne change dans le fichier. */
    public void selectScene(int index) {
        if (index != scene && index >= 0 && index < sceneCount()) {
            added = null;
            strokeState = null;
            show(allScenes(), index);
            changed();
        }
    }

    private void show(List<Scene> all, int index) {
        scenes = List.copyOf(all);
        scene = index;
        Scene s = all.get(index);
        pattern = PatternCopies.copy(s.pattern());   // on dessine dans la copie : l'historique garde l'original
        matrix = s.matrix();
        effect = s.effect();
    }

    private List<Scene> allScenes() {
        Scene current = new Scene(requirePattern(), matrix, effect);
        if (scenes == null) {
            return List.of(current);
        }
        List<Scene> all = new ArrayList<>(scenes);
        all.set(scene, current);
        return all;
    }

    /** Écrans donnés à chaque animation ; 0 pour une grille vide ou trop haute, qui n'est pas jouée. */
    private int[] sharing(List<Scene> all) {
        List<Integer> wanted = new ArrayList<>();
        for (Scene s : all) {
            if (playable(s.pattern())) {
                int columns = s.pattern().matrixConfiguration().columns();
                wanted.add(columns > hardware().panelColumns() ? columns + hardware().panelColumns() : 0);
            }
        }
        int[] result = new int[all.size()];
        if (!wanted.isEmpty()) {
            int[] given = ScreenSharing.share(hardware().imagesRead(), wanted);
            for (int i = 0, k = 0; i < result.length; i++) {
                result[i] = playable(all.get(i).pattern()) ? given[k++] : 0;
            }
        }
        return result;
    }

    private boolean playable(Pattern p) {
        return fitsPanelHeight(p) && PatternCopies.litColumns(p) != null;
    }

    /** Écrans de l'animation que l'on édite : sa part de la boucle. */
    public int screens() {
        return severalScenes() ? sharing(allScenes())[scene] : hardware().imagesRead();
    }

    /** Vrai si le texte défile en sautant des colonnes, faute de temps : il sera difficile à lire. */
    public boolean tooFast() {
        int screens = screens();
        return severalScenes() && screens > 0 && columns() + hardware().panelColumns() > screens
                && animator().scrolls(pattern, effect, maxPages(screens));
    }

    /** Un texte long change de page 3 fois par seconde au plus, même quand il n'a qu'une part de la boucle. */
    private int maxPages(int screens) {
        return PatternAnimator.maxPages(screens, hardware().imageSeconds());
    }

    private List<Pattern> framesOrStill(Pattern p, AnimationEffect e, int screens) {
        return paced(animator().framesOrStill(p, e, maxPages(screens)), p, e, screens);
    }

    /** Au rythme du montage : sur une boucle longue, l'animation se répète au lieu de s'étirer. */
    private List<Pattern> paced(List<Pattern> images, Pattern p, AnimationEffect e, int screens) {
        return animator().paced(images, p, e, maxPages(screens), screens, hardware().imageSeconds());
    }

    /** La boucle entière, une image par écran lu ; vide si toutes les grilles sont vides. */
    public List<Pattern> loopFrames() {
        List<Scene> all = allScenes();
        int[] share = sharing(all);
        List<Pattern> loop = new ArrayList<>();
        for (int i = 0; i < share.length; i++) {
            List<Pattern> images = share[i] == 0 ? List.of() : framesOf(all, i, share[i]);
            for (int s = 0; s < share[i]; s++) {
                loop.add(images.get(AnimationComposer.frameAt(s, images.size(), share[i])));
            }
        }
        return loop;
    }

    private List<Pattern> framesOf(List<Scene> all, int i, int screens) {
        Scene s = all.get(i);
        if (i == scene) {
            return severalScenes() ? animationFrames() : framesOrStill(s.pattern(), s.effect(), screens);
        }
        return otherFrames.computeIfAbsent(s, k -> new HashMap<>())
                .computeIfAbsent(screens, n -> framesOrStill(s.pattern(), s.effect(), n));
    }

    /** Une image de l'animation n° index, à la taille du panneau, pour sa vignette ; éteinte si elle n'est pas jouée. */
    Pattern sceneThumbnail(int index) {
        List<Scene> all = allScenes();
        int screens = sharing(all)[index];
        if (screens == 0) {
            return app.editPattern().create(new MatrixConfiguration(hardware().panelRows(), hardware().panelColumns()));
        }
        List<Pattern> images = framesOf(all, index, screens);
        return images.get(images.size() * 2 / 5);
    }

    AnimationEffect sceneEffect(int index) {
        return allScenes().get(index).effect();
    }

    /** Faux si cette animation est trop grande pour le montage : elle bloque l'export. */
    boolean sceneFits(int index) {
        MatrixConfiguration size = allScenes().get(index).pattern().matrixConfiguration();
        return size.rows() <= hardware().panelRows() && size.columns() <= hardware().maxColumns();
    }

    // ------------------------------------------------------------------ annuler / rétablir

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    public void undo() {
        if (canUndo()) {
            redoStack.push(snapshot());
            restore(undoStack.pop());
        }
    }

    public void redo() {
        if (canRedo()) {
            undoStack.push(snapshot());
            restore(redoStack.pop());
        }
    }

    private Snapshot snapshot() {
        return new Snapshot(PatternCopies.copy(requirePattern()), matrix, effect, added, scenes, scene);
    }

    private void reset(Snapshot s) {
        pattern = s.pattern();
        matrix = s.matrix();
        effect = s.effect();
        added = s.added();
        scenes = s.scenes();
        scene = s.scene();
    }

    private void restore(Snapshot s) {
        reset(s);
        dirty = true;
        changed();
    }

    /**
     * Exécute une modification comme une TRANSACTION (SDD, gestion des erreurs : « dernier état
     * valide conservé ») : on photographie l'état, on applique le changement ; s'il échoue en cours
     * de route, on remet la photographie et on relance l'erreur. L'historique et l'indicateur
     * « modifié » ne changent qu'en cas de succès.
     */
    private void modify(Runnable change) {
        Snapshot before = snapshot();
        added = null;
        try {
            change.run();
        } catch (RuntimeException | Error e) {
            reset(before);
            throw e;
        }
        remember(before);
        dirty = true;
        changed();
    }

    /** Range l'état d'avant dans « annuler » ; une nouvelle action efface « rétablir ». */
    private void remember(Snapshot before) {
        undoStack.push(before);
        while (undoStack.size() > HISTORY_LIMIT) {
            undoStack.removeLast();
        }
        redoStack.clear();
    }

    // ------------------------------------------------------------------ changer les dimensions

    /** Nombre de LED allumées qui disparaîtraient (SCR-09 : « 14 LED allumées seront perdues »). */
    public int ledsLostByResize(int newRows, int newColumns) {
        return ledsLostByResize(newRows, newColumns, Anchor.TOP_LEFT);
    }

    public int ledsLostByResize(int newRows, int newColumns, Anchor anchor) {
        int top = offset(rows(), newRows, anchor), left = offset(columns(), newColumns, anchor);
        int kept = countLit(requirePattern(), Math.max(0, -top), Math.max(0, -left),
                Math.min(rows(), newRows - top), Math.min(columns(), newColumns - left));
        return litCount() - kept;
    }

    /** Décalage du motif dans la nouvelle grille : 0, ou la moitié de la différence (négatif si on coupe). */
    private static int offset(int oldSize, int newSize, Anchor anchor) {
        return anchor == Anchor.CENTER ? Math.floorDiv(newSize - oldSize, 2) : 0;
    }

    /** Redimensionne en gardant le coin haut gauche (annulable). Lève OperationException si hors bornes. */
    public void resize(int newRows, int newColumns) {
        resize(newRows, newColumns, Anchor.TOP_LEFT);
    }

    /** Redimensionne autour de l'ancrage choisi (SCR-09 ; annulable). */
    public void resize(int newRows, int newColumns, Anchor anchor) {
        MatrixConfiguration config = app.configureMatrix().execute(newRows, newColumns);
        requirePattern();
        modify(() -> {
            pattern = PatternCopies.placed(pattern, config, offset(rows(), newRows, anchor), offset(columns(), newColumns, anchor),
                    pattern.name(), pattern.origin(), pattern.sourceText());
            matrix = config;
        });
    }

    // ------------------------------------------------------------------ étape 3 : vérifier

    /** Les octets LOGIQUES du motif (SDD), calculés par le moteur via GenerateBinaryUseCase (jamais par l'interface). */
    public BinaryRepresentation binary() {
        return app.generateBinary().execute(requirePattern());
    }

    /** Le montage pour lequel on exporte : dimensions, mémoires, libellés. */
    public HardwareProfile hardware() {
        return app.exportBinary().profile();
    }

    /**
     * Les octets des mémoires du montage, tels qu'ils seront exportés.
     *
     * @throws com.ledmatrix.application.validation.OperationException si le motif ne tient pas sur
     *         le montage (CIRCUIT_TOO_TALL, CIRCUIT_TOO_LONG)
     */
    public HardwareAdaptedOutput adapted() {
        HardwareAdaptedOutput still = null;
        for (Scene s : allScenes()) {   // contrôle aussi les limites du montage, pour chaque animation
            HardwareAdaptedOutput output = app.exportBinary().prepare(app.generateBinary().execute(s.pattern()));
            still = still == null ? output : still;
        }
        List<BinaryRepresentation> images = exportedBinaries();
        return images.isEmpty() ? still
                : images.size() == 1 ? app.exportBinary().prepare(images.getFirst()) : app.exportBinary().prepareAnimation(images);
    }

    // ------------------------------------------------------------------ fichiers

    public boolean isDirty() {
        return dirty;
    }

    public Optional<Path> projectFile() {
        return Optional.ofNullable(projectFile);
    }

    /** Titre de la fenêtre : nom du fichier .ledproj, ou « Sans titre ». */
    public String documentName() {
        return projectFile == null ? UNTITLED : projectFile.getFileName().toString();
    }

    /** Nom de base proposé pour enregistrer ou exporter (sans extension). */
    public String suggestedBaseName() {
        String name = documentName();
        return name.endsWith(PROJECT_EXTENSION) ? name.substring(0, name.length() - PROJECT_EXTENSION.length()) : "motif-sans-nom";
    }

    /**
     * Enregistre le projet (SaveProjectUseCase). D-11 : un seul nom, celui du fichier, sert de nom
     * de projet et de motif. Réenregistrer garde l'identifiant et la date de création.
     */
    public void save(Path destination) {
        Objects.requireNonNull(destination);
        String name = baseName(destination);
        Instant now = Instant.now();
        Pattern named = PatternCopies.renamed(requirePattern(), name);
        UUID id = projectId != null ? projectId : UUID.randomUUID();
        Instant created = createdAt != null ? createdAt : now;
        List<AnimatedPattern> animations = new ArrayList<>(allScenes().stream().map(s -> new AnimatedPattern(s.pattern(), s.effect())).toList());
        animations.set(scene, new AnimatedPattern(named, effect));
        app.saveProject().execute(new Project(id, name, Project.CURRENT_SCHEMA_VERSION, created, now, animations, scene), destination);
        pattern = named;
        projectFile = destination;
        projectId = id;
        createdAt = created;
        dirty = false;
        recordRecent(destination);
        changed();
    }

    /** Ouvre un .ledproj (OpenProjectUseCase). En cas d'erreur, le document courant est intact. */
    public void open(Path source) {
        Project project = app.openProject().execute(Objects.requireNonNull(source));
        List<AnimatedPattern> animations = project.animations();
        if (animations.size() > maxScenes()) {   // fichier fait pour un montage plus grand : le dire, plutôt que d'en perdre
            throw new OperationException(OperationError.of(ErrorCode.PROJECT_UNREADABLE, "name", source.getFileName(), "reason", "trop d'animations"));
        }
        replaceDocument(project, source);
        recordRecent(source);
    }

    /** Projets récents, du plus récent au plus ancien (SCR-01, D-19). */
    public List<RecentProject> recentProjects() {
        return app.recentProjects().list();
    }

    /** Motif d'un projet récent, pour sa vignette (SCR-01) ; vide si le fichier est absent ou illisible. */
    public Optional<Pattern> recentPattern(Path file) {
        try {
            return Optional.of(app.openProject().execute(file).pattern());
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    /** Retire un projet introuvable de la liste (MSG-09). */
    public void forgetRecent(Path file) {
        app.recentProjects().forget(file);
    }

    /** Avertissements avant export (MSG-12 : motif tout éteint). */
    public List<OperationError> exportWarnings() {
        return allScenes().stream().map(s -> app.exportBinary().warnings(app.generateBinary().execute(s.pattern())))
                .min(java.util.Comparator.comparingInt(List::size)).orElseThrow();   // une seule animation visible suffit
    }

    /** Les fichiers qu'écrirait un export (pour demander la confirmation de remplacement). */
    public List<Path> exportTargets(Path folder, String baseName) {
        return app.exportBinary().targets(folder, baseName);
    }

    /** Exporte un fichier par mémoire du montage (ExportBinaryUseCase : contrôles, adaptation, écriture sûre). */
    public ExportedFiles export(Path folder, String baseName) {
        Objects.requireNonNull(folder);
        Objects.requireNonNull(baseName);
        adapted();   // un motif trop grand est refusé avant toute écriture, animé ou non
        List<BinaryRepresentation> images = exportedBinaries();
        return images.size() < 2 ? app.exportBinary().execute(images.isEmpty() ? binary() : images.getFirst(), folder, baseName)
                : app.exportBinary().executeAnimation(images, folder, baseName);
    }

    // ------------------------------------------------------------------ outils internes

    /** Ferme le document (retour à l'accueil) : plus de motif, d'historique ni de modification en attente. */
    public void closeDocument() {
        pattern = null;
        matrix = null;
        scenes = null;
        scene = 0;
        effect = AnimationEffect.NONE;
        added = null;
        projectFile = null;
        projectId = null;
        createdAt = null;
        dirty = false;
        strokeState = null;
        undoStack.clear();
        redoStack.clear();
        changed();
    }

    private void replaceDocument(Project project, Path file) {
        List<Scene> all = project.animations().stream()
                .map(a -> new Scene(a.pattern(), a.pattern().matrixConfiguration(), a.effect())).toList();
        replaceDocument(all, project.current(), file, project.id(), project.createdAt());
    }

    /** Remplace tout le document (nouveau ou ouvert) : la matrice prend la taille du motif. */
    void replaceDocument(Pattern newPattern, Path file, UUID id, Instant created) {
        replaceDocument(List.of(new Scene(Objects.requireNonNull(newPattern), newPattern.matrixConfiguration(), AnimationEffect.NONE)),
                0, file, id, created);
    }

    private void replaceDocument(List<Scene> all, int index, Path file, UUID id, Instant created) {
        show(all, index);
        strokeState = null;
        added = null;
        projectFile = file;
        projectId = id;
        createdAt = created;
        dirty = false;
        undoStack.clear();
        redoStack.clear();
        changed();
    }

    /**
     * La liste des projets récents est un confort (D-19) : si elle tombe en panne, le projet est
     * quand même enregistré ou ouvert ; la panne est seulement notée au journal de diagnostic.
     */
    private void recordRecent(Path file) {
        try {
            app.recentProjects().record(file, rows(), columns());
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "Projets récents non mis à jour", e);
        }
    }

    private Pattern requirePattern() {
        if (pattern == null) {
            throw new IllegalStateException("aucun motif : créez d'abord une matrice");
        }
        return pattern;
    }

    /** LED allumées dans le rectangle [top, bottom) × [left, right) du motif. */
    private static int countLit(Pattern p, int top, int left, int bottom, int right) {
        int n = 0;
        for (int r = top; r < bottom; r++) {
            for (int c = left; c < right; c++) {
                if (p.cellAt(r, c).isOn()) {
                    n++;
                }
            }
        }
        return n;
    }

    private static String baseName(Path file) {
        String name = file.getFileName().toString();
        return name.toLowerCase().endsWith(PROJECT_EXTENSION) ? name.substring(0, name.length() - PROJECT_EXTENSION.length()) : name;
    }
}
