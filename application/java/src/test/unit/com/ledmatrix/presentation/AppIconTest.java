package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javax.imageio.ImageIO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AppIconTest {

    @Test
    @DisplayName("L'icône existe dans toutes les tailles annoncées ; centre vert")
    void toutesLesTailles() throws Exception {
        for (int size : LedMatrixApp.ICON_SIZES) {
            var file = LedMatrixApp.class.getResource("icons/icone-" + size + ".png");
            assertNotNull(file, size + " px");
            var image = ImageIO.read(file);
            assertEquals(size, image.getWidth());
            assertEquals(size, image.getHeight());
            var center = new java.awt.Color(image.getRGB(size / 2, size / 2));
            assertTrue(center.getGreen() > 200 && center.getRed() < 60 && center.getBlue() < 60, size + " px : " + center);
        }
    }
}
