package com.ledmatrix.application.usecase;

import com.ledmatrix.application.port.PatternCatalogPort;
import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.Pattern;
import java.util.Objects;

/**
 * OS-04 (SDD) : charger un motif de la bibliothèque dans la grille (FR-06).
 * Signature F-2 : execute(patternId) : Pattern.
 * Un identifiant inconnu donne PATTERN_NOT_FOUND (proposition membre 4, affiché avec MSG-16).
 * L'adaptation à une autre taille de matrice (SCR-08) n'est pas faite ici (fonction sans responsable, R-07).
 */
public final class LoadPatternUseCase {

    private final PatternCatalogPort catalog;

    public LoadPatternUseCase(PatternCatalogPort catalog) {
        this.catalog = Objects.requireNonNull(catalog);
    }

    public Pattern execute(String patternId) {
        Objects.requireNonNull(patternId, "patternId");
        return catalog.findById(patternId).orElseThrow(() ->
                new OperationException(OperationError.of(ErrorCode.PATTERN_NOT_FOUND, "patternId", patternId)));
    }
}
