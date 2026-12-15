// Domaine écrit par le membre 4 (15 déc. 2026), conforme au SDD Draft 0.1.
package com.ledmatrix.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MatrixConfigurationServiceImplTest {

    // Bornes provisoires R-03 (1 à 64 lignes, 1 à 256 colonnes), passées par le constructeur.
    private final MatrixConfigurationService service = new MatrixConfigurationServiceImpl(64, 256);

    @Test
    @DisplayName("Bornes acceptées : 1 × 1 et 64 × 256")
    void bornesAcceptees() {
        assertTrue(service.isSupported(1, 1));
        assertTrue(service.isSupported(64, 256));
        assertEquals(new MatrixConfiguration(8, 16), service.configure(8, 16));
    }

    @Test
    @DisplayName("Hors bornes : 0, 65 lignes, 257 colonnes, négatif")
    void horsBornes() {
        assertFalse(service.isSupported(0, 8));
        assertFalse(service.isSupported(65, 8));
        assertFalse(service.isSupported(8, 257));
        assertFalse(service.isSupported(-1, 8));
        assertThrows(IllegalArgumentException.class, () -> service.configure(65, 8));
    }

    @Test
    @DisplayName("Des bornes absurdes sont refusées à la construction")
    void bornesAbsurdes() {
        assertThrows(IllegalArgumentException.class, () -> new MatrixConfigurationServiceImpl(0, 256));
    }
}
