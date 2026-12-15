package com.ledmatrix.infrastructure;

import com.ledmatrix.application.port.ProjectRepositoryPort;
import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.MatrixLimits;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.CellState;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternOrigin;
import com.ledmatrix.domain.Project;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Adaptateur du port ProjectRepositoryPort (SDD F-2, composant C10) : le fichier .ledproj.
 *
 * Format : SDD § 5.2.2.2 A (JSON UTF-8, schemaVersion 1). À l'ouverture, on applique TOUTES les
 * règles de validation du SDD : format exact, version prise en charge, identifiants valides,
 * dimensions positives et supportées, nombre de lignes = rows, longueur de chaque ligne = columns,
 * symboles 0/1, dates valides, nom non vide. Les propriétés inconnues sont ignorées ; une version
 * inconnue est rejetée proprement. L'écriture passe par AtomicFileWriter (temporaire puis remplacement).
 */
public final class JsonProjectRepository implements ProjectRepositoryPort {

    public static final String FORMAT = "led-matrix-project";
    public static final int SCHEMA_VERSION = 1;
    /**
     * Schéma 2 (complément au SDD) : le schéma 1, plus un objet « animation » (vitesse et images 2 à n).
     * Il n'est écrit que pour un projet animé ; une version antérieure de l'application refuse alors
     * le fichier (MSG-15) au lieu d'en perdre les images en silence.
     */
    public static final int ANIMATED_SCHEMA_VERSION = 2;
    /** Plus d'images que les 256 lues par le plus grand montage n'aurait pas de sens : fichier refusé. */
    static final int MAX_FRAMES = 256;

    private final String applicationVersion;
    /**
     * Taille maximale d'un .ledproj lu (1 Mio). Le plus gros projet possible (64 × 256) fait moins
     * de 20 Kio : au-delà, ce n'est pas un projet (vidéo renommée, fichier abîmé). On le refuse
     * AVANT de le lire, pour ne pas saturer la mémoire (PR-07 ; SDD § 4.3.1 : fichiers validés
     * avant chargement).
     */
    static final long MAX_PROJECT_BYTES = 1024 * 1024;

    private final MatrixLimits limits;
    private final AtomicFileWriter files;
    private final JsonMapper mapper = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)       // { "a":1, "a":2 } refusé
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)     // rien après l'objet principal
            .build();

    public JsonProjectRepository(String applicationVersion, MatrixLimits limits) {
        this(applicationVersion, limits, new AtomicFileWriter());
    }

    JsonProjectRepository(String applicationVersion, MatrixLimits limits, AtomicFileWriter files) {
        this.applicationVersion = Objects.requireNonNull(applicationVersion);
        this.limits = Objects.requireNonNull(limits);
        this.files = Objects.requireNonNull(files);
    }

    // =====================================================================
    // Enregistrer : Project → JSON → fichier
    // =====================================================================

    @Override
    public void save(Project project, Path destination) {
        Objects.requireNonNull(project, "project");
        Objects.requireNonNull(destination, "destination");
        byte[] json = mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(toJson(project));   // UTF-8
        files.write(destination, json);
    }

    private ObjectNode toJson(Project project) {
        Pattern pattern = project.pattern();
        MatrixConfiguration matrix = pattern.matrixConfiguration();

        ObjectNode root = mapper.createObjectNode();
        root.put("format", FORMAT);
        root.put("schemaVersion", project.isAnimated() ? ANIMATED_SCHEMA_VERSION : SCHEMA_VERSION);

        ObjectNode metadata = root.putObject("metadata");
        metadata.put("projectId", project.id().toString());
        metadata.put("projectName", project.name());
        metadata.put("createdAt", project.createdAt().toString());      // ISO 8601 UTC, ex. 2026-12-14T08:00:00Z
        metadata.put("modifiedAt", project.modifiedAt().toString());
        metadata.put("applicationVersion", applicationVersion);

        ObjectNode matrixNode = root.putObject("matrix");
        matrixNode.put("rows", matrix.rows());
        matrixNode.put("columns", matrix.columns());

        ObjectNode patternNode = root.putObject("pattern");
        patternNode.put("patternId", pattern.id().toString());
        patternNode.put("name", pattern.name());
        patternNode.put("origin", pattern.origin().name());
        if (pattern.sourceText() == null) {
            patternNode.putNull("sourceText");
        } else {
            patternNode.put("sourceText", pattern.sourceText());
        }
        writeCells(patternNode.putArray("cells"), pattern);
        if (project.isAnimated()) {
            ObjectNode animation = root.putObject("animation");
            animation.put("imagesPerStep", project.imagesPerStep());
            ArrayNode frames = animation.putArray("frames");   // images 2 à n ; l'image 1 est « pattern »
            for (Pattern frame : project.frames().subList(1, project.frames().size())) {
                writeCells(frames.addArray(), frame);
            }
        }
        return root;
    }

    /** Une chaîne de « 0 » et « 1 » par ligne. */
    private static void writeCells(ArrayNode cells, Pattern pattern) {
        MatrixConfiguration matrix = pattern.matrixConfiguration();
        for (int r = 0; r < matrix.rows(); r++) {
            StringBuilder line = new StringBuilder(matrix.columns());
            for (int c = 0; c < matrix.columns(); c++) {
                line.append(pattern.cellAt(r, c).isOn() ? '1' : '0');
            }
            cells.add(line.toString());
        }
    }

    // =====================================================================
    // Ouvrir : fichier → JSON → contrôles → Project
    // =====================================================================

    @Override
    public Project load(Path source) {
        Objects.requireNonNull(source, "source");
        String name = source.getFileName() == null ? source.toString() : source.getFileName().toString();
        byte[] bytes;
        try {
            if (Files.size(source) > MAX_PROJECT_BYTES) {
                throw unreadable(name, "fichier trop volumineux", null);
            }
            bytes = Files.readAllBytes(source);
        } catch (NoSuchFileException e) {
            throw new OperationException(OperationError.of(ErrorCode.FILE_NOT_FOUND, "name", name), e);
        } catch (IOException e) {
            throw unreadable(name, "lecture impossible", e);
        }
        try {
            return fromJson(mapper.readTree(bytes), name);
        } catch (JacksonException e) {
            throw unreadable(name, "JSON mal formé", e);
        }
    }

    private Project fromJson(JsonNode root, String name) {
        if (root == null || !root.isObject()) {
            throw unreadable(name, "pas un objet JSON", null);
        }
        if (!FORMAT.equals(text(root, "format", name))) {
            throw unreadable(name, "format inattendu", null);
        }
        int version = integer(root, "schemaVersion", name);
        if (version != SCHEMA_VERSION && version != ANIMATED_SCHEMA_VERSION) {
            throw new OperationException(OperationError.of(ErrorCode.UNSUPPORTED_SCHEMA_VERSION, "name", name, "version", version));
        }

        JsonNode metadata = object(root, "metadata", name);
        UUID projectId = uuid(metadata, "projectId", name);
        String projectName = nonBlankText(metadata, "projectName", name);
        Instant createdAt = instant(metadata, "createdAt", name);
        Instant modifiedAt = instant(metadata, "modifiedAt", name);
        // applicationVersion : informatif, non contrôlé (le SDD n'en fait pas une règle).

        JsonNode matrixNode = object(root, "matrix", name);
        int rows = integer(matrixNode, "rows", name);
        int columns = integer(matrixNode, "columns", name);
        if (rows < limits.minRows() || rows > limits.maxRows() || columns < limits.minColumns() || columns > limits.maxColumns()) {
            throw unreadable(name, "dimensions non supportées", null);
        }
        MatrixConfiguration matrix = new MatrixConfiguration(rows, columns);

        JsonNode patternNode = object(root, "pattern", name);
        UUID patternId = uuid(patternNode, "patternId", name);
        String patternName = nonBlankText(patternNode, "name", name);
        PatternOrigin origin = origin(patternNode, name);
        String sourceText = optionalText(patternNode, "sourceText", name);

        Pattern pattern = new Pattern(patternId, patternName, origin, matrix, sourceText);
        readCells(patternNode.get("cells"), pattern, name);
        if (version == SCHEMA_VERSION) {
            return new Project(projectId, projectName, version, createdAt, modifiedAt, pattern);
        }

        JsonNode animation = object(root, "animation", name);
        int imagesPerStep = integer(animation, "imagesPerStep", name);
        JsonNode framesNode = animation.get("frames");
        if (imagesPerStep < 0 || framesNode == null || !framesNode.isArray() || framesNode.size() + 1 > MAX_FRAMES) {
            throw unreadable(name, "animation incohérente", null);
        }
        List<Pattern> frames = new ArrayList<>(framesNode.size() + 1);
        frames.add(pattern);
        for (JsonNode frameCells : framesNode) {
            Pattern frame = new Pattern(UUID.randomUUID(), patternName, PatternOrigin.GRAPHICAL, matrix, null);
            readCells(frameCells, frame, name);
            frames.add(frame);
        }
        return new Project(projectId, projectName, version, createdAt, modifiedAt, frames, imagesPerStep);
    }

    /** Lecture stricte des lignes de « 0 » et « 1 » d'une image. */
    private static void readCells(JsonNode cells, Pattern pattern, String name) {
        int rows = pattern.matrixConfiguration().rows(), columns = pattern.matrixConfiguration().columns();
        if (cells == null || !cells.isArray() || cells.size() != rows) {
            throw unreadable(name, "nombre de lignes différent de rows", null);
        }
        for (int r = 0; r < rows; r++) {
            JsonNode lineNode = cells.get(r);
            if (!lineNode.isString() || lineNode.stringValue().length() != columns) {
                throw unreadable(name, "ligne " + r + " de mauvaise longueur", null);
            }
            String line = lineNode.stringValue();
            for (int c = 0; c < columns; c++) {
                char symbol = line.charAt(c);
                if (symbol != '0' && symbol != '1') {
                    throw unreadable(name, "symbole autre que 0/1 en ligne " + r, null);
                }
                if (symbol == '1') {
                    pattern.setCellState(r, c, CellState.ON);
                }
            }
        }
    }

    // ---------- petites fonctions de lecture stricte ----------

    private static JsonNode object(JsonNode parent, String field, String name) {
        JsonNode node = parent.get(field);
        if (node == null || !node.isObject()) {
            throw unreadable(name, field + " absent", null);
        }
        return node;
    }

    private static String text(JsonNode parent, String field, String name) {
        JsonNode node = parent.get(field);
        if (node == null || !node.isString()) {
            throw unreadable(name, field + " absent ou pas un texte", null);
        }
        return node.stringValue();
    }

    private static String nonBlankText(JsonNode parent, String field, String name) {
        String value = text(parent, field, name);
        if (value.isBlank()) {
            throw unreadable(name, field + " vide", null);
        }
        return value;
    }

    private static String optionalText(JsonNode parent, String field, String name) {
        JsonNode node = parent.get(field);
        if (node == null || node.isNull()) {
            return null;
        }
        return text(parent, field, name);
    }

    /** Entier strict : 1 est accepté ; "1", 1.0 et 1e0 sont refusés. */
    private static int integer(JsonNode parent, String field, String name) {
        JsonNode node = parent.get(field);
        if (node == null || !node.isInt()) {
            throw unreadable(name, field + " absent ou pas un entier", null);
        }
        return node.intValue();
    }

    private static UUID uuid(JsonNode parent, String field, String name) {
        String value = text(parent, field, name);
        try {
            UUID id = UUID.fromString(value);
            // UUID.fromString accepte des formes abrégées (« 1-2-3-4-5 ») : on exige la forme canonique.
            if (!id.toString().equalsIgnoreCase(value)) {
                throw new IllegalArgumentException("forme non canonique");
            }
            return id;
        } catch (IllegalArgumentException e) {
            throw unreadable(name, field + " n'est pas un UUID", e);
        }
    }

    private static Instant instant(JsonNode parent, String field, String name) {
        String value = text(parent, field, name);
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            throw unreadable(name, field + " n'est pas une date ISO 8601", e);
        }
    }

    private static PatternOrigin origin(JsonNode parent, String name) {
        String value = text(parent, "origin", name);
        try {
            return PatternOrigin.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw unreadable(name, "origin inconnue", e);
        }
    }

    /** Le détail « reason » sert au débogage et au rapport de tests ; l'utilisateur voit MSG-08. */
    private static OperationException unreadable(String name, String reason, Throwable cause) {
        return new OperationException(OperationError.of(ErrorCode.PROJECT_UNREADABLE, "name", name, "reason", reason), cause);
    }
}
