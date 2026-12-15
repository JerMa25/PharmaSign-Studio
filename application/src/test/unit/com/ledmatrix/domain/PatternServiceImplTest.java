// Domaine écrit par le membre 4 (15 déc. 2026), conforme au SDD Draft 0.1.
package com.ledmatrix.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PatternServiceImplTest {

    private final PatternService service = new PatternServiceImpl();
    private final MatrixConfiguration config = new MatrixConfiguration(3, 5);

    @Test
    @DisplayName("Motif vide : bonnes dimensions, toutes les cellules éteintes, origine GRAPHICAL")
    void motifVide() {
        Pattern p = service.createEmpty(config);
        assertEquals(config, p.matrixConfiguration());
        assertEquals(PatternOrigin.GRAPHICAL, p.origin());
        assertFalse(p.name().isBlank());
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 5; c++) {
                assertFalse(p.cellAt(r, c).isOn());
            }
        }
    }

    @Test
    @DisplayName("Deux motifs vides ont des identifiants différents")
    void identifiantsUniques() {
        assertNotEquals(service.createEmpty(config).id(), service.createEmpty(config).id());
    }

    @Test
    @DisplayName("Allumer puis éteindre une cellule")
    void changerUneCellule() {
        Pattern p = service.createEmpty(config);
        assertSame(p, service.setCellState(p, 2, 4, CellState.ON));
        assertTrue(p.cellAt(2, 4).isOn());
        service.setCellState(p, 2, 4, CellState.OFF);
        assertFalse(p.cellAt(2, 4).isOn());
    }

    @Test
    @DisplayName("Cellule hors de la grille → refus")
    void horsGrille() {
        Pattern p = service.createEmpty(config);
        assertThrows(IndexOutOfBoundsException.class, () -> service.setCellState(p, 3, 0, CellState.ON));
    }

    @Test
    @DisplayName("Effacer éteint toutes les cellules")
    void effacer() {
        Pattern p = service.createEmpty(config);
        service.setCellState(p, 0, 0, CellState.ON);
        service.setCellState(p, 1, 3, CellState.ON);
        service.clear(p);
        assertFalse(p.cellAt(0, 0).isOn());
        assertFalse(p.cellAt(1, 3).isOn());
    }
}
