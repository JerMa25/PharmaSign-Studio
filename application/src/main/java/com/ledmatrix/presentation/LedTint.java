package com.ledmatrix.presentation;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javafx.scene.paint.Color;

/**
 * Teinte des LED de l'aperçu (UXD § 5.2, décision D-20) : celle des matrices de Proteus 8.13
 * (MATRIX-8X8-GREEN, -RED, -ORANGE, -BLUE). Les valeurs viennent des symboles LEDMATRIX_* de la
 * bibliothèque DISPLAY.LIB ; quand une LED allumée et une LED éteinte de Proteus ne se distinguent pas
 * à 3:1 (rouge, orange, bleu), seule l'intensité est corrigée, la teinte reste celle de Proteus.
 *
 * <p>Préférence d'affichage seulement : la teinte ne change aucun octet, ni du projet ni des fichiers
 * exportés (une LED est allumée ou éteinte, sa couleur est celle du composant monté).</p>
 */
enum LedTint {

    /** Par défaut : le montage de l'équipe utilise MATRIX-8X8-GREEN (valeurs de Proteus telles quelles). */
    GREEN("MATRIX-8X8-GREEN", "#18F400", "#0E5B00"),
    RED("MATRIX-8X8-RED", "#FF2B2B", "#7A0601"),
    ORANGE("MATRIX-8X8-ORANGE", "#FEAC01", "#965802"),
    BLUE("MATRIX-8X8-BLUE", "#7070FF", "#09018B");

    private final String proteusDevice;
    private final Color on;
    private final Color off;

    LedTint(String proteusDevice, String on, String off) {
        this.proteusDevice = proteusDevice;
        this.on = Color.web(on);
        this.off = Color.web(off);
    }

    /** Libellé du menu Affichage (clé tint.GREEN, tint.RED…). */
    String label() {
        return Texts.get("tint." + name());
    }

    /** Composant de Proteus dont la teinte est reprise. */
    String proteusDevice() {
        return proteusDevice;
    }

    /** LED allumée. */
    Color on() {
        return on;
    }

    /** LED éteinte. */
    Color off() {
        return off;
    }

    /** Noms des premières versions, encore lus pour garder la préférence déjà enregistrée. */
    private static final Map<String, LedTint> FORMER_NAMES = Map.of("VERT", GREEN, "ROUGE", RED, "BLEU", BLUE);

    /** Relit une préférence enregistrée ; vide si la valeur est inconnue. */
    static Optional<LedTint> parse(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String key = name.strip().toUpperCase(Locale.ROOT);
        if (FORMER_NAMES.containsKey(key)) {
            return Optional.of(FORMER_NAMES.get(key));
        }
        try {
            return Optional.of(valueOf(key));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
