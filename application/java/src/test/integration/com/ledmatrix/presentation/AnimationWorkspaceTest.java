package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ledmatrix.application.usecase.*;
import com.ledmatrix.application.validation.DimensionValidator;
import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.MatrixLimits;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.*;
import com.ledmatrix.infrastructure.*;
import com.ledmatrix.presentation.WorkspaceModel.Tool;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Animer le motif de l'utilisateur (texte, dessin, bibliothèque), avec les vrais composants et l'EPROM U7. */
class AnimationWorkspaceTest {

    @TempDir
    Path folder;
    private WorkspaceModel model;

    @BeforeEach
    void assembler() {
        MatrixLimits limits = MatrixLimits.PROVISIONAL;
        var repository = new JsonProjectRepository("test", limits);
        var font = new ResourceGlyphCatalog();
        var library = new BuiltInPatternCatalog();
        model = new WorkspaceModel(new ApplicationServices(
                new ConfigureMatrixUseCase(new MatrixConfigurationServiceImpl(limits.maxRows(), limits.maxColumns()), new DimensionValidator(limits)),
                new CreateOrEditPatternUseCase(new PatternServiceImpl()),
                new GenerateBinaryUseCase(new LogicalBinaryEncoderImpl()),
                new SaveProjectUseCase(repository), new OpenProjectUseCase(repository),
                new ExportBinaryUseCase(new LocalBinaryFileWriter(), new SingleEpromPanelAdapter()),
                new ConvertTextToPatternUseCase(new TextPatternConverterImpl(font), font, limits),
                new BrowsePatternLibraryUseCase(library), new LoadPatternUseCase(library),
                new RecentProjectsUseCase(new JsonRecentProjects(folder.resolve("recents.json"))),
                new DimensionValidator(limits), limits));
        model.newMatrix(8, 8);
    }

    @Test
    @DisplayName("« BONJOUR » animé : le fichier exporté contient l'animation ; sans effet, le défilement habituel")
    void texteAnime() throws Exception {
        model.convertText("BONJOUR");
        byte[] still = model.adapted().memory(0);
        model.setEffect(AnimationEffect.WAVE);
        model.export(folder, "bonjour");
        byte[] file = Files.readAllBytes(folder.resolve("bonjour_U7.bin"));
        assertEquals(8192, file.length);
        assertArrayEquals(model.adapted().memory(0), file);
        assertFalse(java.util.Arrays.equals(still, file));
        model.setEffect(AnimationEffect.NONE);
        assertArrayEquals(still, model.adapted().memory(0));
    }

    @Test
    @DisplayName("Le dessin reste modifiable : l'animation suit chaque changement ; effet annulable")
    void dessinAnime() {
        model.startStroke(0, 0, Tool.ON);
        model.setEffect(AnimationEffect.BLINK);
        byte[] before = model.adapted().memory(0);
        model.startStroke(4, 4, Tool.ON);
        assertEquals(AnimationEffect.BLINK, model.effect());
        assertFalse(java.util.Arrays.equals(before, model.adapted().memory(0)));
        model.undo();
        assertArrayEquals(before, model.adapted().memory(0));
        model.undo();
        assertEquals(AnimationEffect.NONE, model.effect());
        model.redo();
        assertEquals(AnimationEffect.BLINK, model.effect());
        model.newMatrix(8, 8);
        assertEquals(AnimationEffect.NONE, model.effect());
    }

    @Test
    @DisplayName("Tous les points de départ de pharmacie se chargent, s'animent et s'exportent ; un seul « annuler »")
    void departsPharmacie() {
        for (AnimatedStart start : AnimatedStart.PHARMACY) {
            model.newMatrix(8, 8);
            assertEquals(new MatrixConfiguration(16, 16), model.thumbnail(start).matrixConfiguration(), start.name());
            model.start(start);
            assertEquals(start.effect(), model.effect());
            assertFalse(model.effectFallsBack(), start.name());
            assertTrue(model.adapted().steps() > 1, start.name());
            model.undo();
            assertEquals(8, model.rows());
            assertEquals(0, model.litCount());
        }
    }

    @Test
    @DisplayName("Enseignes (PHARMACIE, DE GARDE…) : un clic, elles défilent et s'exportent ; un seul « annuler »")
    void enseignes() {
        for (var s : model.libraryPatterns("enseignes")) {
            model.newMatrix(8, 8);
            model.start(AnimatedStart.banner(s.name(), s.id()));
            assertEquals(AnimationEffect.SCROLL_LEFT, model.effect());
            assertEquals(new MatrixConfiguration(16, 16), model.matrix());
            assertFalse(model.effectFallsBack(), s.name());
            assertTrue(model.adapted().steps() > 16, s.name());
            model.undo();
            assertEquals(0, model.litCount());
        }
    }

    @Test
    @DisplayName("Un clic : petit motif centré, grand motif entier (la matrice s'agrandit)")
    void unClic() {
        model.loadLibraryPattern(model.libraryPattern("pharmacie/croix"));
        assertEquals(new MatrixConfiguration(16, 16), model.matrix());
        assertEquals(156, model.litCount());
        model.loadLibraryPattern(model.libraryPattern("formes/carre"));
        assertEquals(new MatrixConfiguration(16, 16), model.matrix());
        assertTrue(model.isOn(4, 4));
        assertEquals(28, model.litCount());
    }

    @Test
    @DisplayName("Motif plus haut que le panneau : même refus avec ou sans effet, rien n'est écrit")
    void tropHaut() {
        model.newMatrix(32, 32);
        model.startStroke(0, 0, Tool.ON);
        model.setEffect(AnimationEffect.GROW);
        assertEquals(ErrorCode.CIRCUIT_TOO_TALL,
                assertThrows(OperationException.class, () -> model.export(folder, "x")).error().code());
        assertFalse(Files.exists(folder.resolve("x_U7.bin")));
    }
}
