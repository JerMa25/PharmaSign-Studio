package com.ledmatrix.presentation;

import com.ledmatrix.application.port.RecentProject;
import com.ledmatrix.application.usecase.ExportedFiles;
import com.ledmatrix.application.validation.Dimensions;
import com.ledmatrix.application.validation.MatrixLimits;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.ValidationResult;
import com.ledmatrix.domain.BinaryRepresentation;
import com.ledmatrix.domain.CellState;
import com.ledmatrix.domain.HardwareAdaptedOutput;
import com.ledmatrix.domain.HardwareClock;
import com.ledmatrix.domain.HardwareProfile;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.domain.PlaybackComposer;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternCategory;
import com.ledmatrix.domain.PatternSummary;
import com.ledmatrix.domain.Project;
import com.ledmatrix.domain.TextInput;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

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

    /** Une entrée d'historique : les images, celle affichée, la matrice et la vitesse d'alors. */
    private record Snapshot(List<Pattern> frames, int frameIndex, MatrixConfiguration matrix, int imagesPerStep) {
    }

    /** Images d'une animation au plus : celles lues par le plus grand montage. */
    static final int MAX_FRAMES = 256;

    static final int HISTORY_LIMIT = 50;
    static final String UNTITLED = Texts.get("main.untitled");
    static final String PROJECT_EXTENSION = ".ledproj";

    private final ApplicationServices app;
    private final List<Runnable> listeners = new ArrayList<>();
    private final Deque<Snapshot> undoStack = new ArrayDeque<>();
    private final Deque<Snapshot> redoStack = new ArrayDeque<>();

    private static final System.Logger LOG = System.getLogger(WorkspaceModel.class.getName());

    /** Image affichée et modifiée ; c'est aussi frames.get(frameIndex) dès que syncFrames() a été appelé. */
    private Pattern pattern;
    /** Les images de l'animation (une seule hors animation). */
    private final List<Pattern> frames = new ArrayList<>();
    private int frameIndex;
    /** Images du circuit par étape ; 0 = vitesse automatique. */
    private int imagesPerStep;
    private MatrixConfiguration matrix;
    private Path projectFile;
    private UUID projectId;
    private Instant createdAt;
    private boolean dirty;
    private CellState strokeState;
    private boolean strokeRemembered;
    /** Dernière case reçue du glissé : point de départ de la ligne suivante. */
    private int strokeRow;
    private int strokeColumn;

    public WorkspaceModel(ApplicationServices app) {
        this.app = Objects.requireNonNull(app);
    }

    // ================================================================== écouteurs

    /** La vue s'abonne ici pour se redessiner après chaque changement. */
    public void addListener(Runnable listener) {
        listeners.add(Objects.requireNonNull(listener));
    }

    /** Prévient toutes les vues, même si l'une d'elles échoue (la 1re erreur est relancée ensuite). */
    private void changed() {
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

    // ================================================================== étape 1 : matrice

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

    // ================================================================== étape 2 : dessin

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
        strokeRow = row;
        strokeColumn = column;
        paint(row, column);
    }

    /**
     * Suite du glissé : même état que la 1re cellule. Le système ne transmet qu'une position par image
     * affichée : un glissé rapide en saute. On peint donc toute la ligne de cases depuis la position
     * précédente (Bresenham), pour un trait continu. Hors grille : ignoré.
     */
    public void continueStroke(int row, int column) {
        var matrix = requirePattern().matrixConfiguration();
        if (strokeState == null || !matrix.contains(row, column)) {
            return;
        }
        int dr = Math.abs(row - strokeRow), dc = Math.abs(column - strokeColumn);
        int sr = Integer.signum(row - strokeRow), sc = Integer.signum(column - strokeColumn);
        int r = strokeRow, c = strokeColumn, error = dc - dr;
        while (r != row || c != column) {
            int twice = 2 * error;
            if (twice > -dr) {
                error -= dr;
                c += sc;
            }
            if (twice < dc) {
                error += dc;
                r += sr;
            }
            paint(r, c);   // entre deux cases de la grille, toute la ligne y est aussi
        }
        strokeRow = row;
        strokeColumn = column;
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

    // ================================================================== texte (C06)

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
        int width = converted.matrixConfiguration().columns();
        if (frameCount() > 1 && width > matrix().columns()) {   // une animation n'a que des images à la taille du panneau
            throw new OperationException(OperationError.of(ErrorCode.ANIMATION_FRAME_TOO_WIDE,
                    "frame", frameIndex + 1, "columns", width, "max", matrix().columns()));
        }
        modify(() -> pattern = converted);
    }

    // ================================================================== bibliothèque (C04)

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

    // ================================================================== annuler / rétablir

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
        requirePattern();
        return new Snapshot(allFrames().stream().map(PatternCopies::copy).toList(), frameIndex, matrix, imagesPerStep);
    }

    private void restore(Snapshot s) {
        apply(s);
        dirty = true;
        changed();
    }

    /** Remet un état photographié (les copies de la photographie, pour qu'elle reste intacte). */
    private void apply(Snapshot s) {
        frames.clear();
        s.frames().forEach(f -> frames.add(PatternCopies.copy(f)));
        frameIndex = s.frameIndex();
        pattern = frames.get(frameIndex);
        matrix = s.matrix();
        imagesPerStep = s.imagesPerStep();
        strokeState = null;
    }

    /** Toutes les images, l'image affichée à sa place. */
    private List<Pattern> allFrames() {
        syncFrames();
        return List.copyOf(frames);
    }

    /** Range l'image affichée dans la liste (les modifications remplacent parfois l'objet). */
    private void syncFrames() {
        if (pattern != null) {
            if (frames.isEmpty()) {
                frames.add(pattern);
                frameIndex = 0;
            }
            frames.set(frameIndex, pattern);
        }
    }

    /** Après un changement de matrice : les autres images prennent la taille de la matrice (coin haut gauche gardé). */
    private void fitOtherFrames() {
        syncFrames();
        for (int i = 0; i < frames.size(); i++) {
            Pattern frame = frames.get(i);
            MatrixConfiguration size = frame.matrixConfiguration();
            if (i != frameIndex && (size.rows() != matrix.rows() || size.columns() != matrix.columns())) {
                frames.set(i, PatternCopies.placed(frame, matrix, 0, 0, frame.name(), frame.origin(), frame.sourceText()));
            }
        }
    }

    /**
     * Exécute une modification comme une TRANSACTION (SDD, gestion des erreurs : « dernier état
     * valide conservé ») : on photographie l'état, on applique le changement ; s'il échoue en cours
     * de route, on remet la photographie et on relance l'erreur. L'historique et l'indicateur
     * « modifié » ne changent qu'en cas de succès.
     */
    private void modify(Runnable change) {
        Snapshot before = snapshot();
        try {
            change.run();
            fitOtherFrames();
        } catch (RuntimeException | Error e) {
            apply(before);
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

    // ================================================================== animation

    /** Nombre d'images (1 hors animation). */
    public int frameCount() {
        requirePattern();
        return Math.max(1, frames.size());
    }

    /** Position de l'image affichée (0 = première). */
    public int frameIndex() {
        requirePattern();
        return frameIndex;
    }

    /** Une image de l'animation (vignettes). */
    public Pattern frame(int index) {
        requirePattern();
        return allFrames().get(index);
    }

    /** Images du circuit par étape ; 0 = automatique. */
    public int imagesPerStep() {
        requirePattern();
        return imagesPerStep;
    }

    /** Vrai si l'export suit l'animation ou la vitesse choisie, et non le comportement propre du montage. */
    public boolean isAnimated() {
        return frameCount() > 1 || imagesPerStep > 0;
    }

    /** Affiche une autre image pour la modifier (navigation : ni historique ni modification). */
    public void selectFrame(int index) {
        requirePattern();
        syncFrames();
        Objects.checkIndex(index, frames.size());
        if (index != frameIndex) {
            frameIndex = index;
            pattern = frames.get(index);
            strokeState = null;
            changed();
        }
    }

    /** Ajoute après l'image affichée une copie de celle-ci, et l'affiche (annulable). */
    public void addFrame() {
        requirePattern();
        if (isBand()) {
            throw new OperationException(OperationError.of(ErrorCode.ANIMATION_FRAME_TOO_WIDE,
                    "frame", frameIndex + 1, "columns", columns(), "max", matrix().columns()));
        }
        if (frameCount() >= MAX_FRAMES) {
            throw new OperationException(OperationError.of(ErrorCode.ANIMATION_TOO_LONG,
                    "images", frameCount() + 1, "max", MAX_FRAMES));
        }
        modify(() -> {
            syncFrames();
            Pattern copy = PatternCopies.copy(pattern);
            frames.add(frameIndex + 1, copy);
            frameIndex++;
            pattern = copy;
        });
    }

    /** Supprime l'image affichée (annulable) ; la dernière image restante ne se supprime pas. */
    public void removeFrame() {
        if (frameCount() < 2) {
            return;
        }
        modify(() -> {
            syncFrames();
            frames.remove(frameIndex);
            frameIndex = Math.min(frameIndex, frames.size() - 1);
            pattern = frames.get(frameIndex);
        });
    }

    /** Déplace l'image affichée d'un rang vers la gauche (-1) ou la droite (+1), annulable. */
    public void moveFrame(int direction) {
        int target = frameIndex() + Integer.signum(direction);
        if (direction == 0 || target < 0 || target >= frameCount()) {
            return;
        }
        modify(() -> {
            syncFrames();
            java.util.Collections.swap(frames, frameIndex, target);
            frameIndex = target;
            pattern = frames.get(frameIndex);
        });
    }

    /** Vitesse : images du circuit par étape, 0 pour automatique (annulable). */
    public void setImagesPerStep(int value) {
        requirePattern();
        if (value < 0) {
            throw new IllegalArgumentException("durée négative");
        }
        if (value != imagesPerStep) {
            modify(() -> imagesPerStep = value);
        }
    }

    /**
     * Ce que montre le panneau, étape par étape, pour l'aperçu animé : les images de l'animation,
     * les positions du texte qui défile, ou la seule image fixe.
     */
    public List<BinaryRepresentation> playbackSteps() {
        if (frameCount() > 1) {
            return frameBinaries();
        }
        return isBand() ? PlaybackComposer.scrollSteps(binary(), matrix().columns()) : List.of(binary());
    }

    private List<BinaryRepresentation> frameBinaries() {
        return allFrames().stream().map(f -> app.generateBinary().execute(f)).toList();
    }

    // ================================================================== changer les dimensions

    /** Nombre de LED allumées qui disparaîtraient (SCR-09 : « 14 LED allumées seront perdues »). */
    public int ledsLostByResize(int newRows, int newColumns) {
        int kept = countLit(requirePattern(), 0, 0, Math.min(rows(), newRows), Math.min(columns(), newColumns));
        return litCount() - kept;
    }

    /** Redimensionne en gardant le coin haut gauche (annulable). Lève OperationException si hors bornes. */
    public void resize(int newRows, int newColumns) {
        MatrixConfiguration config = app.configureMatrix().execute(newRows, newColumns);
        requirePattern();
        modify(() -> {
            pattern = PatternCopies.placed(pattern, config, 0, 0, pattern.name(), pattern.origin(), pattern.sourceText());
            matrix = config;
        });
    }

    // ================================================================== étape 3 : vérifier

    /** Les octets LOGIQUES du motif (SDD), calculés par le moteur via GenerateBinaryUseCase (jamais par l'interface). */
    public BinaryRepresentation binary() {
        return app.generateBinary().execute(requirePattern());
    }

    /** Le montage pour lequel on exporte : dimensions, mémoires, libellés. */
    public HardwareProfile hardware() {
        return app.exportBinary().profile();
    }

    /** Les montages proposés à l'export, dans l'ordre d'affichage. */
    public List<HardwareProfile> hardwareChoices() {
        return app.exportBinary().profiles();
    }

    /** Position du montage choisi dans {@link #hardwareChoices()}. */
    public int hardwareIndex() {
        return app.exportBinary().selectedIndex();
    }

    /**
     * Change de montage : les octets affichés et les fichiers exportés suivent, le motif ne change pas
     * (le document n'est donc pas marqué comme modifié). Les vues sont prévenues.
     */
    public void selectHardware(int index) {
        if (index == hardwareIndex()) {
            return;
        }
        app.exportBinary().select(index);
        changed();
    }

    /** Horloge du schéma pour le montage choisi, si elle est connue (valeurs proposées par défaut). */
    public Optional<HardwareClock> schematicClock() {
        return app.exportBinary().schematicClock(hardwareIndex());
    }

    /**
     * Horloge d'un montage, réglée par l'utilisateur (vide : inconnue) : seules la durée affichée, la
     * vitesse automatique et l'aperçu changent. Préférence du poste : le document n'est pas modifié.
     */
    public void useClock(int index, Optional<HardwareClock> clock) {
        app.exportBinary().useClock(index, clock);
        changed();
    }

    /** Revient à l'horloge du schéma pour ce montage. */
    public void useSchematicClock(int index) {
        app.exportBinary().useSchematicClock(index);
        changed();
    }

    /**
     * Les octets des mémoires du montage, tels qu'ils seront exportés.
     *
     * @throws com.ledmatrix.application.validation.OperationException si le motif ne tient pas sur
     *         le montage (CIRCUIT_TOO_TALL, CIRCUIT_TOO_LONG)
     */
    public HardwareAdaptedOutput adapted() {
        return isAnimated() ? app.exportBinary().prepare(frameBinaries(), imagesPerStep)
                : app.exportBinary().prepare(binary());
    }

    // ================================================================== fichiers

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
        return name.endsWith(PROJECT_EXTENSION) ? name.substring(0, name.length() - PROJECT_EXTENSION.length()) : Texts.get("main.defaultFileName");
    }

    /**
     * Enregistre le projet (SaveProjectUseCase). D-11 : un seul nom, celui du fichier, sert de nom
     * de projet et de motif. Réenregistrer garde l'identifiant et la date de création.
     */
    public void save(Path destination) {
        Objects.requireNonNull(destination);
        String name = baseName(destination);
        Instant now = Instant.now();
        List<Pattern> named = allFrames().stream().map(f -> PatternCopies.renamed(f, name)).toList();
        UUID id = projectId != null ? projectId : UUID.randomUUID();
        Instant created = createdAt != null ? createdAt : now;
        boolean animated = isAnimated();
        app.saveProject().execute(new Project(id, name,
                animated ? Project.ANIMATED_SCHEMA_VERSION : Project.CURRENT_SCHEMA_VERSION,
                created, now, named, imagesPerStep), destination);
        frames.clear();
        frames.addAll(named);
        pattern = frames.get(frameIndex);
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
        replaceDocument(project.frames(), project.imagesPerStep(), source, project.id(), project.createdAt());
        recordRecent(source);
    }

    /** Projets récents, du plus récent au plus ancien (SCR-01, D-19). */
    public List<RecentProject> recentProjects() {
        return app.recentProjects().list();
    }

    /** Retire un projet introuvable de la liste (MSG-09). */
    public void forgetRecent(Path file) {
        app.recentProjects().forget(file);
    }

    /** Avertissements avant export (MSG-12 : motif tout éteint). */
    public List<OperationError> exportWarnings() {
        return isAnimated() ? app.exportBinary().warnings(frameBinaries()) : app.exportBinary().warnings(binary());
    }

    /** Les fichiers qu'écrirait un export (pour demander la confirmation de remplacement). */
    public List<Path> exportTargets(Path folder, String baseName) {
        return app.exportBinary().targets(folder, baseName);
    }

    /** Exporte un fichier par mémoire du montage (ExportBinaryUseCase : contrôles, adaptation, écriture sûre). */
    public ExportedFiles export(Path folder, String baseName) {
        Objects.requireNonNull(folder);
        Objects.requireNonNull(baseName);
        return isAnimated() ? app.exportBinary().execute(frameBinaries(), imagesPerStep, folder, baseName)
                : app.exportBinary().execute(binary(), folder, baseName);
    }

    // ================================================================== outils internes

    /** Ferme le document (retour à l'accueil) : plus de motif, d'historique ni de modification en attente. */
    public void closeDocument() {
        pattern = null;
        frames.clear();
        frameIndex = 0;
        imagesPerStep = 0;
        matrix = null;
        projectFile = null;
        projectId = null;
        createdAt = null;
        dirty = false;
        strokeState = null;
        undoStack.clear();
        redoStack.clear();
        changed();
    }

    /** Remplace tout le document (nouveau ou ouvert) : la matrice prend la taille du motif. */
    void replaceDocument(Pattern newPattern, Path file, UUID id, Instant created) {
        replaceDocument(List.of(newPattern), 0, file, id, created);
    }

    /** Remplace tout le document par une animation (projet ouvert) : première image affichée. */
    void replaceDocument(List<Pattern> newFrames, int speed, Path file, UUID id, Instant created) {
        frames.clear();
        frames.addAll(newFrames);
        frameIndex = 0;
        imagesPerStep = speed;
        pattern = Objects.requireNonNull(frames.getFirst());
        matrix = pattern.matrixConfiguration();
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
