package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Plusieurs animations à la suite dans un seul .bin, avec les vrais composants et l'EPROM U7. */
class SequenceTest {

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

    private void image(String id, AnimationEffect effect) {
        model.loadLibraryPattern(model.libraryPattern("pharmacie/" + id));
        model.setEffect(effect);
    }

    /** Croix qui grandit, PHARMACIE qui défile, cœur fixe. */
    private void three() {
        image("croix", AnimationEffect.GROW);
        model.addScene();
        model.convertText("PHARMACIE");
        model.setEffect(AnimationEffect.SCROLL_LEFT);
        model.addScene();
        image("coeur", AnimationEffect.NONE);
    }

    private static String cells(Pattern p) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 256; i++) {
            s.append(p.cellAt(i / 16, i % 16).isOn() ? '1' : '0');
        }
        return s.toString();
    }

    /** Relit un écran de l'EPROM comme le fait le circuit : A0-A2 ligne, A3-A4 module, bit 0 à gauche. */
    private static String screen(byte[] u7, int screen) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 256; i++) {
            int y = i / 16, x = i % 16, module = y / 8 * 2 + x / 8;
            s.append(u7[screen * 32 + module * 8 + y % 8] >> (x % 8) & 1);
        }
        return s.toString();
    }

    @Test
    @DisplayName("Trois animations dans un fichier : chaque écran lu par le circuit est celui de l'aperçu, dans l'ordre")
    void unSeulFichier() throws Exception {
        three();
        assertEquals(3, model.sceneCount());
        List<Pattern> loop = model.loopFrames();
        assertEquals(128, loop.size());
        model.export(folder, "trois");
        byte[] file = Files.readAllBytes(folder.resolve("trois_U7.bin"));
        assertEquals(8192, file.length);
        for (int s = 0; s < 256; s++) {
            assertEquals(cells(loop.get(s % 128)), screen(file, s), "écran " + s);
        }
        model.selectScene(0);   // l'animation affichée ne change pas ce qu'on exporte
        assertArrayEquals(file, model.adapted().memory(0));
        String heart = cells(model.libraryPattern("pharmacie/coeur"));
        assertEquals(heart, screen(file, 127));
        assertEquals(heart, screen(file, 90));
        assertNotEquals(heart, screen(file, 80));
    }

    @Test
    @DisplayName("Trois au plus ; chaque animation se modifie seule ; supprimer et annuler retrouvent tout")
    void modifier() {
        three();
        model.addScene();
        assertEquals(3, model.sceneCount());
        model.selectScene(0);
        assertEquals(AnimationEffect.GROW, model.effect());
        assertEquals(156, model.litCount());
        model.startStroke(0, 0, Tool.ON);
        model.selectScene(1);
        assertEquals(53, model.columns());
        model.selectScene(2);
        model.startStroke(0, 0, Tool.ON);
        model.undo();
        model.undo();
        assertEquals(0, model.currentScene());
        assertFalse(model.isOn(0, 0));
        assertFalse(scene(2));
        model.redo();
        model.redo();
        assertTrue(scene(2));
        assertTrue(scene(0));
        model.selectScene(1);
        model.removeScene();
        assertEquals(2, model.sceneCount());
        model.undo();
        assertEquals(3, model.sceneCount());
        assertEquals(53, model.columns());
        model.newMatrix(8, 8);
        assertEquals(1, model.sceneCount());
        assertEquals(0, model.currentScene());
    }

    private boolean scene(int index) {
        model.selectScene(index);
        return model.isOn(0, 0);
    }

    @Test
    @DisplayName("Temps : le texte est servi d'abord ; une grille vide n'en prend pas ; texte trop rapide signalé")
    void temps() {
        image("croix", AnimationEffect.GROW);
        assertEquals(128, model.screens());
        model.addScene();
        assertEquals(0, model.screens());
        assertEquals(128, model.loopFrames().size());
        assertTrue(model.exportWarnings().isEmpty());
        model.convertText("PHARMACIE");
        assertTrue(model.screens() >= 53 + 16, "" + model.screens());
        assertFalse(model.tooFast());
        model.addScene();
        image("coeur", AnimationEffect.BEAT);
        model.selectScene(1);
        assertTrue(model.tooFast());
        assertEquals(128, model.loopFrames().size());
    }

    @Test
    @DisplayName("Une animation trop grande, même cachée, bloque l'export ; toutes vides : avertissement")
    void refus() {
        model.newMatrix(32, 32);
        model.startStroke(0, 0, Tool.ON);
        model.addScene();
        model.loadLibraryPattern(model.libraryPattern("pharmacie/croix"));
        assertFalse(model.sceneFits(0));
        assertEquals(ErrorCode.CIRCUIT_TOO_TALL,
                assertThrows(OperationException.class, () -> model.export(folder, "x")).error().code());
        assertFalse(Files.exists(folder.resolve("x_U7.bin")));
        model.newMatrix(16, 16);
        model.addScene();
        assertEquals(1, model.exportWarnings().size());
        assertTrue(model.loopFrames().isEmpty());
        assertEquals(8192, model.adapted().memory(0).length);
    }

    @ParameterizedTest
    @EnumSource(AnimationEffect.class)
    @DisplayName("Trois fois le même effet : jamais plus de 3 éclairs par seconde (UXD, section 11)")
    void eclairs(AnimationEffect effect) {
        for (int i = 0; i < 3; i++) {
            if (i > 0) {
                model.addScene();
            }
            image("croix", effect);
        }
        List<Pattern> loop = model.loopFrames();
        int flashes = 0;
        for (int s = 0; s < 128; s++) {
            String a = cells(loop.get(s)), b = cells(loop.get((s + 1) % 128));
            int on = 0;
            for (int k = 0; k < 256; k++) {
                on += a.charAt(k) == '0' && b.charAt(k) == '1' ? 1 : 0;
            }
            flashes += on > 64 ? 1 : 0;
        }
        assertTrue(flashes <= 6, effect + " : " + flashes);
    }
}
