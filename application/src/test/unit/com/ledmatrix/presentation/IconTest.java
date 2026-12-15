package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** L'icône existe à chaque taille chargée par LedMatrixApp, et chaque fichier a la taille de son nom. */
class IconTest {

    @ParameterizedTest(name = "{0} px")
    @ValueSource(ints = {16, 24, 32, 48, 64, 128, 256, 512})
    @DisplayName("Icône présente et carrée, à la taille annoncée")
    void taille(int size) throws IOException {
        try (InputStream in = IconTest.class.getResourceAsStream("icone/icone-" + size + ".png")) {
            assertNotNull(in, "icone-" + size + ".png absente");
            BufferedImage image = ImageIO.read(in);
            assertEquals(size, image.getWidth());
            assertEquals(size, image.getHeight());
        }
    }
}
