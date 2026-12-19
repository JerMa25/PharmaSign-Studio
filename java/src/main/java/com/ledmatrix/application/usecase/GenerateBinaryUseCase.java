package com.ledmatrix.application.usecase;

import com.ledmatrix.application.validation.BinaryIntegrityValidator;
import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.BinaryRepresentation;
import com.ledmatrix.domain.LogicalBinaryEncoder;
import com.ledmatrix.domain.Pattern;
import java.util.Objects;

/**
 * OS-06, étapes 1 à 3 (SDD) : valider le motif, appeler le moteur, vérifier le résultat.
 * Signature du SDD (F-2) : execute(pattern) : BinaryRepresentation.
 * Le moteur est reçu par le constructeur (injection) : en test, un faux moteur ;
 * en production, LogicalBinaryEncoderImpl (domaine, C08).
 */
public final class GenerateBinaryUseCase {

    private final LogicalBinaryEncoder encoder;
    private final BinaryIntegrityValidator integrity = new BinaryIntegrityValidator();

    public GenerateBinaryUseCase(LogicalBinaryEncoder encoder) {
        this.encoder = Objects.requireNonNull(encoder);
    }

    public BinaryRepresentation execute(Pattern pattern) {
        Objects.requireNonNull(pattern, "pattern");
        if (!pattern.isDimensionallyValid()) {
            throw new OperationException(OperationError.of(ErrorCode.INVALID_PATTERN));
        }
        BinaryRepresentation binary = encoder.encode(pattern);
        if (binary == null) {
            throw new OperationException(OperationError.of(ErrorCode.ENGINE_RESULT_INCONSISTENT, "check", "null"));
        }
        return integrity.validate(binary, pattern.matrixConfiguration()).orThrow();
    }
}
