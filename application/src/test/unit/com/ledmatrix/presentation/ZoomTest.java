package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Zoom de la grille (UXD § 6.2 : de 50 % à 400 % ; cellules d'au moins 24 px au zoom par défaut, A11Y-06). */
class ZoomTest {

    @Test
    @DisplayName("Par défaut : 100 %, cellules de 32 px (au moins 24 px exigés)")
    void parDefaut() {
        Zoom z = new Zoom();
        assertEquals(100, z.percent());
        assertEquals(32, z.cell());
    }

    @Test
    @DisplayName("Zoom avant jusqu'à 400 % (128 px), puis plus rien")
    void zoomAvant() {
        Zoom z = new Zoom();
        int guard = 0;
        while (z.in() && guard++ < 20) {
            // monte d'un cran
        }
        assertEquals(400, z.percent());
        assertEquals(128, z.cell());
    }

    @Test
    @DisplayName("Zoom arrière jusqu'à 50 % (16 px), puis plus rien")
    void zoomArriere() {
        Zoom z = new Zoom();
        int guard = 0;
        while (z.out() && guard++ < 20) {
            // descend d'un cran
        }
        assertEquals(50, z.percent());
        assertEquals(16, z.cell());
    }

    @Test
    @DisplayName("Crans : 50, 75, 100, 125, 150, 200, 300, 400 % ; Ctrl+0 revient à 100 %")
    void crans() {
        Zoom z = new Zoom();
        z.out();
        assertEquals(75, z.percent());
        z.in();
        z.in();
        assertEquals(125, z.percent());
        z.reset();
        assertEquals(100, z.percent());
    }
}
