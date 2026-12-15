package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Géométrie de la grille affichée dans une zone visible (UXD tableau 21 : « le Canvas a la taille
 * de la zone visible, jamais celle de la grille ; seules les cellules visibles sont redessinées »).
 * Grille de 64 × 256 cellules de 32 px, en-têtes de 28 px, zone visible de 628 × 428 px.
 */
class GridGeometryTest {

    private final GridGeometry big = new GridGeometry(64, 256, 32, 28);

    @Test
    @DisplayName("Défilement maximal = taille des cellules − place disponible (sans les en-têtes)")
    void defilementMax() {
        assertEquals(256 * 32 - 600, big.maxScrollX(628));
        assertEquals(64 * 32 - 400, big.maxScrollY(428));
        assertEquals(0, new GridGeometry(8, 8, 32, 28).maxScrollX(628), "petite grille : pas de défilement");
    }

    @Test
    @DisplayName("Sans défilement : colonnes 0 à 18 visibles (600 px / 32 px, la 19e en partie)")
    void colonnesVisiblesAuDebut() {
        assertEquals(0, big.firstVisibleColumn(0));
        assertEquals(18, big.lastVisibleColumn(0, 628));
    }

    @Test
    @DisplayName("Seules les cellules visibles sont dessinées : environ 19 × 13 et non 64 × 256")
    void peuDeCellules() {
        int cols = big.lastVisibleColumn(0, 628) - big.firstVisibleColumn(0) + 1;
        int rows = big.lastVisibleRow(0, 428) - big.firstVisibleRow(0) + 1;
        assertEquals(19 * 13, cols * rows);
    }

    @Test
    @DisplayName("Après défilement de 100 px : la 1re colonne visible est la n° 3 (100 / 32)")
    void colonnesApresDefilement() {
        assertEquals(3, big.firstVisibleColumn(100));
        assertEquals(21, big.lastVisibleColumn(100, 628));
    }

    @Test
    @DisplayName("Au bout de la grille, la dernière colonne visible est la 255")
    void finDeGrille() {
        assertEquals(255, big.lastVisibleColumn(big.maxScrollX(628), 628));
    }

    @Test
    @DisplayName("Case sous la souris : tient compte des en-têtes et du défilement")
    void caseSousLaSouris() {
        assertArrayEquals(new int[] {0, 0}, big.locate(28, 28, 0, 0));
        assertArrayEquals(new int[] {2, 3}, big.locate(28 + 3 * 32 + 5, 28 + 2 * 32 + 5, 0, 0));
        assertArrayEquals(new int[] {2, 6}, big.locate(28 + 3 * 32 + 5, 28 + 2 * 32 + 5, 96, 0), "décalé de 3 colonnes");
    }

    @Test
    @DisplayName("Clic sur les en-têtes ou hors de la grille : aucune case")
    void horsGrille() {
        assertNull(big.locate(10, 100, 0, 0), "en-tête des lignes");
        assertNull(big.locate(100, 10, 0, 0), "en-tête des colonnes");
        GridGeometry small = new GridGeometry(8, 8, 32, 28);
        assertNull(small.locate(28 + 8 * 32 + 1, 40, 0, 0), "à droite de la dernière colonne");
    }

    @Test
    @DisplayName("Le curseur clavier qui sort de la zone visible la fait défiler juste ce qu'il faut")
    void suivreLeCurseur() {
        assertEquals(0, big.scrollToShowColumn(5, 0, 628), "déjà visible : rien ne bouge");
        assertEquals(20 * 32 - 600, big.scrollToShowColumn(19, 0, 628), "à droite : la colonne 19 devient la dernière visible");
        assertEquals(2 * 32, big.scrollToShowColumn(2, 300, 628), "à gauche : la colonne 2 devient la première");
        assertEquals(64 * 32 - 400, big.scrollToShowRow(63, 0, 428));
    }

    @Test
    @DisplayName("Changer de zoom garde le centre de la vue au même endroit de la grille")
    void zoomCentre() {
        // centre de la vue (300 px de cellules) en x = 1000 + 300 = 1300 px, soit la colonne 40,6 ;
        // à 64 px par cellule, la même colonne est à 2600 px : défilement 2600 − 300 = 2300.
        assertEquals(2300, GridGeometry.scrollAfterZoom(1000, 600, 32, 64), 0.001);
        assertEquals(0, GridGeometry.scrollAfterZoom(0, 600, 32, 16), 0.001, "jamais négatif");
    }
}
