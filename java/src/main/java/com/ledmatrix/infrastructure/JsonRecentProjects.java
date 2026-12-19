package com.ledmatrix.infrastructure;

import com.ledmatrix.application.port.RecentProject;
import com.ledmatrix.application.port.RecentProjectsPort;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Adaptateur de RecentProjectsPort (UXD D-19, proposition) : un petit fichier JSON dans le dossier
 * de l'utilisateur (par défaut ~/.pharmasign/recent-projects.json).
 * Une préférence n'est jamais critique : lecture ou écriture ratée = ignorée, sans message.
 * Aucun réseau, aucune télémétrie (D-17) : seuls des chemins locaux sont stockés.
 */
public final class JsonRecentProjects implements RecentProjectsPort {

    /** Dossier des préférences et du journal, dans le dossier personnel. */
    static final String FOLDER = ".pharmasign";
    /** Son nom avant que l'application s'appelle PharmaSign (16 déc. 2026). */
    private static final String OLD_FOLDER = ".generateur-led";

    private final Path file;
    private final JsonMapper mapper = JsonMapper.builder().build();

    public JsonRecentProjects(Path file) {
        this.file = Objects.requireNonNull(file);
    }

    /** Emplacement par défaut, dans le dossier personnel de l'utilisateur. */
    public static JsonRecentProjects inUserHome() {
        return in(Path.of(System.getProperty("user.home")));
    }

    /** Au premier lancement sous le nouveau nom, la liste de l'ancien dossier est recopiée (il n'est pas effacé). */
    static JsonRecentProjects in(Path home) {
        Path file = home.resolve(FOLDER).resolve("recent-projects.json");
        Path old = home.resolve(OLD_FOLDER).resolve("recent-projects.json");
        if (Files.notExists(file) && Files.isRegularFile(old)) {
            try {
                Files.createDirectories(file.getParent());
                Files.copy(old, file);
            } catch (IOException | RuntimeException e) {
                // liste non reprise : elle se remplira de nouveau à l'usage
            }
        }
        return new JsonRecentProjects(file);
    }

    @Override
    public List<RecentProject> load() {
        if (!Files.isRegularFile(file)) {
            return List.of();
        }
        try {
            List<RecentProject> list = new ArrayList<>();
            for (JsonNode n : mapper.readTree(Files.readAllBytes(file)).path("recent")) {
                String path = n.path("path").asString(null);
                String opened = n.path("openedAt").asString(null);
                int rows = n.path("rows").asInt(0);
                int columns = n.path("columns").asInt(0);
                if (path == null || opened == null || rows <= 0 || columns <= 0) {
                    return List.of();
                }
                list.add(new RecentProject(Path.of(path), rows, columns, Instant.parse(opened)));
            }
            return List.copyOf(list);
        } catch (IOException | RuntimeException e) {   // JacksonException est une RuntimeException
            return List.of();
        }
    }

    @Override
    public void store(List<RecentProject> projects) {
        ObjectNode root = mapper.createObjectNode();
        ArrayNode recent = root.putArray("recent");
        for (RecentProject p : projects) {
            recent.addObject()
                    .put("path", p.path().toString())
                    .put("rows", p.rows())
                    .put("columns", p.columns())
                    .put("openedAt", p.openedAt().toString());
        }
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            new AtomicFileWriter().write(file, mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(root));
        } catch (IOException | RuntimeException e) {
            // préférence non enregistrée : sans conséquence pour le travail de l'utilisateur
        }
    }
}
