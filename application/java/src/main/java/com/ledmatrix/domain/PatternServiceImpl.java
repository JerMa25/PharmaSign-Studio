// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
package com.ledmatrix.domain;

import java.util.Objects;
import java.util.UUID;

/** Création et édition des motifs (C05). Le motif est modifié sur place puis renvoyé. */
public final class PatternServiceImpl implements PatternService {

    /** Nom par défaut d'un nouveau motif : « Sans titre », comme dans les maquettes de Tasse (proposition). */
    public static final String DEFAULT_NAME = "Sans titre";

    @Override
    public Pattern createEmpty(MatrixConfiguration config) {
        return new Pattern(UUID.randomUUID(), DEFAULT_NAME, PatternOrigin.GRAPHICAL, Objects.requireNonNull(config), null);
    }

    @Override
    public Pattern setCellState(Pattern pattern, int row, int column, CellState state) {
        pattern.setCellState(row, column, state);
        return pattern;
    }

    @Override
    public Pattern clear(Pattern pattern) {
        pattern.clear();
        return pattern;
    }
}
