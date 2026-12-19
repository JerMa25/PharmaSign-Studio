package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.presentation.WorkspaceModel.Anchor;
import com.ledmatrix.presentation.WorkspaceModel.Placement;
import com.ledmatrix.presentation.WorkspaceModel.Tool;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Fonctions ajoutées pour les maquettes du 16 déc. 2026 : ancrage, taille double, aperçus. */
class TasseScreensModelTest {

    private final TestServices services = new TestServices();
    private final WorkspaceModel model = new WorkspaceModel(services.services());

    @Test
    @DisplayName("SCR-09, ancrage au centre : le motif est décalé de la moitié de la différence, annulable")
    void agrandirAuCentre() {
        model.newMatrix(2, 2);
        model.startStroke(0, 0, Tool.ON);
        model.resize(6, 4, Anchor.CENTER);
        assertTrue(model.isOn(2, 1));
        assertEquals(1, model.litCount());
        model.undo();
        assertTrue(model.isOn(0, 0));
        assertEquals(2, model.rows());
    }

    @Test
    @DisplayName("SCR-09 : les LED perdues annoncées sont exactement celles que le changement retire")
    void pertesAnnoncees() {
        for (Anchor anchor : Anchor.values()) {
            for (int[] size : new int[][] {{6, 8}, {5, 3}, {8, 5}, {1, 1}, {9, 2}}) {
                model.newMatrix(8, 8);
                for (int i = 0; i < 8; i++) {
                    model.startStroke(i, i, Tool.ON);
                    model.startStroke(0, i, Tool.ON);
                }
                int before = model.litCount(), lost = model.ledsLostByResize(size[0], size[1], anchor);
                model.resize(size[0], size[1], anchor);
                assertEquals(before - lost, model.litCount(), anchor + " " + size[0] + " × " + size[1]);
            }
        }
    }

    @Test
    @DisplayName("Taille double : 14 lignes centrées sur 16, chaque LED en 2 × 2 (TC-14)")
    void texteDouble() {
        model.newMatrix(16, 32);
        model.convertText("OK");
        int normal = model.litCount();
        boolean corner = model.isOn(4, 1);   // haut du « O », 7 lignes centrées sur 16
        model.convertTextDoubled("OK");
        assertEquals(4 * normal, model.litCount());
        assertEquals(32, model.columns());
        assertTrue(corner);
        assertTrue(model.isOn(1, 2) && model.isOn(1, 3) && model.isOn(2, 2) && model.isOn(2, 3));
        for (int c = 0; c < 32; c++) {
            assertFalse(model.isOn(0, c) || model.isOn(15, c), "une ligne libre en haut et en bas");
        }
    }

    @Test
    @DisplayName("Taille double plus large que la matrice : bande ; la matrice ne change pas")
    void texteDoubleBande() {
        model.newMatrix(16, 16);
        model.convertTextDoubled("OK");
        assertEquals(22, model.columns());
        assertEquals(16, model.matrix().columns());
        assertTrue(model.isBand());
    }

    @Test
    @DisplayName("Taille double refusée sous 16 lignes (MSG-13) et au-delà de 21 caractères (MSG-14) ; motif intact")
    void texteDoubleRefuse() {
        model.newMatrix(15, 8);
        assertFalse(model.canDoubleText());
        assertEquals(ErrorCode.MATRIX_TOO_SHORT,
                assertThrows(OperationException.class, () -> model.convertTextDoubled("A")).error().code());
        model.newMatrix(16, 8);
        model.convertTextDoubled("A".repeat(21));
        assertEquals(250, model.columns());
        assertEquals(ErrorCode.TEXT_TOO_WIDE,
                assertThrows(OperationException.class, () -> model.convertTextDoubled("A".repeat(22))).error().code());
        assertEquals(250, model.columns());
    }

    @Test
    @DisplayName("Compteur : 42 caractères en taille normale, 21 en double (UXD § 6.6)")
    void limites() {
        assertEquals(42, model.maxCharacters(false));
        assertEquals(21, model.maxCharacters(true));
    }

    @Test
    @DisplayName("SCR-08 : l'aperçu montre le résultat sans modifier le document")
    void apercuAdaptation() {
        model.newMatrix(4, 4);
        var small = model.libraryPattern("test/petit");
        var preview = model.previewPlacement(small, Placement.CENTER);
        assertTrue(preview.cellAt(1, 1).isOn() && preview.cellAt(2, 2).isOn());
        assertFalse(preview.cellAt(0, 0).isOn());
        assertEquals(0, model.litCount());
        assertFalse(model.isDirty());
    }

    @Test
    @DisplayName("SCR-01 : vignette d'un projet récent ; fichier absent → pas de vignette, pas d'erreur")
    void vignetteRecente() {
        Path file = Path.of("croix.ledproj");
        model.newMatrix(2, 2);
        model.startStroke(1, 0, Tool.ON);
        model.save(file);
        assertTrue(model.recentPattern(file).orElseThrow().cellAt(1, 0).isOn());
        assertTrue(model.recentPattern(Path.of("absent.ledproj")).isEmpty());
    }
}
