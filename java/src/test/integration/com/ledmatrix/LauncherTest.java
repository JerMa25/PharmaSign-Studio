package com.ledmatrix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.TextInput;
import com.ledmatrix.presentation.ApplicationServices;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Test de livraison : l'assemblage RÉEL de l'application trouve toutes ses ressources internes
 * (police, bibliothèque, messages). Un fichier oublié à l'empaquetage casse ce test, pas l'utilisateur.
 */
class LauncherTest {

    @Test
    @DisplayName("Tous les composants réels s'assemblent ; police, bibliothèque et moteur répondent")
    void assemblageReel() {
        ApplicationServices app = Launcher.assemble();
        assertEquals("Pharmacie", app.browseLibrary().findCategories().getFirst().name(), "bibliothèque");
        var pattern = app.convertText().execute(new TextInput("OK"), new MatrixConfiguration(8, 11));
        assertEquals(8, app.generateBinary().execute(pattern).payload().length / 2, "police + moteur");
        assertFalse(com.ledmatrix.application.validation.ErrorMessages.french().unexpected().isBlank(), "messages");
    }
}
