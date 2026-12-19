package com.ledmatrix.application.usecase;

import com.ledmatrix.application.validation.DimensionValidator;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.MatrixConfigurationService;
import java.util.Objects;

/**
 * OS-01 (SDD) : configurer la matrice. Signature F-2 : execute(rows, columns) : MatrixConfiguration.
 *
 * 1. C12 vérifie les bornes (DimensionValidator) : en cas d'échec, OperationException
 *    DIMENSION_OUT_OF_RANGE avec min et max pour MSG-01, et le service n'est pas appelé.
 * 2. Le service du domaine (MatrixConfigurationService) fabrique la configuration.
 * isSupported(...) du service n'est pas appelé ici : il sert à l'interface pour activer « Créer ».
 * Pour les champs de saisie (texte), l'interface utilise directement DimensionValidator (MSG-02).
 */
public final class ConfigureMatrixUseCase {

    private final MatrixConfigurationService service;
    private final DimensionValidator validator;

    public ConfigureMatrixUseCase(MatrixConfigurationService service, DimensionValidator validator) {
        this.service = Objects.requireNonNull(service);
        this.validator = Objects.requireNonNull(validator);
    }

    public MatrixConfiguration execute(int rows, int columns) {
        validator.validate(rows, columns).orThrow();
        return service.configure(rows, columns);
    }
}
