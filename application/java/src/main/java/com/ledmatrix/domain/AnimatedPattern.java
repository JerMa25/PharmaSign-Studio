// PROPOSITION du membre 4 (17 déc. 2026), à valider par l'équipe : absent du SDD (F-1 prévoit un seul motif).
package com.ledmatrix.domain;

import java.util.Objects;

/** Un motif et l'effet qui l'anime : ce que le projet garde pour chaque animation. */
public record AnimatedPattern(Pattern pattern, AnimationEffect effect) {

    public AnimatedPattern {
        Objects.requireNonNull(pattern);
        Objects.requireNonNull(effect);
    }
}
