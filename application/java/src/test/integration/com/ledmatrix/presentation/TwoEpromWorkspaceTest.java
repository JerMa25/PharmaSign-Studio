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
import com.ledmatrix.domain.AnimationComposer;
import com.ledmatrix.domain.*;
import com.ledmatrix.infrastructure.*;
import com.ledmatrix.presentation.WorkspaceModel.Tool;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.ParameterizedTest;
import com.ledmatrix.domain.Pattern;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;

/** Montage de l'équipe (U4 + U5), actif depuis le 17 déc. 2026 : boucle longue (256 images), animations à leur rythme. */
class TwoEpromWorkspaceTest {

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
                new ExportBinaryUseCase(new LocalBinaryFileWriter(), new TwoEpromPanelAdapter()),
                new ConvertTextToPatternUseCase(new TextPatternConverterImpl(font), font, limits),
                new BrowsePatternLibraryUseCase(library), new LoadPatternUseCase(library),
                new RecentProjectsUseCase(new JsonRecentProjects(folder.resolve("recents.json"))),
                new DimensionValidator(limits), limits));
        model.newMatrix(8, 8);
    }

    /** Relit une image comme le circuit : U4 colonnes 1-8, U5 9-16 ; A3 = moitié basse ; bit 0 en haut. */
    private static String image(byte[] u4, byte[] u5, int image) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 256; i++) {
            int y = i / 16, x = i % 16;
            s.append((x < 8 ? u4 : u5)[image * 16 + (y < 8 ? 0 : 8) + x % 8] >> (y % 8) & 1);
        }
        return s.toString();
    }

    private static String cells(Pattern p) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 256; i++) {
            s.append(p.cellAt(i / 16, i % 16).isOn() ? '1' : '0');
        }
        return s.toString();
    }

    @ParameterizedTest
    @EnumSource(value = AnimationEffect.class, names = "NONE", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("Chaque effet, sur un dessin et sur un texte : les 256 images relues dans U4 et U5 sont celles de l'aperçu")
    void apercuEtFichiers(AnimationEffect effect) throws Exception {
        for (boolean text : new boolean[] {false, true}) {
            model.newMatrix(16, 16);
            if (text) {
                model.convertText("PHARMACIE DE GARDE");
            } else {
                model.loadLibraryPattern(model.libraryPattern("pharmacie/hygie"));
            }
            model.setEffect(effect);
            assertFalse(model.effectFallsBack(), "la boucle est assez longue pour toutes les pages");
            model.export(folder, "essai");
            byte[] u4 = Files.readAllBytes(folder.resolve("essai_U4.bin")), u5 = Files.readAllBytes(folder.resolve("essai_U5.bin"));
            assertEquals(8192, u4.length);
            assertEquals(8192, u5.length);
            List<Pattern> frames = model.animationFrames();
            for (int i = 0; i < 512; i++) {
                assertEquals(cells(frames.get(AnimationComposer.frameAt(i % 256, frames.size(), 256))), image(u4, u5, i), effect + ", image " + i);
            }
        }
    }

    @Test
    @DisplayName("Rythme : un effet dure environ 3 s, il n'est pas étiré sur toute la boucle ; le texte avance colonne par colonne")
    void rythme() {
        assertEquals(0.05087, model.hardware().imageSeconds(), 0.00001, "rapport de l'équipe, § 5.3 : 50,87 ms par image");
        model.newMatrix(16, 16);
        model.loadLibraryPattern(model.libraryPattern("pharmacie/croix"));
        model.setEffect(AnimationEffect.NEGATIVE);
        int changes = 0;
        List<Pattern> frames = model.animationFrames();
        for (int i = 1; i < frames.size(); i++) {
            changes += cells(frames.get(i)).equals(cells(frames.get(i - 1))) ? 0 : 1;
        }
        double seconds = model.hardware().loopSeconds() / ((changes + 1) / 2.0);
        assertTrue(seconds > 2.5 && seconds < 4, "" + seconds);
        model.convertText("PHARMACIE");
        model.setEffect(AnimationEffect.SCROLL_LEFT);
        long distinct = model.animationFrames().stream().distinct().count();
        assertEquals(53 + 16, distinct, "aucune colonne sautée");
    }

    @Test
    @DisplayName("Plusieurs animations : jusqu'à 6, et les deux fichiers montrent la boucle de l'aperçu")
    void sequence() throws Exception {
        assertEquals(6, model.maxScenes());
        model.convertText("OUVERT");
        model.setEffect(AnimationEffect.SCROLL_LEFT);
        model.addScene();
        model.loadLibraryPattern(model.libraryPattern("pharmacie/coeur"));
        model.setEffect(AnimationEffect.BEAT);
        model.export(folder, "deux");
        byte[] u4 = Files.readAllBytes(folder.resolve("deux_U4.bin")), u5 = Files.readAllBytes(folder.resolve("deux_U5.bin"));
        List<Pattern> loop = model.loopFrames();
        assertEquals(256, loop.size());
        for (int i = 0; i < 256; i++) {
            assertEquals(cells(loop.get(i)), image(u4, u5, i), "image " + i);
        }
    }

    private void exportMatchesPreview(List<Pattern> frames) throws Exception {
        model.export(folder, "vu");
        byte[] u4 = Files.readAllBytes(folder.resolve("vu_U4.bin")), u5 = Files.readAllBytes(folder.resolve("vu_U5.bin"));
        for (int i = 0; i < 512; i++) {
            assertEquals(cells(frames.get(AnimationComposer.frameAt(i % 256, frames.size(), 256))), image(u4, u5, i), "image " + i);
        }
    }

    @Test
    @DisplayName("Sans effet : un petit motif est centré, dans l'aperçu comme sur le circuit, et au même endroit qu'avec un effet")
    void petitMotifSansEffet() throws Exception {
        model.startStroke(0, 0, Tool.ON);
        List<Pattern> still = model.animationFrames();
        assertEquals(1, still.size());
        assertTrue(still.getFirst().cellAt(4, 4).isOn());
        assertFalse(model.adapted().scrolling());
        exportMatchesPreview(still);
        model.setEffect(AnimationEffect.BLINK);
        assertEquals(cells(still.getFirst()), cells(model.animationFrames().getFirst()));
    }

    @Test
    @DisplayName("Sans effet : un motif de 16 × 16 est montré et exporté tel quel")
    void pleinPanneauSansEffet() throws Exception {
        model.newMatrix(16, 16);
        model.startStroke(0, 3, Tool.ON);
        assertTrue(model.animationFrames().isEmpty());
        exportMatchesPreview(List.of(model.pattern()));
    }

    @Test
    @DisplayName("Sans effet : un texte long défile dans l'aperçu comme sur le circuit, à une vitesse lisible")
    void texteLongSansEffet() throws Exception {
        model.convertText("PHARMACIE");
        List<Pattern> frames = model.animationFrames();
        exportMatchesPreview(frames);
        int steps = 0;
        for (int i = 1; i < frames.size(); i++) {
            steps += cells(frames.get(i)).equals(cells(frames.get(i - 1))) ? 0 : 1;
        }
        double speed = steps / model.hardware().loopSeconds();
        assertTrue(speed > 4 && speed < 13, speed + " colonnes par seconde");
        model.setEffect(AnimationEffect.SCROLL_LEFT);
        assertEquals(frames.stream().map(TwoEpromWorkspaceTest::cells).toList(),
                model.animationFrames().stream().map(TwoEpromWorkspaceTest::cells).toList());
        model.newMatrix(8, 241);
        model.startStroke(0, 0, Tool.ON);
        assertEquals(ErrorCode.CIRCUIT_TOO_LONG, assertThrows(OperationException.class, () -> model.adapted()).error().code());
    }

    @Test
    @DisplayName("Enregistrer puis rouvrir : l'effet et toutes les animations reviennent, et l'export est identique")
    void enregistrerLesAnimations() throws Exception {
        model.convertText("OUVERT");
        assertFalse(model.isDirty() && model.projectFile().isPresent());
        model.setEffect(AnimationEffect.TYPE);
        Path one = folder.resolve("une.ledproj"), several = folder.resolve("trois.ledproj");
        model.save(one);
        model.setEffect(AnimationEffect.WAVE);
        assertTrue(model.isDirty(), "changer d'effet est une modification à enregistrer");
        model.open(one);
        assertEquals(AnimationEffect.TYPE, model.effect());
        assertEquals(1, model.sceneCount());

        model.addScene();
        model.loadLibraryPattern(model.libraryPattern("pharmacie/coeur"));
        model.setEffect(AnimationEffect.BEAT);
        model.addScene();
        model.start(AnimatedStart.PHARMACY.getFirst());
        model.selectScene(1);
        byte[] u4 = model.adapted().memory(0), u5 = model.adapted().memory(1);
        model.save(several);
        model.newMatrix(16, 16);
        assertEquals(1, model.sceneCount());
        model.open(several);
        assertFalse(model.isDirty());
        assertFalse(model.canUndo());
        assertEquals(3, model.sceneCount());
        assertEquals(1, model.currentScene());
        assertEquals(AnimationEffect.BEAT, model.effect());
        assertEquals(AnimationEffect.TYPE, model.sceneEffect(0));
        assertArrayEquals(u4, model.adapted().memory(0));
        assertArrayEquals(u5, model.adapted().memory(1));
    }
}
