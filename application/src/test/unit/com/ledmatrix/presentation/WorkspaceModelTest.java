package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.PatternOrigin;
import com.ledmatrix.presentation.WorkspaceModel.Placement;
import com.ledmatrix.presentation.WorkspaceModel.Tool;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Le modèle de l'espace de travail : toute la logique de l'écran, testée sans fenêtre. */
class WorkspaceModelTest {

    private TestServices fakes;
    private WorkspaceModel model;

    @BeforeEach
    void setUp() {
        fakes = new TestServices();
        model = new WorkspaceModel(fakes.services());
        model.newMatrix(3, 5);
    }

    /** Dessine « 11001 / 01100 / 10111 », le motif du SDD. */
    private void drawSddPattern() {
        String[] rows = {"11001", "01100", "10111"};
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 5; c++) {
                if (rows[r].charAt(c) == '1') {
                    model.startStroke(r, c, Tool.ON);
                }
            }
        }
    }

    private String hex() {
        return HexFormat.ofDelimiter(" ").withUpperCase().formatHex(model.binary().payload());
    }

    @Nested
    @DisplayName("Nouvelle matrice")
    class NewMatrix {
        @Test
        @DisplayName("Crée une grille vide, sans titre et sans modification")
        void grilleVide() {
            assertEquals(3, model.rows());
            assertEquals(5, model.columns());
            assertEquals(0, model.litCount());
            assertEquals("Sans titre", model.documentName());
            assertFalse(model.isDirty());
            assertFalse(model.canUndo());
        }

        @Test
        @DisplayName("Dimensions saisies invalides : MSG-01 / MSG-02 via C12, sans exception")
        void validationDesChamps() {
            assertTrue(model.validateDimensions("8", "8").isValid());
            assertEquals(ErrorCode.DIMENSION_OUT_OF_RANGE, model.validateDimensions("80", "8").errors().getFirst().code());
            assertFalse(model.validateDimensions("", "abc").isValid());
        }

        @Test
        @DisplayName("Hors bornes → refus par le cas d'utilisation")
        void horsBornes() {
            assertThrows(OperationException.class, () -> model.newMatrix(65, 8));
        }
    }

    @Nested
    @DisplayName("Dessin et binaire")
    class Drawing {
        @Test
        @DisplayName("Glissé rapide : les cases sautées entre deux positions reçues sont peintes (ligne continue)")
        void glisseRapideContinu() {
            model.newMatrix(8, 8);
            model.startStroke(0, 0, Tool.ON);
            model.continueStroke(0, 7);            // une seule position reçue pour toute la ligne
            model.continueStroke(7, 0);            // puis une diagonale entière
            for (int c = 0; c < 8; c++) {
                assertTrue(model.isOn(0, c), "ligne 1, colonne " + (c + 1));
                assertTrue(model.isOn(7 - c, c), "diagonale, colonne " + (c + 1));
            }
            assertEquals(15, model.litCount());
            model.undo();                          // un seul glissé : une seule annulation
            assertEquals(0, model.litCount());
        }

        @Test
        @DisplayName("Le motif du SDD donne C8 60 B8 (CA-03)")
        void vecteurSdd() {
            drawSddPattern();
            assertEquals("C8 60 B8", hex());
            assertEquals(9, model.litCount());
            assertTrue(model.isDirty());
        }

        @Test
        @DisplayName("Basculer : le 1er clic décide pour tout le glissé (prototype de Tasse)")
        void basculerGlisse() {
            model.startStroke(0, 0, Tool.TOGGLE);      // OFF → ON : le glissé allume
            model.continueStroke(0, 1);
            model.continueStroke(0, 2);
            assertEquals("E0 00 00", hex());
            model.startStroke(0, 1, Tool.TOGGLE);      // ON → OFF : le glissé éteint
            model.continueStroke(0, 2);
            assertEquals("80 00 00", hex());
        }

        @Test
        @DisplayName("Éteindre sur une cellule éteinte ne change rien")
        void eteindre() {
            model.startStroke(1, 1, Tool.OFF);
            assertEquals(0, model.litCount());
        }

        @Test
        @DisplayName("Un glissé hors de la grille est ignoré")
        void horsGrille() {
            model.startStroke(0, 0, Tool.ON);
            model.continueStroke(5, 9);
            assertEquals(1, model.litCount());
        }

        @Test
        @DisplayName("Inverser puis effacer")
        void inverserEffacer() {
            drawSddPattern();
            model.invert();
            assertEquals("30 98 40", hex());   // 00110 / 10011 / 01000
            model.clear();
            assertEquals(0, model.litCount());
        }

        @Test
        @DisplayName("Les écouteurs sont prévenus à chaque changement")
        void ecouteurs() {
            AtomicInteger calls = new AtomicInteger();
            model.addListener(calls::incrementAndGet);
            model.startStroke(0, 0, Tool.ON);
            model.clear();
            assertEquals(2, calls.get());
        }
    }

    @Nested
    @DisplayName("Annuler et rétablir (D-04)")
    class UndoRedo {
        @Test
        @DisplayName("Un glissé entier s'annule en une fois, puis se rétablit")
        void glisseEntier() {
            model.startStroke(0, 0, Tool.ON);
            model.continueStroke(0, 1);
            model.continueStroke(0, 2);
            model.undo();
            assertEquals(0, model.litCount());
            assertTrue(model.canRedo());
            model.redo();
            assertEquals(3, model.litCount());
        }

        @Test
        @DisplayName("Glissé qui commence sur une cellule déjà dans le bon état : quand même annulable")
        void glisseDepuisCelluleInchangee() {
            model.startStroke(0, 0, Tool.ON);
            model.startStroke(0, 0, Tool.ON);      // déjà allumée : rien ne change ici…
            model.continueStroke(0, 1);            // …mais le glissé allume (0,1)
            model.undo();
            assertEquals("80 00 00", hex());
            model.undo();
            assertEquals(0, model.litCount());
            assertFalse(model.canUndo());
        }

        @Test
        @DisplayName("Un clic qui ne change rien ne crée pas d'entrée d'historique")
        void clicSansEffet() {
            model.startStroke(0, 0, Tool.OFF);
            assertFalse(model.canUndo());
        }

        @Test
        @DisplayName("Une nouvelle action vide l'historique « rétablir »")
        void nouvelleActionVideRedo() {
            model.startStroke(0, 0, Tool.ON);
            model.undo();
            model.startStroke(1, 1, Tool.ON);
            assertFalse(model.canRedo());
        }

        @Test
        @DisplayName("L'historique est limité à 50 actions (comme le prototype de Tasse)")
        void limite() {
            for (int i = 0; i < 60; i++) {
                model.startStroke(0, 0, Tool.TOGGLE);
            }
            int undone = 0;
            while (model.canUndo()) {
                model.undo();
                undone++;
            }
            assertEquals(50, undone);
        }

        @Test
        @DisplayName("Effacer et inverser s'annulent aussi")
        void effacerAnnulable() {
            drawSddPattern();
            model.clear();
            model.undo();
            assertEquals("C8 60 B8", hex());
        }
    }

    @Nested
    @DisplayName("Changer les dimensions (SCR-09)")
    class Resize {
        @Test
        @DisplayName("Réduire : annonce les LED perdues, garde le coin haut gauche")
        void reduire() {
            drawSddPattern();                       // 11001 / 01100 / 10111
            assertEquals(5, model.ledsLostByResize(2, 3));   // 9 allumées, 4 restent (110 / 011)
            model.resize(2, 3);
            assertEquals(2, model.rows());
            assertEquals(3, model.columns());
            assertEquals("C0 60", hex());           // 110 / 011
        }

        @Test
        @DisplayName("Agrandir : rien n'est perdu, les nouvelles cellules sont éteintes ; annulable")
        void agrandir() {
            drawSddPattern();
            assertEquals(0, model.ledsLostByResize(4, 9));
            model.resize(4, 9);
            assertEquals(9, model.litCount());
            model.undo();
            assertEquals(3, model.rows());
            assertEquals("C8 60 B8", hex());
        }
    }

    @Nested
    @DisplayName("Fichiers : .ledproj et .bin")
    class Files {
        private final Path file = Path.of("croix_signalisation.ledproj");

        @Test
        @DisplayName("Enregistrer : le nom du fichier devient le nom du projet et du motif (D-11)")
        void enregistrer() {
            drawSddPattern();
            model.save(file);
            var saved = fakes.disk.get(file);
            assertEquals("croix_signalisation", saved.name());
            assertEquals("croix_signalisation", saved.pattern().name());
            assertFalse(model.isDirty());
            assertEquals("croix_signalisation.ledproj", model.documentName());
            assertEquals(file, model.projectFile().orElseThrow());
        }

        @Test
        @DisplayName("Ouvrir : retrouve le motif, sans modification ni historique")
        void ouvrir() {
            drawSddPattern();
            model.save(file);
            model.newMatrix(8, 8);
            model.open(file);
            assertEquals("C8 60 B8", hex());
            assertFalse(model.isDirty());
            assertFalse(model.canUndo());
        }

        @Test
        @DisplayName("Réenregistrer garde l'identifiant et la date de création du projet")
        void reenregistrer() {
            model.save(file);
            var first = fakes.disk.get(file);
            model.startStroke(0, 0, Tool.ON);
            model.save(file);
            var second = fakes.disk.get(file);
            assertEquals(first.id(), second.id());
            assertEquals(first.createdAt(), second.createdAt());
        }

        @Test
        @DisplayName("Ouvrir un fichier absent : l'erreur remonte, le motif courant est intact")
        void ouvrirAbsent() {
            drawSddPattern();
            OperationException e = assertThrows(OperationException.class, () -> model.open(Path.of("absent.ledproj")));
            assertEquals(ErrorCode.FILE_NOT_FOUND, e.error().code());
            assertEquals("C8 60 B8", hex());
        }

        @Test
        @DisplayName("Exporter écrit les deux fichiers du montage (U4, U5) ; motif tout éteint → avertissement MSG-12")
        void exporter() {
            assertEquals(ErrorCode.PATTERN_ALL_OFF, model.exportWarnings().getFirst().code());
            drawSddPattern();
            assertTrue(model.exportWarnings().isEmpty());
            Path folder = Path.of("sortie");
            var files = model.export(folder, "motif");
            assertEquals(folder.resolve("motif_U4.bin"), files.paths().getFirst());
            byte[] u4 = fakes.exported.get(folder.resolve("motif_U4.bin"));
            byte[] u5 = fakes.exported.get(folder.resolve("motif_U5.bin"));
            assertEquals(8192, u4.length);
            assertEquals(8192, u5.length);
            // Motif du SDD 11001 / 01100 / 10111, en haut à gauche : une colonne par octet, bit 0 en haut.
            assertEquals("05 03 06 04 05 00 00 00", HexFormat.ofDelimiter(" ").withUpperCase().formatHex(u4, 0, 8));
            assertArrayEquals(model.adapted().memory(0), u4);
        }

        @Test
        @DisplayName("Matrice de plus de 16 lignes : le montage la refuse (CIRCUIT_TOO_TALL), rien n'est écrit")
        void tropHautePourLeMontage() {
            model.newMatrix(17, 8);
            OperationException e = assertThrows(OperationException.class, () -> model.adapted());
            assertEquals(ErrorCode.CIRCUIT_TOO_TALL, e.code());
            assertThrows(OperationException.class, () -> model.export(Path.of("sortie"), "x"));
            assertTrue(fakes.exported.isEmpty());
        }

        @Test
        @DisplayName("Un nouveau motif a l'origine GRAPHICAL")
        void origine() {
            assertEquals(PatternOrigin.GRAPHICAL, model.pattern().origin());
        }
    }

    @Nested
    @DisplayName("Texte (onglet Texte, C06)")
    class Text {
        @BeforeEach
        void matrice8x8() {
            model.newMatrix(8, 8);
        }

        @Test
        @DisplayName("« OK » dans 8 × 8 : bande 8 × 11, la matrice reste 8 × 8 ; annulable")
        void bande() {
            model.convertText("OK");
            assertEquals(new MatrixConfiguration(8, 11), model.pattern().matrixConfiguration());
            assertEquals(new MatrixConfiguration(8, 8), model.matrix());
            assertTrue(model.isBand());
            assertEquals(PatternOrigin.TEXT, model.pattern().origin());
            assertEquals("OK", model.pattern().sourceText());
            assertTrue(model.isDirty());
            model.undo();
            assertEquals(new MatrixConfiguration(8, 8), model.pattern().matrixConfiguration());
            assertFalse(model.isBand());
        }

        @Test
        @DisplayName("« I » tient dans 8 × 8 : pas de bande")
        void pasDeBande() {
            model.convertText("I");
            assertFalse(model.isBand());
            assertTrue(model.litCount() > 0);
        }

        @Test
        @DisplayName("Matrice de 6 lignes → MATRIX_TOO_SHORT (MSG-13), motif intact, rien à annuler")
        void tropBasse() {
            model.newMatrix(6, 8);
            OperationException e = assertThrows(OperationException.class, () -> model.convertText("A"));
            assertEquals(ErrorCode.MATRIX_TOO_SHORT, e.error().code());
            assertFalse(model.canUndo());
        }

        @Test
        @DisplayName("Avertissement MSG-03 pour un caractère hors police, aucun pour « PRIX € »")
        void avertissements() {
            assertEquals(ErrorCode.UNSUPPORTED_CHARACTER, model.textWarnings("A☺").getFirst().code());
            assertTrue(model.textWarnings("PRIX €").isEmpty());
        }

        @Test
        @DisplayName("Texte vide → TEXT_EMPTY (MSG-04)")
        void vide() {
            assertEquals(ErrorCode.TEXT_EMPTY, assertThrows(OperationException.class, () -> model.convertText("")).error().code());
        }
    }

    @Nested
    @DisplayName("Bibliothèque et « Adapter un motif » (SCR-08)")
    class Library {
        @BeforeEach
        void matrice4x4() {
            model.newMatrix(4, 4);
        }

        @Test
        @DisplayName("Catégories et vignettes viennent du cas d'utilisation")
        void parcourir() {
            assertEquals("Test", model.libraryCategories().getFirst().name());
            assertEquals(2, model.libraryPatterns("test").size());
        }

        @Test
        @DisplayName("Motif plus petit, centré : 2 × 2 au milieu de 4 × 4")
        void centrer() {
            var petit = model.libraryPattern("test/petit");
            assertTrue(model.needsAdaptation(petit));
            model.placeLibraryPattern(petit, Placement.CENTER);
            assertEquals("00 60 60 00", hex());
            assertEquals(PatternOrigin.PREDEFINED, model.pattern().origin());
            assertEquals(new MatrixConfiguration(4, 4), model.matrix());
        }

        @Test
        @DisplayName("Placer en haut à gauche")
        void hautGauche() {
            model.placeLibraryPattern(model.libraryPattern("test/petit"), Placement.TOP_LEFT);
            assertEquals("C0 C0 00 00", hex());
        }

        @Test
        @DisplayName("Passer la matrice à la taille du motif ; annuler rend la matrice d'avant")
        void changerMatrice() {
            model.placeLibraryPattern(model.libraryPattern("test/petit"), Placement.RESIZE_MATRIX);
            assertEquals(new MatrixConfiguration(2, 2), model.matrix());
            assertEquals("C0 C0", hex());
            model.undo();
            assertEquals(new MatrixConfiguration(4, 4), model.matrix());
        }

        @Test
        @DisplayName("Motif plus grand : les LED coupées sont annoncées (2 sur les 10 de la ligne)")
        void recadrage() {
            model.newMatrix(8, 8);
            var grand = model.libraryPattern("test/grand");
            assertEquals(2, model.ledsLostByPlacement(grand, Placement.CENTER));
            assertEquals(2, model.ledsLostByPlacement(grand, Placement.TOP_LEFT));
            assertEquals(0, model.ledsLostByPlacement(grand, Placement.RESIZE_MATRIX));
            model.placeLibraryPattern(grand, Placement.CENTER);
            assertEquals(8, model.litCount());
        }

        @Test
        @DisplayName("Même taille que la matrice : pas d'adaptation à demander")
        void memeTaille() {
            model.newMatrix(2, 2);
            assertFalse(model.needsAdaptation(model.libraryPattern("test/petit")));
        }

        @Test
        @DisplayName("Motif inconnu → PATTERN_NOT_FOUND")
        void inconnu() {
            assertEquals(ErrorCode.PATTERN_NOT_FOUND,
                    assertThrows(OperationException.class, () -> model.libraryPattern("test/absent")).error().code());
        }
    }

    @Nested
    @DisplayName("Projets récents (D-19)")
    class Recent {
        @Test
        @DisplayName("Enregistrer puis ouvrir : le projet est en tête de liste, avec ses dimensions")
        void enTete() {
            Path file = Path.of("a.ledproj");
            model.save(file);
            assertEquals(1, model.recentProjects().size());
            assertEquals(3, model.recentProjects().getFirst().rows());
            model.open(file);
            assertEquals(1, model.recentProjects().size());
        }

        @Test
        @DisplayName("Retirer un projet de la liste (MSG-09)")
        void retirer() {
            model.save(Path.of("a.ledproj"));
            model.forgetRecent(Path.of("a.ledproj"));
            assertTrue(model.recentProjects().isEmpty());
        }
    }

    @Nested
    @DisplayName("Robustesse : dernier état valide conservé (SDD, gestion des erreurs ; PR-07)")
    class Robustness {

        @Test
        @DisplayName("« Inverser » interrompu à mi-chemin : le motif est remis tel quel, rien n'entre dans l'historique")
        void inverserInterrompu() {
            drawSddPattern();
            String before = hex();
            boolean couldUndo = model.canUndo();
            int undoDepth = undoDepth();
            fakes.cellChangesBeforeFailure = 4;   // 4 cellules inversées, puis panne
            assertThrows(IllegalStateException.class, model::invert);
            assertEquals(before, hex(), "le motif à moitié inversé doit être annulé");
            assertEquals(couldUndo, model.canUndo());
            assertEquals(undoDepth, undoDepth(), "une action ratée ne s'empile pas");
        }

        @Test
        @DisplayName("« Effacer » en panne : le motif et l'indicateur « modifié » sont inchangés")
        void effacerEnPanne() throws Exception {
            drawSddPattern();
            model.save(Path.of("croix.ledproj"));
            String before = hex();
            fakes.clearFails = true;
            assertThrows(IllegalStateException.class, model::clear);
            assertEquals(before, hex());
            assertFalse(model.isDirty(), "rien n'a changé : toujours enregistré");
        }

        @Test
        @DisplayName("Une action ratée ne vide pas « Rétablir »")
        void retablirConserve() {
            model.startStroke(0, 0, Tool.ON);
            model.undo();
            assertTrue(model.canRedo());
            fakes.clearFails = true;
            assertThrows(IllegalStateException.class, model::clear);
            assertTrue(model.canRedo());
        }

        @Test
        @DisplayName("Le modèle reste utilisable après une panne")
        void utilisableApresPanne() {
            fakes.cellChangesBeforeFailure = 0;
            assertThrows(IllegalStateException.class, () -> model.startStroke(0, 0, Tool.ON));
            fakes.cellChangesBeforeFailure = Integer.MAX_VALUE;
            model.startStroke(0, 0, Tool.ON);
            assertTrue(model.isOn(0, 0));
        }

        @Test
        @DisplayName("Liste des récents en panne : l'enregistrement réussit quand même")
        void recentsEnPanneEnregistrement() {
            fakes.recentStorageFails = true;
            model.save(Path.of("a.ledproj"));
            assertFalse(model.isDirty());
            assertTrue(fakes.disk.containsKey(Path.of("a.ledproj")));
        }

        @Test
        @DisplayName("Liste des récents en panne : l'ouverture réussit quand même")
        void recentsEnPanneOuverture() {
            drawSddPattern();
            model.save(Path.of("a.ledproj"));
            model.newMatrix(8, 8);
            fakes.recentStorageFails = true;
            model.open(Path.of("a.ledproj"));
            assertEquals(3, model.rows());
        }

        private int undoDepth() {
            int n = 0;
            while (model.canUndo()) {
                model.undo();
                n++;
            }
            for (int i = 0; i < n; i++) {
                model.redo();
            }
            return n;
        }
    }

    @Nested
    @DisplayName("Fermer le document (retour à l'accueil)")
    class CloseDocument {
        @Test
        @DisplayName("Après fermeture : plus de motif, plus rien de « modifié », plus d'historique")
        void fermer() {
            drawSddPattern();
            model.closeDocument();
            assertFalse(model.hasPattern());
            assertFalse(model.isDirty(), "sinon « Enregistrer ? » serait reposé une 2e fois");
            assertFalse(model.canUndo());
            assertTrue(model.projectFile().isEmpty());
        }
    }

    @Nested
    @DisplayName("Choix du montage")
    class Montage {
        @Test
        @DisplayName("Changer de montage change les mémoires et prévient les vues, sans modifier le document")
        void changerDeMontage() {
            WorkspaceModel two = new WorkspaceModel(fakes.services(java.util.List.of(
                    new com.ledmatrix.domain.SingleEpromPanelAdapter(), new com.ledmatrix.domain.TwoEpromPanelAdapter())));
            two.newMatrix(3, 5);
            AtomicInteger calls = new AtomicInteger();
            two.addListener(calls::incrementAndGet);
            assertEquals(0, two.hardwareIndex());
            assertEquals("U7", HardwareTexts.names(two.hardware()));
            assertEquals(1, two.adapted().profile().memories().size());

            two.selectHardware(1);
            assertEquals(1, two.hardwareIndex());
            assertEquals("U4, U5", HardwareTexts.names(two.hardware()));
            assertEquals(2, two.adapted().profile().memories().size());
            assertEquals(1, calls.get());
            assertFalse(two.isDirty());

            two.selectHardware(1);   // même montage : rien à redessiner
            assertEquals(1, calls.get());
        }

        @Test
        @DisplayName("Un seul montage proposé : la liste n'en contient qu'un")
        void unSeulMontage() {
            assertEquals(1, model.hardwareChoices().size());
            assertEquals(0, model.hardwareIndex());
        }
    }

    @Nested
    @DisplayName("Animation")
    class Animation {
        @BeforeEach
        void huitSurHuit() {
            model.newMatrix(8, 8);
            model.startStroke(0, 0, Tool.ON);
        }

        @Test
        @DisplayName("Ajouter une image : copie de l'image affichée, placée après elle et affichée ; annulable")
        void ajouter() {
            model.addFrame();
            assertEquals(2, model.frameCount());
            assertEquals(1, model.frameIndex());
            assertTrue(model.isOn(0, 0), "copie de l'image 1");
            assertTrue(model.isAnimated());
            model.startStroke(7, 7, Tool.ON);          // ne modifie que l'image 2
            model.selectFrame(0);
            assertFalse(model.isOn(7, 7));
            model.selectFrame(1);
            assertTrue(model.isOn(7, 7));
            model.undo();                              // le trait
            model.undo();                              // l'ajout
            assertEquals(1, model.frameCount());
            assertFalse(model.isAnimated());
        }

        @Test
        @DisplayName("Supprimer et déplacer une image ; la dernière image ne se supprime pas")
        void supprimerDeplacer() {
            model.addFrame();
            model.startStroke(1, 1, Tool.ON);          // image 2 : (0,0) et (1,1)
            model.moveFrame(-1);                       // elle passe en tête
            assertEquals(0, model.frameIndex());
            assertTrue(model.frame(0).cellAt(1, 1).isOn());
            assertFalse(model.frame(1).cellAt(1, 1).isOn());
            model.removeFrame();
            assertEquals(1, model.frameCount());
            assertFalse(model.isOn(1, 1));
            model.removeFrame();
            assertEquals(1, model.frameCount());
        }

        @Test
        @DisplayName("Changer les dimensions s'applique à toutes les images")
        void dimensions() {
            model.addFrame();
            model.resize(16, 16);
            for (int i = 0; i < 2; i++) {
                assertEquals(16, model.frame(i).matrixConfiguration().columns(), "image " + (i + 1));
                assertTrue(model.frame(i).cellAt(0, 0).isOn());
            }
        }

        @Test
        @DisplayName("Export d'une animation de 2 images en automatique : 8 images (0,41 s) par étape, aucune image éteinte")
        void export() {
            model.resize(16, 16);
            model.addFrame();
            var out = model.adapted();
            assertEquals(2, out.steps());
            assertEquals(16, out.cycleImages());
            assertEquals(16, out.repetitions());
            model.setImagesPerStep(5);
            assertEquals(10, model.adapted().cycleImages());
            assertEquals(2, model.playbackSteps().size());
        }

        @Test
        @DisplayName("Horloge réglée par l'utilisateur : la vitesse suit, le document n'est pas modifié, retour au schéma possible")
        void horlogeReglee() {
            model.resize(16, 16);
            model.addFrame();
            boolean dirty = model.isDirty();
            var schematic = model.schematicClock().orElseThrow();
            model.useClock(model.hardwareIndex(), java.util.Optional.of(new com.ledmatrix.domain.HardwareClock(2_500, 16)));
            assertEquals(8, model.adapted().cycleImages());
            assertEquals(schematic, model.schematicClock().orElseThrow());
            model.useClock(model.hardwareIndex(), java.util.Optional.empty());
            assertEquals(256, model.adapted().cycleImages());
            model.useSchematicClock(model.hardwareIndex());
            assertEquals(16, model.adapted().cycleImages());
            assertEquals(dirty, model.isDirty());
        }

        @Test
        @DisplayName("Texte plus large que la matrice dans une animation : refus clair, document intact")
        void texteTropLarge() {
            model.addFrame();
            OperationException e = assertThrows(OperationException.class, () -> model.convertText("PHARMACIE"));
            assertEquals(ErrorCode.ANIMATION_FRAME_TOO_WIDE, e.error().code());
            assertEquals(2, model.frameCount());
            assertEquals(8, model.columns());
        }
    }
}
