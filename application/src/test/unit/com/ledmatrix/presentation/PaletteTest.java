package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.regex.Pattern;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Couleurs du document UX (§ 5.1 et 5.2) : seuils WCAG 2.2 tenus dans les deux thèmes et pour les
 * quatre teintes de LED de Proteus. Calcul du contraste vérifié sur des valeurs connues.
 */
class PaletteTest {

    private static void atLeast(double minimum, Color a, Color b, String what) {
        double ratio = Palette.contrast(a, b);
        assertTrue(ratio >= minimum, what + " : " + String.format("%.2f", ratio) + ":1 < " + minimum + ":1");
    }

    @Test
    @DisplayName("Contraste WCAG : noir sur blanc 21:1, blanc sur blanc 1:1, #767676 sur blanc 4,54:1")
    void calculDuContraste() {
        assertEquals(21.0, Palette.contrast(Color.BLACK, Color.WHITE), 1e-9);
        assertEquals(1.0, Palette.contrast(Color.WHITE, Color.WHITE), 1e-9);
        assertEquals(4.54, Palette.contrast(Color.web("#767676"), Color.WHITE), 0.005);
    }

    @ParameterizedTest(name = "thème sombre = {0}")
    @ValueSource(booleans = {false, true})
    @DisplayName("Grille de dessin : seuils 1.4.3 (texte 4,5:1) et 1.4.11 (graphique 3:1) dans les deux thèmes")
    void grille(boolean dark) {
        Palette p = Palette.of(dark, LedTint.GREEN);
        atLeast(3, p.cellOn(), p.cellOff(), "case allumée / case éteinte");
        atLeast(3, p.cellBorder(), p.cellOff(), "contour / case éteinte");
        atLeast(4.5, p.cellOnText(), p.cellOn(), "« 1 » / case allumée");
        atLeast(4.5, p.headerText(), p.gridBackground(), "numéros / fond de la grille");
        // Anneau à deux tons (UXD § 5.1) : sur toute case, allumée ou éteinte, l'un des deux tons tient 3:1.
        for (Color cell : new Color[] {p.cellOn(), p.cellOff()}) {
            double best = Math.max(Palette.contrast(p.focusOuter(), cell), Palette.contrast(p.focusInner(), cell));
            assertTrue(best >= 3, "anneau de focus sur " + cell + " : " + String.format("%.2f", best) + ":1");
        }
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(LedTint.class)
    @DisplayName("Aperçu LED : allumée / éteinte au moins 3:1, allumée / fond au moins 4,5:1 (UXD D-20)")
    void teintes(LedTint tint) {
        for (boolean dark : new boolean[] {false, true}) {
            Palette p = Palette.of(dark, tint);
            atLeast(3, p.ledOn(), p.ledOff(), tint + " allumée / éteinte");
            atLeast(4.5, p.ledOn(), p.previewBackground(), tint + " allumée / fond de l'aperçu");
        }
    }

    @Test
    @DisplayName("Vert par défaut, valeurs de Proteus (MATRIX-8X8-GREEN) reprises telles quelles")
    void vertParDefaut() {
        assertEquals(Color.web("#18F400"), LedTint.GREEN.on());
        assertEquals(Color.web("#0E5B00"), LedTint.GREEN.off());
        assertEquals("MATRIX-8X8-GREEN", LedTint.GREEN.proteusDevice());
    }

    @Test
    @DisplayName("Préférence relue : nom connu accepté (casse indifférente), valeur inconnue ignorée")
    void relectureDeLaTeinte() {
        assertEquals(Optional.of(LedTint.BLUE), LedTint.parse(" blue "));
        assertEquals(Optional.empty(), LedTint.parse("violet"));
        assertEquals(Optional.empty(), LedTint.parse(null));
    }

    @Test
    @DisplayName("Préférence enregistrée par une version précédente (VERT, ROUGE, BLEU) : toujours relue")
    void anciensNomsDeTeinte() {
        assertEquals(Optional.of(LedTint.GREEN), LedTint.parse("VERT"));
        assertEquals(Optional.of(LedTint.RED), LedTint.parse("ROUGE"));
        assertEquals(Optional.of(LedTint.ORANGE), LedTint.parse("ORANGE"));
        assertEquals(Optional.of(LedTint.BLUE), LedTint.parse("bleu"));
    }

    @Test
    @DisplayName("theme.css et Palette donnent les mêmes valeurs aux jetons dessinés sur les Canvas")
    void feuilleDeStyleAlignee() throws IOException {
        String css;
        try (InputStream in = PaletteTest.class.getResourceAsStream("theme.css")) {
            css = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        int media = css.indexOf("@media (prefers-color-scheme: dark)");
        assertTrue(media > 0, "bloc sombre absent de theme.css");
        String light = css.substring(0, media), dark = css.substring(media);
        for (boolean isDark : new boolean[] {false, true}) {
            Palette p = Palette.of(isDark, LedTint.GREEN);
            String block = isDark ? dark : light;
            assertEquals(p.cellOn(), token(block, "primaire"), "primaire");
            assertEquals(p.cellOnText(), token(block, "texte-sur-primaire"), "texte-sur-primaire");
            assertEquals(p.cellOff(), token(block, "fond"), "fond");
            assertEquals(p.gridBackground(), token(block, "fond-panneau"), "fond-panneau");
            assertEquals(p.cellBorder(), token(block, "bordure"), "bordure");
            assertEquals(p.headerText(), token(block, "texte-secondaire"), "texte-secondaire");
        }
        assertEquals(Palette.of(false, LedTint.GREEN).previewBackground(), token(light, "apercu-fond"), "apercu-fond");
    }

    private static Color token(String css, String name) {
        var m = Pattern.compile("-couleur-" + Pattern.quote(name) + ":\\s*(#[0-9A-Fa-f]{6})").matcher(css);
        assertTrue(m.find(), "jeton absent : " + name);
        return Color.web(m.group(1));
    }
}
