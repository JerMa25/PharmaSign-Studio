// PROPOSITION du membre 4 (16 déc. 2026), à valider par l'équipe (voir AnimationEffect).
package com.ledmatrix.domain;

import java.util.Arrays;
import java.util.List;

/**
 * Partage les écrans lus par un montage entre plusieurs animations jouées l'une après l'autre. Rien ici n'est
 * propre à un circuit : seul compte le nombre d'écrans de son profil.
 */
public final class ScreenSharing {

    /**
     * Le moins qu'une animation puisse recevoir. Sur l'EPROM U7 : 0,67 s ; un effet qui clignote deux fois
     * respecte ainsi la limite de 3 fois par seconde (UXD, section 11).
     */
    public static final int MIN_SCREENS = 42;

    private ScreenSharing() {
    }

    /** Nombre d'animations possibles dans un fichier : 3 pour 128 écrans, 6 pour 256. */
    public static int maxAnimations(int screens) {
        return Math.max(1, screens / MIN_SCREENS);
    }

    /**
     * Écrans de chaque animation, dans l'ordre ; leur somme vaut {@code screens}.
     *
     * @param wanted écrans souhaités : largeur + panneau pour un texte qui défile, 0 si peu importe. Ils sont
     *               servis d'abord, pour que les textes restent lisibles ; le reste est partagé également.
     */
    public static int[] share(int screens, List<Integer> wanted) {
        if (wanted.isEmpty() || wanted.size() > maxAnimations(screens)) {
            throw new IllegalArgumentException("il faut de 1 à " + maxAnimations(screens) + " animations");
        }
        int[] given = new int[wanted.size()];
        Arrays.fill(given, Math.min(screens, MIN_SCREENS));
        int left = screens - Arrays.stream(given).sum();
        boolean served = true;
        while (served) {
            served = false;
            for (int i = 0; i < given.length && left > 0; i++) {
                if (given[i] < wanted.get(i)) {
                    given[i]++;
                    left--;
                    served = true;
                }
            }
        }
        for (int i = 0; left > 0; i++, left--) {
            given[i % given.length]++;
        }
        return given;
    }
}
