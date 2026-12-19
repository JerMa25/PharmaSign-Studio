package com.ledmatrix.application.usecase;

import com.ledmatrix.domain.CellState;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternService;
import java.util.Objects;

/**
 * OS-02 (SDD) : créer un motif vide et modifier ses cellules (FR-07 à FR-10).
 * Signatures F-2 : create(config), changeCellState(pattern, row, column, state), clear(pattern).
 * Les règles du motif sont dans PatternService (domaine) ; ce cas vérifie seulement
 * que la demande a un sens avant de déléguer.
 */
public final class CreateOrEditPatternUseCase {

    private final PatternService service;

    public CreateOrEditPatternUseCase(PatternService service) {
        this.service = Objects.requireNonNull(service);
    }

    public Pattern create(MatrixConfiguration config) {
        Objects.requireNonNull(config, "config");
        return service.createEmpty(config);
    }

    /** Une cellule hors de la grille est une erreur du programme (l'interface ne clique que dans la grille). */
    public Pattern changeCellState(Pattern pattern, int row, int column, CellState state) {
        Objects.requireNonNull(pattern, "pattern");
        Objects.requireNonNull(state, "state");
        if (!pattern.matrixConfiguration().contains(row, column)) {
            throw new IndexOutOfBoundsException("cellule hors de la grille : " + row + ", " + column);
        }
        return service.setCellState(pattern, row, column, state);
    }

    public Pattern clear(Pattern pattern) {
        Objects.requireNonNull(pattern, "pattern");
        return service.clear(pattern);
    }
}
