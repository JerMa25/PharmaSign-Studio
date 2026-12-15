package com.ledmatrix.infrastructure;

import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.MatrixLimits;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.CellState;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternOrigin;
import com.ledmatrix.domain.Project;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

/** TC-18 à TC-24 et TC-39 : le fichier .ledproj (SDD § 5.2.2.2 A) sur un vrai disque. */
class JsonProjectRepositoryTest {

    /** Le fichier d'exemple du SDD § 5.2.2.2 A, avec de vrais UUID à la place de « UUID ». */
    private static final String SDD_EXAMPLE = """
            {
              "format": "led-matrix-project",
              "schemaVersion": 1,
              "metadata": {
                "projectId": "3f2b8c1e-5d4a-4e7b-9c2d-1a2b3c4d5e6f",
                "projectName": "Nom du projet",
                "createdAt": "2026-12-14T08:00:00Z",
                "modifiedAt": "2026-12-14T08:30:00Z",
                "applicationVersion": "1.0.0"
              },
              "matrix": { "rows": 3, "columns": 5 },
              "pattern": {
                "patternId": "9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d",
                "name": "Test Pattern",
                "origin": "GRAPHICAL",
                "sourceText": null,
                "cells": ["11001", "01100", "10111"]
              }
            }
            """;

    @TempDir
    Path dir;

    private final JsonProjectRepository repository = new JsonProjectRepository("0.1.0-test", MatrixLimits.PROVISIONAL);

    // ---------- aller-retour ----------

    @Test
    @DisplayName("TC-18 : enregistrer puis rouvrir la croix 8 x 8 redonne exactement le même projet")
    void allerRetourCroix() {
        Project original = croix8x8();
        Path file = dir.resolve("croix.ledproj");
        repository.save(original, file);
        Project reread = repository.load(file);

        assertEquals(original.id(), reread.id());
        assertEquals(original.name(), reread.name());
        assertEquals(original.createdAt(), reread.createdAt());
        assertEquals(original.modifiedAt(), reread.modifiedAt());
        assertEquals(1, reread.schemaVersion());
        assertEquals(original.pattern().id(), reread.pattern().id());
        assertEquals(original.pattern().name(), reread.pattern().name());
        assertEquals(PatternOrigin.GRAPHICAL, reread.pattern().origin());
        assertEquals(new MatrixConfiguration(8, 8), reread.pattern().matrixConfiguration());
        assertEquals(cells(original.pattern()), cells(reread.pattern()));
    }

    @Test
    @DisplayName("TC-19 : nom et sourceText avec accents et € sont relus à l'identique (UTF-8)")
    void accentsEtEuro() throws IOException {
        Instant t = Instant.parse("2026-12-14T08:00:00Z");
        Pattern p = new Pattern(UUID.randomUUID(), "Été à 5 €", PatternOrigin.TEXT, new MatrixConfiguration(7, 12), "Noël 5 € °");
        Project original = new Project(UUID.randomUUID(), "Fête de Noël — 2026", 1, t, t, p);
        Path file = dir.resolve("fete.ledproj");
        repository.save(original, file);
        Project reread = repository.load(file);

        assertEquals("Fête de Noël — 2026", reread.name());
        assertEquals("Été à 5 €", reread.pattern().name());
        assertEquals("Noël 5 € °", reread.pattern().sourceText());
        assertEquals(PatternOrigin.TEXT, reread.pattern().origin());
        // Le fichier est bien en UTF-8 : « € » occupe les 3 octets E2 82 AC.
        assertTrue(new String(Files.readAllBytes(file), StandardCharsets.UTF_8).contains("Noël 5 € °"));
    }

    @Test
    @DisplayName("TC-20 : modifier puis réenregistrer : createdAt inchangé, modifiedAt et cellules mis à jour")
    void reenregistrerApresModification() {
        Project project = croix8x8();
        Path file = dir.resolve("croix.ledproj");
        repository.save(project, file);
        Instant created = project.createdAt();

        project.pattern().setCellState(0, 0, CellState.ON);
        project.markModified();
        repository.save(project, file);
        Project reread = repository.load(file);

        assertEquals(created, reread.createdAt());
        assertEquals(project.modifiedAt(), reread.modifiedAt());
        assertTrue(reread.modifiedAt().isAfter(created));
        assertTrue(reread.pattern().cellAt(0, 0).isOn());
    }

    @Test
    @DisplayName("Le fichier écrit suit la structure du SDD (format, version, metadata, matrix, pattern)")
    void structureEcrite() throws IOException {
        Path file = dir.resolve("croix.ledproj");
        repository.save(croix8x8(), file);
        JsonNode root = JsonMapper.builder().build().readTree(Files.readAllBytes(file));

        assertEquals("led-matrix-project", root.get("format").asString());
        assertEquals(1, root.get("schemaVersion").asInt());
        assertEquals("0.1.0-test", root.get("metadata").get("applicationVersion").asString());
        assertEquals(8, root.get("matrix").get("rows").asInt());
        assertEquals("00011000", root.get("pattern").get("cells").get(0).asString());
        assertEquals("11111111", root.get("pattern").get("cells").get(3).asString());
        assertTrue(root.get("pattern").get("sourceText").isNull());
    }

    @Test
    @DisplayName("L'exemple exact du SDD § 5.2.2.2 A s'ouvre correctement")
    void exempleDuSdd() throws IOException {
        Project p = repository.load(write("sdd.ledproj", SDD_EXAMPLE));
        assertEquals("Nom du projet", p.name());
        assertEquals(UUID.fromString("3f2b8c1e-5d4a-4e7b-9c2d-1a2b3c4d5e6f"), p.id());
        assertEquals(Instant.parse("2026-12-14T08:30:00Z"), p.modifiedAt());
        assertEquals(new MatrixConfiguration(3, 5), p.pattern().matrixConfiguration());
        assertEquals("11001\n01100\n10111\n", cells(p.pattern()));
        assertNull(p.pattern().sourceText());
    }

    // ---------- fichiers absents, corrompus, futurs ----------

    @Test
    @DisplayName("TC-21 : ouvrir un fichier absent → FILE_NOT_FOUND (MSG-09), avec son nom")
    void fichierAbsent() {
        OperationException e = assertThrows(OperationException.class, () -> repository.load(dir.resolve("absent.ledproj")));
        assertEquals(ErrorCode.FILE_NOT_FOUND, e.code());
        assertEquals("absent.ledproj", e.error().detail("name"));
    }

    static Stream<Arguments> corruptedFiles() {
        return Stream.of(
                Arguments.of("fichier vide", ""),
                Arguments.of("pas du JSON", "ceci n'est pas du JSON"),
                Arguments.of("JSON tronqué", SDD_EXAMPLE.substring(0, 120)),
                Arguments.of("tableau au lieu d'objet", "[1, 2, 3]"),
                Arguments.of("format différent", SDD_EXAMPLE.replace("led-matrix-project", "led-matrix-projet")),
                Arguments.of("format absent", SDD_EXAMPLE.replace("\"format\": \"led-matrix-project\",", "")),
                Arguments.of("schemaVersion en texte", SDD_EXAMPLE.replace("\"schemaVersion\": 1", "\"schemaVersion\": \"1\"")),
                Arguments.of("schemaVersion absent", SDD_EXAMPLE.replace("\"schemaVersion\": 1,", "")),
                Arguments.of("metadata absent", SDD_EXAMPLE.replaceFirst("\"metadata\": \\{[^}]*},", "")),
                Arguments.of("projectId invalide", SDD_EXAMPLE.replace("3f2b8c1e-5d4a-4e7b-9c2d-1a2b3c4d5e6f", "pas-un-uuid")),
                Arguments.of("patternId invalide", SDD_EXAMPLE.replace("9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d", "1234")),
                Arguments.of("date invalide", SDD_EXAMPLE.replace("2026-12-14T08:00:00Z", "14/12/2026")),
                Arguments.of("nom du projet vide", SDD_EXAMPLE.replace("\"Nom du projet\"", "\"   \"")),
                Arguments.of("nom du motif absent", SDD_EXAMPLE.replace("\"name\": \"Test Pattern\",", "")),
                Arguments.of("origine inconnue", SDD_EXAMPLE.replace("GRAPHICAL", "DRAWN")),
                Arguments.of("sourceText non texte", SDD_EXAMPLE.replace("\"sourceText\": null", "\"sourceText\": 42")),
                Arguments.of("rows différent du nombre de lignes", SDD_EXAMPLE.replace("\"rows\": 3", "\"rows\": 4")),
                Arguments.of("ligne de mauvaise longueur", SDD_EXAMPLE.replace("\"01100\"", "\"0110\"")),
                Arguments.of("symbole autre que 0/1", SDD_EXAMPLE.replace("\"01100\"", "\"01#00\"")),
                Arguments.of("cells n'est pas un tableau", SDD_EXAMPLE.replace("[\"11001\", \"01100\", \"10111\"]", "\"11001\"")),
                Arguments.of("dimensions nulles", SDD_EXAMPLE.replace("\"columns\": 5", "\"columns\": 0")),
                Arguments.of("dimensions hors bornes (65 lignes)", SDD_EXAMPLE.replace("\"rows\": 3", "\"rows\": 65")),
                Arguments.of("dimension décimale", SDD_EXAMPLE.replace("\"columns\": 5", "\"columns\": 5.0")),
                Arguments.of("clé en double", SDD_EXAMPLE.replace("\"schemaVersion\": 1,", "\"schemaVersion\": 1, \"schemaVersion\": 1,")),
                Arguments.of("contenu après le JSON", SDD_EXAMPLE + " {}"));
    }

    @ParameterizedTest(name = "TC-22 : {0} → PROJECT_UNREADABLE")
    @MethodSource("corruptedFiles")
    void fichiersCorrompus(String label, String content) throws IOException {
        OperationException e = assertThrows(OperationException.class, () -> repository.load(write("abime.ledproj", content)));
        assertEquals(ErrorCode.PROJECT_UNREADABLE, e.code(), label);
    }

    @Test
    @DisplayName("Robustesse : un fichier de plus de 1 Mio est refusé avant lecture (un vrai .ledproj fait moins de 20 Kio)")
    void fichierTropGros() throws IOException {
        Path file = dir.resolve("video.ledproj");
        try (var out = java.nio.channels.FileChannel.open(file, java.nio.file.StandardOpenOption.CREATE_NEW,
                java.nio.file.StandardOpenOption.WRITE)) {
            out.position(JsonProjectRepository.MAX_PROJECT_BYTES);   // fichier creux : 1 Mio + 1 octet
            out.write(java.nio.ByteBuffer.wrap(new byte[] {'x'}));
        }
        OperationException e = assertThrows(OperationException.class, () -> repository.load(file));
        assertEquals(ErrorCode.PROJECT_UNREADABLE, e.code());
    }

    @Test
    @DisplayName("Robustesse : la taille limite elle-même est encore lue (borne exacte)")
    void fichierALaLimite() throws IOException {
        Path file = dir.resolve("limite.ledproj");
        Files.write(file, new byte[(int) JsonProjectRepository.MAX_PROJECT_BYTES]);
        OperationException e = assertThrows(OperationException.class, () -> repository.load(file));
        assertEquals("JSON mal formé", e.error().details().get("reason"), "lu puis refusé comme JSON, pas pour sa taille");
    }

    @Test
    @DisplayName("Robustesse : un dossier choisi à la place d'un fichier → PROJECT_UNREADABLE")
    void dossierAuLieuDeFichier() throws IOException {
        Path folder = Files.createDirectory(dir.resolve("dossier.ledproj"));
        assertEquals(ErrorCode.PROJECT_UNREADABLE,
                assertThrows(OperationException.class, () -> repository.load(folder)).code());
    }

    @Test
    @DisplayName("TC-23 : fichier binaire d'une autre application → PROJECT_UNREADABLE")
    void fichierBinaireQuelconque() throws IOException {
        Path file = dir.resolve("image.ledproj");
        Files.write(file, new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, (byte) 0xFF, (byte) 0xFE});
        assertEquals(ErrorCode.PROJECT_UNREADABLE,
                assertThrows(OperationException.class, () -> repository.load(file)).code());
    }

    @Test
    @DisplayName("TC-24 : schemaVersion inconnue (3) → UNSUPPORTED_SCHEMA_VERSION, rejet propre")
    void versionFuture() throws IOException {
        Path file = write("futur.ledproj", SDD_EXAMPLE.replace("\"schemaVersion\": 1", "\"schemaVersion\": 3"));
        assertEquals(ErrorCode.UNSUPPORTED_SCHEMA_VERSION,
                assertThrows(OperationException.class, () -> repository.load(file)).code());
    }

    @Test
    @DisplayName("TC-39 : des propriétés facultatives inconnues sont ignorées, le fichier s'ouvre")
    void proprieteInconnueIgnoree() throws IOException {
        String withExtras = SDD_EXAMPLE
                .replace("\"schemaVersion\": 1,", "\"schemaVersion\": 1, \"author\": \"Tasse\",")
                .replace("\"applicationVersion\": \"1.0.0\"", "\"applicationVersion\": \"1.0.0\", \"theme\": {\"dark\": true}")
                .replace("\"sourceText\": null,", "\"sourceText\": null, \"color\": \"red\",");
        assertEquals("Nom du projet", repository.load(write("extras.ledproj", withExtras)).name());
    }

    // ---------- écriture ----------

    @Test
    @DisplayName("TC-25 : enregistrer dans un dossier inexistant → WRITE_FAILED (MSG-06)")
    void enregistrerDossierInexistant() {
        OperationException e = assertThrows(OperationException.class,
                () -> repository.save(croix8x8(), dir.resolve("absent").resolve("croix.ledproj")));
        assertEquals(ErrorCode.WRITE_FAILED, e.code());
    }

    @Test
    @DisplayName("TC-26 : disque plein à l'enregistrement → DISK_FULL, ancien .ledproj intact")
    void disquePleinGardeLAncienProjet() throws IOException {
        Path file = dir.resolve("croix.ledproj");
        repository.save(croix8x8(), file);
        byte[] before = Files.readAllBytes(file);
        JsonProjectRepository failing = new JsonProjectRepository("0.1.0-test", MatrixLimits.PROVISIONAL,
                new AtomicFileWriter((out, data) -> {
                    out.write(data, 0, 10);
                    throw new IOException("No space left on device");
                }));

        Project changed = croix8x8();
        OperationException e = assertThrows(OperationException.class, () -> failing.save(changed, file));

        assertEquals(ErrorCode.DISK_FULL, e.code());
        assertArrayEquals(before, Files.readAllBytes(file));
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(1, files.count(), "aucun fichier temporaire ne doit rester");
        }
    }

    // ---------- outils ----------

    @Test
    @DisplayName("Projet animé : schéma 2, les 3 images et la vitesse reviennent à l'identique")
    void allerRetourAnimation() throws IOException {
        Project cross = croix8x8();
        Pattern second = new Pattern(UUID.randomUUID(), "Croix", PatternOrigin.GRAPHICAL, new MatrixConfiguration(8, 8), null);
        second.setCellState(0, 0, CellState.ON);
        Pattern third = new Pattern(UUID.randomUUID(), "Croix", PatternOrigin.GRAPHICAL, new MatrixConfiguration(8, 8), null);
        Project animated = new Project(cross.id(), cross.name(), 2, cross.createdAt(), cross.modifiedAt(),
                java.util.List.of(cross.pattern(), second, third), 4);
        Path file = dir.resolve("anim.ledproj");
        repository.save(animated, file);
        assertEquals(2, JsonMapper.builder().build().readTree(Files.readString(file)).get("schemaVersion").asInt());

        Project reread = repository.load(file);
        assertEquals(3, reread.frames().size());
        assertEquals(4, reread.imagesPerStep());
        for (int i = 0; i < 3; i++) {
            assertEquals(cells(animated.frames().get(i)), cells(reread.frames().get(i)), "image " + (i + 1));
        }
    }

    @Test
    @DisplayName("Projet d'une seule image, vitesse automatique : toujours le schéma 1 du SDD, sans objet animation")
    void sansAnimationResteEnSchema1() throws IOException {
        Path file = dir.resolve("simple.ledproj");
        repository.save(croix8x8(), file);
        JsonNode root = JsonMapper.builder().build().readTree(Files.readString(file));
        assertEquals(1, root.get("schemaVersion").asInt());
        assertNull(root.get("animation"));
    }

    @Test
    @DisplayName("Schéma 2 sans objet animation, ou avec une image de mauvaise taille : PROJECT_UNREADABLE")
    void animationCorrompue() throws IOException {
        Path missing = write("sans.ledproj", SDD_EXAMPLE.replace("\"schemaVersion\": 1", "\"schemaVersion\": 2"));
        assertEquals(ErrorCode.PROJECT_UNREADABLE, assertThrows(OperationException.class, () -> repository.load(missing)).code());
        Project cross = croix8x8();
        Project animated = new Project(cross.id(), cross.name(), 2, cross.createdAt(), cross.modifiedAt(),
                java.util.List.of(cross.pattern(), cross.pattern()), 0);
        Path file = dir.resolve("abime.ledproj");
        repository.save(animated, file);
        Files.writeString(file, Files.readString(file).replaceFirst("(\"frames\"\\s*:\\s*\\[\\s*\\[\\s*\")0", "$1"));
        assertEquals(ErrorCode.PROJECT_UNREADABLE, assertThrows(OperationException.class, () -> repository.load(file)).code());
    }

    private static Project croix8x8() {
        Pattern p = new Pattern(UUID.randomUUID(), "Croix", PatternOrigin.GRAPHICAL, new MatrixConfiguration(8, 8), null);
        for (int i = 0; i < 8; i++) {
            for (int c : new int[] {3, 4}) {
                p.setCellState(i, c, CellState.ON);       // barre verticale
                p.setCellState(c, i, CellState.ON);       // barre horizontale
            }
        }
        Instant t = Instant.parse("2026-12-14T08:00:00Z");
        return new Project(UUID.randomUUID(), "Croix de test", 1, t, t, p);
    }

    private static String cells(Pattern p) {
        StringBuilder s = new StringBuilder();
        for (int r = 0; r < p.matrixConfiguration().rows(); r++) {
            for (int c = 0; c < p.matrixConfiguration().columns(); c++) {
                s.append(p.cellAt(r, c).isOn() ? '1' : '0');
            }
            s.append('\n');
        }
        return s.toString();
    }

    private Path write(String name, String content) throws IOException {
        return Files.writeString(dir.resolve(name), content, StandardCharsets.UTF_8);
    }
}
