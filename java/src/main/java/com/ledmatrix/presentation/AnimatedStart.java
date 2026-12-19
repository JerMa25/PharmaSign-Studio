package com.ledmatrix.presentation;

import com.ledmatrix.domain.AnimationEffect;
import java.util.List;

/**
 * Point de départ animé de la bibliothèque : un motif de pharmacie OU un texte, et un effet. Une fois chargé,
 * c'est un motif ordinaire : on peut le modifier et changer d'effet.
 *
 * @param patternId motif de la bibliothèque, ou null si {@code text} est donné
 */
record AnimatedStart(String name, String patternId, String text, AnimationEffect effect) {

    static final List<AnimatedStart> PHARMACY = List.of(
            motif("Croix qui grandit", "croix", AnimationEffect.GROW),
            motif("Croix qui tourne", "croix", AnimationEffect.TURN),
            motif("Croix qui se remplit", "croix", AnimationEffect.FILL),
            motif("Croix qui roule", "croix", AnimationEffect.WHEEL),
            motif("Croix à reflet", "croix", AnimationEffect.SHINE),
            motif("Croix en spirale", "croix", AnimationEffect.SPIRAL),
            motif("Croix en ondes", "croix", AnimationEffect.RIPPLE),
            motif("Croix scintillante", "croix-double", AnimationEffect.SPARKLE),
            motif("Serpent qui monte à la coupe", "hygie", AnimationEffect.FILL),
            motif("Coupe d'Hygie à reflet", "hygie", AnimationEffect.SHINE),
            motif("Bâton d'Esculape qui tourne", "esculape", AnimationEffect.TURN),
            motif("Caducée en ondes", "caducee", AnimationEffect.RIPPLE),
            text("PHARMACIE", AnimationEffect.FRAME),
            text("OUVERT", AnimationEffect.WAVE),
            text("DE GARDE", AnimationEffect.SCROLL_LEFT),
            text("BONNE SANTÉ", AnimationEffect.TYPE),
            motif("24 / 24", "24-24", AnimationEffect.NEGATIVE),
            motif("Pharmacie de garde", "garde", AnimationEffect.STARS),
            motif("Cœur qui bat", "coeur", AnimationEffect.BEAT),
            motif("Pouls", "pouls", AnimationEffect.WIPE),
            motif("Flacon qui se remplit", "flacon", AnimationEffect.FILL),
            motif("Goutte qui rebondit", "goutte", AnimationEffect.BOUNCE),
            motif("Gélule qui se balance", "gelule", AnimationEffect.SWING));

    /** Enseigne plus large que le panneau : elle défile dès qu'on la choisit. */
    static AnimatedStart banner(String name, String libraryId) {
        return new AnimatedStart(name, libraryId, null, AnimationEffect.SCROLL_LEFT);
    }

    private static AnimatedStart motif(String name, String id, AnimationEffect effect) {
        return new AnimatedStart(name, "pharmacie/" + id, null, effect);
    }

    private static AnimatedStart text(String text, AnimationEffect effect) {
        return new AnimatedStart(text, null, text, effect);
    }
}
