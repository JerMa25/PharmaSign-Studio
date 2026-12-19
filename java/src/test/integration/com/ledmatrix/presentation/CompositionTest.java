package com.ledmatrix.presentation;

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

/** Composer un motif : des images et des textes à la suite, retouchables, avec les vrais composants. */
class CompositionTest {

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

    /** Le motif ligne par ligne, pour comparer deux états. */
    private String picture() {
        StringBuilder s = new StringBuilder();
        for (int r = 0; r < model.rows(); r++) {
            for (int c = 0; c < model.columns(); c++) {
                s.append(model.isOn(r, c) ? '#' : '.');
            }
            s.append('\n');
        }
        return s.toString();
    }

    private void cross() {
        model.loadLibraryPattern(model.libraryPattern("pharmacie/croix"));
    }

    @Test
    @DisplayName("Croix + texte tapé lettre par lettre + cœur : tout est à la suite, rien n'est écrit deux fois")
    void croixTexteCoeur() {
        cross();
        for (String typed : new String[] {"P", "PH", "PHAR"}) {
            model.addText(typed, false);
        }
        assertEquals(16 + 2 + 23, model.columns());
        assertEquals(16, model.matrix().columns());
        assertTrue(model.isBand());
        int lit = model.litCount();
        model.addLibraryPattern(model.libraryPattern("pharmacie/coeur"));
        int heart = model.litCount() - lit;
        cross();
        assertEquals(156, model.litCount());
        model.loadLibraryPattern(model.libraryPattern("pharmacie/coeur"));
        assertEquals(heart, model.litCount());
    }

    @Test
    @DisplayName("Entrée valide le texte : le suivant s'écrit après ; effacer le champ rend le motif d'avant")
    void texteApresTexte() {
        cross();
        String alone = picture();
        model.addText("A", false);
        model.addText("", false);
        assertEquals(alone, picture());
        model.addText("A", false);
        model.endAddedText();
        assertEquals("", model.addedText());
        model.addText("B", false);
        assertEquals(16 + 2 + 5 + 2 + 5, model.columns());
        model.undo();
        assertEquals(16 + 2 + 5, model.columns());
    }

    @Test
    @DisplayName("Annuler pendant la frappe : le champ suit le motif, et continuer à taper n'écrit pas deux fois")
    void annuler() {
        cross();
        model.addText("AB", false);
        model.addText("ABC", false);
        model.undo();
        assertEquals("AB", model.addedText());
        model.addText("ABX", false);
        assertEquals(16 + 2 + 17, model.columns());
        model.undo();
        model.undo();
        assertEquals("", model.addedText());
        assertEquals(156, model.litCount());
    }

    @Test
    @DisplayName("Retoucher une LED garde tout ; le texte suivant s'écrit après. Choisir un effet ne coupe pas la frappe")
    void retoucher() {
        cross();
        model.addText("A", false);
        model.setEffect(AnimationEffect.WAVE);
        assertEquals("A", model.addedText());
        model.addText("AB", false);
        assertEquals(16 + 2 + 11, model.columns());
        assertEquals(AnimationEffect.WAVE, model.effect());
        model.startStroke(0, 0, Tool.TOGGLE);
        assertEquals("", model.addedText());
        model.addText("C", false);
        assertTrue(model.isOn(0, 0));
        assertEquals(16 + 2 + 11 + 2 + 5, model.columns());
    }

    @Test
    @DisplayName("Petite matrice + grande image : la hauteur s'agrandit, le premier motif reste centré")
    void hauteurs() {
        model.startStroke(0, 0, Tool.ON);
        model.addLibraryPattern(model.libraryPattern("pharmacie/croix"));
        assertEquals(new MatrixConfiguration(16, 16), model.matrix());
        assertEquals(1 + 2 + 16, model.columns());
        assertTrue(model.isOn(4, 0));
        assertEquals(157, model.litCount());
    }

    @Test
    @DisplayName("Grille vide : ajouter revient à charger ou à écrire normalement")
    void grilleVide() {
        model.addText("A", false);
        String added = picture();
        model.newMatrix(8, 8);
        model.convertText("A");
        assertEquals(picture(), added);
        model.newMatrix(8, 8);
        model.addLibraryPattern(model.libraryPattern("pharmacie/croix"));
        assertEquals(156, model.litCount());
        assertEquals(16, model.columns());
    }

    @Test
    @DisplayName("Trop long : refus, et le motif n'a pas changé")
    void tropLong() {
        cross();
        model.addText("A", false);
        String before = picture();
        assertEquals(ErrorCode.TEXT_TOO_WIDE,
                assertThrows(OperationException.class, () -> model.addText("A".repeat(41), false)).error().code());
        assertEquals(before, picture());
        assertEquals("A", model.addedText());
        model.resize(16, 256);
        model.startStroke(0, 255, Tool.ON);
        assertEquals(ErrorCode.CIRCUIT_TOO_LONG, assertThrows(OperationException.class,
                () -> model.addLibraryPattern(model.libraryPattern("pharmacie/croix"))).error().code());
    }

    @Test
    @DisplayName("Composition animée : modèles ajoutés, effet déjà choisi gardé, export puis réouverture du projet")
    void animeeEtEnregistree() throws Exception {
        cross();
        AnimatedStart text = AnimatedStart.PHARMACY.stream().filter(s -> "PHARMACIE".equals(s.text())).findFirst().orElseThrow();
        model.add(text);
        assertEquals(text.effect(), model.effect());
        assertEquals("PHARMACIE", model.addedText());
        model.setEffect(AnimationEffect.WAVE);
        model.add(AnimatedStart.PHARMACY.getFirst());
        assertEquals(AnimationEffect.WAVE, model.effect());
        assertEquals(16 + 2 + 53 + 2 + 16, model.columns());
        model.export(folder, "enseigne");
        assertEquals(8192, Files.size(folder.resolve("enseigne_U7.bin")));
        String before = picture();
        model.save(folder.resolve("enseigne.ledproj"));
        model.newMatrix(8, 8);
        model.open(folder.resolve("enseigne.ledproj"));
        assertEquals(before, picture());
        assertFalse(model.isDirty());
    }
}
