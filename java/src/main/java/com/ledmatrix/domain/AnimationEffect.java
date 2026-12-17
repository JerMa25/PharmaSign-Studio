// PROPOSITION du membre 4 (16 déc. 2026), demandée par l'utilisatrice, à valider par l'équipe : le SDD
// (CON-06) et l'UXD placent l'animation hors du MVP.
package com.ledmatrix.domain;

/** Effet appliqué à n'importe quel motif (dessin, texte, bibliothèque). Calcul : {@link PatternAnimator}. */
public enum AnimationEffect {
    NONE(null, "Aucune", "Image fixe ; un motif plus large que le panneau défile"),

    SCROLL_LEFT(Family.SCROLL, "Vers la gauche", "Le motif traverse le panneau vers la gauche"),
    SCROLL_RIGHT(Family.SCROLL, "Vers la droite", "Le motif traverse le panneau vers la droite"),
    SCROLL_UP(Family.SCROLL, "Monter", "Le motif arrive par le bas, s'arrête, puis sort par le haut"),
    SCROLL_DOWN(Family.SCROLL, "Descendre", "Le motif arrive par le haut, s'arrête, puis sort par le bas"),
    PING_PONG(Family.SCROLL, "Va-et-vient", "Le motif va d'un côté à l'autre, puis revient"),

    WIPE(Family.APPEAR, "Balayer", "Le motif se découvre de gauche à droite, puis s'efface"),
    CURTAIN(Family.APPEAR, "Rideau", "Le motif s'ouvre depuis le milieu, puis se referme"),
    FILL(Family.APPEAR, "Remplir", "Le motif se remplit de bas en haut, puis se vide"),
    BLINDS(Family.APPEAR, "Stores", "Le motif apparaît par bandes, comme des stores"),
    GROW(Family.APPEAR, "Grandir", "Le motif grandit depuis le centre, puis rétrécit"),
    SPIRAL(Family.APPEAR, "Spirale", "Le motif se dessine en spirale depuis le centre"),
    RAIN(Family.APPEAR, "Pluie", "Les colonnes du motif tombent l'une après l'autre"),
    SPARKLE(Family.APPEAR, "Scintiller", "Les LED du motif s'allument en désordre, puis s'éteignent"),
    TYPE(Family.APPEAR, "Lettre par lettre", "Les lettres s'écrivent l'une après l'autre"),

    TURN(Family.MOVE, "Enseigne", "Le motif pivote sur lui-même, comme une enseigne"),
    WHEEL(Family.MOVE, "Roue", "Le motif fait un tour complet, comme une roue"),
    SWING(Family.MOVE, "Balancer", "Le motif penche à gauche puis à droite"),
    BEAT(Family.MOVE, "Battre", "Deux battements rapprochés, puis une pause"),
    BOUNCE(Family.MOVE, "Rebondir", "Le motif tombe, rebondit, puis repart"),
    WAVE(Family.MOVE, "Vague", "Le motif ondule de haut en bas"),

    BLINK(Family.LIGHT, "Clignoter", "Le motif s'allume et s'éteint"),
    NEGATIVE(Family.LIGHT, "Négatif", "Le motif alterne avec son inverse"),
    RIPPLE(Family.LIGHT, "Ondes", "Des ondes partent du centre du motif"),
    SHINE(Family.LIGHT, "Reflet", "Un reflet traverse le motif en diagonale"),
    RADAR(Family.LIGHT, "Radar", "Un rayon tourne autour du centre"),
    FRAME(Family.LIGHT, "Cadre", "Des points lumineux tournent autour du motif"),
    STARS(Family.LIGHT, "Étoiles", "Des étoiles s'allument autour du motif");

    /** Familles, pour ranger les effets à l'écran. */
    public enum Family {
        SCROLL("Défiler"), APPEAR("Apparaître"), MOVE("Bouger"), LIGHT("Lumière");

        private final String label;

        Family(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private final Family family;
    private final String label;
    private final String description;

    AnimationEffect(Family family, String label, String description) {
        this.family = family;
        this.label = label;
        this.description = description;
    }

    /** Null pour NONE. */
    public Family family() {
        return family;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }
}
