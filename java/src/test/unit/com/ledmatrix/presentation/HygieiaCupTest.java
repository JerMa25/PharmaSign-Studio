package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Décor de l'accueil : le serpent s'enroule autour de la coupe, sans sortir de l'enseigne en croix. */
class HygieiaCupTest {

    private static final int SIDE = 48;
    private final HygieiaCup cup = new HygieiaCup(SIDE);

    /** LED à pleine lumière : le serpent (la coupe est plus sombre). */
    private int snake(double progress) {
        int n = 0;
        for (int i = 0; i < SIDE * SIDE; i++) {
            n += cup.level(i / SIDE, i % SIDE, progress) > 0.99 ? 1 : 0;
        }
        return n;
    }

    @Test
    @DisplayName("Au départ, la coupe seule ; puis le serpent avance sans reculer, et reste entier")
    void serpent() {
        assertEquals(0, snake(0));
        assertTrue(cup.level(22, 23, 0) > 0, "la coupe est visible");
        int before = 0;
        for (double p = 0.1; p <= 1.001; p += 0.1) {
            assertTrue(snake(p) > before, "avancée " + p);
            before = snake(p);
        }
        assertEquals(snake(1), snake(2));
    }

    @Test
    @DisplayName("Le dessin tient dans la croix : rien dans les quatre coins")
    void dansLaCroix() {
        for (int i = 0; i < SIDE * SIDE; i++) {
            int r = i / SIDE, c = i % SIDE;
            if (r / 16 != 1 && c / 16 != 1) {
                assertEquals(0, cup.level(r, c, 1), r + ", " + c);
            }
        }
    }
}
