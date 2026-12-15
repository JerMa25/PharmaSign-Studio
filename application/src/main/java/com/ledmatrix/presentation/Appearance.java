package com.ledmatrix.presentation;

import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;

/**
 * Palette en cours pour les Canvas (grille, aperçu, vignettes) : thème du système et teinte des LED
 * choisie. Les vues dessinées s'abonnent à {@link #paletteProperty()} et se redessinent quand elle
 * change. À utiliser depuis le fil de l'interface seulement.
 */
final class Appearance {

    private static final ReadOnlyObjectWrapper<Palette> PALETTE =
            new ReadOnlyObjectWrapper<>(Palette.of(false, LedTint.GREEN));

    private Appearance() {
    }

    static Palette palette() {
        return PALETTE.get();
    }

    static ReadOnlyObjectProperty<Palette> paletteProperty() {
        return PALETTE.getReadOnlyProperty();
    }

    /** Le système passe en thème clair ou sombre. */
    static void dark(boolean dark) {
        if (dark != palette().dark()) {
            PALETTE.set(Palette.of(dark, palette().tint()));
        }
    }

    /** L'utilisateur choisit une autre teinte de LED. */
    static void tint(LedTint tint) {
        if (tint != palette().tint()) {
            PALETTE.set(Palette.of(palette().dark(), tint));
        }
    }
}
