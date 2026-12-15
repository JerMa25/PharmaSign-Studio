package com.ledmatrix.infrastructure;

import com.ledmatrix.application.port.PatternCatalogPort;
import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.CellState;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternCategory;
import com.ledmatrix.domain.PatternOrigin;
import com.ledmatrix.domain.PatternSummary;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Adaptateur du port PatternCatalogPort (SDD F-2 et § 3 : C04 « BuiltInPatternCatalog ; vérification
 * dimensionnelle avant chargement ») : la bibliothèque livrée avec l'application, en lecture seule
 * (SDD § 5.2 C). Contenu : UXD D-16, généré par prototype-python/outils/generer_bibliotheque.py.
 *
 * <p>Lecture paresseuse : le fichier est lu au premier appel. S'il est absent ou mal formé, chaque
 * appel lève LIBRARY_UNAVAILABLE (MSG-16) ; l'application continue (dessin et texte restent
 * possibles) et l'utilisateur peut réessayer (maquette 14 de Tasse, cas 5).</p>
 *
 * Format (proposition membre 4) :
 * {"format":"led-pattern-library","schemaVersion":1,"categories":[{id,name,description}],
 *  "patterns":[{id,name,categoryId,rows,columns,cells:["00011000",...]}]}
 */
public final class BuiltInPatternCatalog implements PatternCatalogPort {

    public static final String DEFAULT_RESOURCE = "library/patterns.json";
    private static final String FORMAT = "led-pattern-library";
    private static final int SCHEMA_VERSION = 1;

    /** Un motif lu et vérifié ; chaque findById en fait une copie neuve (un Pattern est modifiable). */
    private record Entry(PatternSummary summary, int rows, int columns, List<String> cells) {
    }

    private record Library(List<PatternCategory> categories, Map<String, Entry> patterns) {
    }

    private final String resourceName;
    private Library library;

    public BuiltInPatternCatalog() {
        this(DEFAULT_RESOURCE);
    }

    public BuiltInPatternCatalog(String resourceName) {
        this.resourceName = Objects.requireNonNull(resourceName);
    }

    @Override
    public List<PatternCategory> findCategories() {
        return library().categories();
    }

    @Override
    public List<PatternSummary> findByCategory(String categoryId) {
        return library().patterns().values().stream()
                .map(Entry::summary)
                .filter(s -> s.categoryId().equals(categoryId))
                .toList();
    }

    @Override
    public Optional<Pattern> findById(String patternId) {
        return Optional.ofNullable(library().patterns().get(patternId)).map(BuiltInPatternCatalog::toPattern);
    }

    private static Pattern toPattern(Entry e) {
        Pattern p = new Pattern(UUID.randomUUID(), e.summary().name(), PatternOrigin.PREDEFINED,
                new MatrixConfiguration(e.rows(), e.columns()), null);
        for (int r = 0; r < e.rows(); r++) {
            for (int c = 0; c < e.columns(); c++) {
                if (e.cells().get(r).charAt(c) == '1') {
                    p.setCellState(r, c, CellState.ON);
                }
            }
        }
        return p;
    }

    private synchronized Library library() {
        if (library == null) {
            library = load();   // en cas d'échec, rien n'est mémorisé : le prochain appel réessaie
        }
        return library;
    }

    private Library load() {
        try (InputStream in = BuiltInPatternCatalog.class.getClassLoader().getResourceAsStream(resourceName)) {
            if (in == null) {
                throw unavailable("ressource introuvable", null);
            }
            return parse(JsonMapper.builder().build().readTree(in));
        } catch (IOException | JacksonException e) {
            throw unavailable("JSON illisible", e);
        }
    }

    private Library parse(JsonNode root) {
        if (!FORMAT.equals(root.path("format").asString(null)) || root.path("schemaVersion").asInt(-1) != SCHEMA_VERSION) {
            throw unavailable("format ou version inattendu", null);
        }
        List<PatternCategory> categories = new ArrayList<>();
        for (JsonNode c : root.path("categories")) {
            categories.add(new PatternCategory(text(c, "id"), text(c, "name"), c.path("description").asString(null)));
        }
        Map<String, Entry> patterns = new LinkedHashMap<>();
        for (JsonNode p : root.path("patterns")) {
            String id = text(p, "id");
            String categoryId = text(p, "categoryId");
            if (categories.stream().noneMatch(c -> c.id().equals(categoryId))) {
                throw unavailable("catégorie inconnue pour " + id, null);
            }
            int rows = p.path("rows").asInt(0);
            int columns = p.path("columns").asInt(0);
            List<String> cells = new ArrayList<>();
            p.path("cells").forEach(n -> cells.add(n.asString("")));
            checkDimensions(id, rows, columns, cells);
            if (patterns.put(id, new Entry(new PatternSummary(id, text(p, "name"), categoryId), rows, columns, List.copyOf(cells))) != null) {
                throw unavailable("identifiant en double : " + id, null);
            }
        }
        return new Library(List.copyOf(categories), patterns);
    }

    /** C04 : « vérification dimensionnelle avant chargement » (invariant cellules = lignes × colonnes). */
    private void checkDimensions(String id, int rows, int columns, List<String> cells) {
        if (rows <= 0 || columns <= 0 || cells.size() != rows) {
            throw unavailable("dimensions incohérentes pour " + id, null);
        }
        for (String row : cells) {
            if (row.length() != columns || !row.chars().allMatch(ch -> ch == '0' || ch == '1')) {
                throw unavailable("ligne invalide pour " + id, null);
            }
        }
    }

    private String text(JsonNode node, String field) {
        String value = node.path(field).asString(null);
        if (value == null || value.isBlank()) {
            throw unavailable("champ « " + field + " » manquant", null);
        }
        return value;
    }

    private OperationException unavailable(String reason, Throwable cause) {
        return new OperationException(OperationError.of(ErrorCode.LIBRARY_UNAVAILABLE, "resource", resourceName, "reason", reason), cause);
    }
}
