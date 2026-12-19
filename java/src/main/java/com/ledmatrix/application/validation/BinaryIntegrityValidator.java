package com.ledmatrix.application.validation;

import com.ledmatrix.domain.BinaryRepresentation;
import com.ledmatrix.domain.MatrixConfiguration;
import java.util.List;
import java.util.Objects;

/**
 * Contrôle « Intégrité binaire » du SDD § 8 : vérifier bytesPerRow, totalBytes et les bits
 * de remplissage nuls, « après génération et avant export ». Le SDD ne dit pas qui le fait
 * (R-11) : on le fait ici, dans C12, et les deux cas d'utilisation l'appellent.
 *
 * Il ne recalcule PAS l'encodage : il vérifie seulement la forme du résultat du moteur.
 */
public final class BinaryIntegrityValidator {

    /** Contrôle de forme seul (utilisé avant l'export). */
    public ValidationResult<BinaryRepresentation> validate(BinaryRepresentation binary) {
        Objects.requireNonNull(binary, "binary");
        int rows = binary.rows();
        int columns = binary.columns();
        if (rows <= 0 || columns <= 0) {
            return inconsistent("dimensions", "rows=" + rows + ", columns=" + columns);
        }
        int bytesPerRow = (columns + 7) / 8;                       // ceil(columns / 8)
        if (binary.bytesPerRow() != bytesPerRow) {
            return inconsistent("bytesPerRow", bytesPerRow, binary.bytesPerRow());
        }
        int totalBytes = rows * bytesPerRow;
        if (binary.byteCount() != totalBytes) {
            return inconsistent("totalBytes", totalBytes, binary.byteCount());
        }
        int paddingBits = bytesPerRow * 8 - columns;               // 0 à 7 bits, à droite du dernier octet
        int paddingMask = (1 << paddingBits) - 1;                  // ex. 3 bits → 0000 0111
        byte[] payload = binary.payload();
        for (int row = 0; row < rows; row++) {
            int lastByte = payload[row * bytesPerRow + bytesPerRow - 1] & 0xFF;
            if ((lastByte & paddingMask) != 0) {
                return new ValidationResult<>(null, List.of(OperationError.of(ErrorCode.PADDING_BITS_NOT_ZERO, "row", row)));
            }
        }
        return ValidationResult.ok(binary);
    }

    /** Contrôle de forme + correspondance avec les dimensions du motif (utilisé après génération). */
    public ValidationResult<BinaryRepresentation> validate(BinaryRepresentation binary, MatrixConfiguration expected) {
        Objects.requireNonNull(expected, "expected");
        if (binary.rows() != expected.rows() || binary.columns() != expected.columns()) {
            return inconsistent("dimensions",
                    expected.rows() + "x" + expected.columns(), binary.rows() + "x" + binary.columns());
        }
        return validate(binary);
    }

    private static ValidationResult<BinaryRepresentation> inconsistent(String check, Object expected, Object actual) {
        return new ValidationResult<>(null, List.of(OperationError.of(ErrorCode.ENGINE_RESULT_INCONSISTENT,
                "check", check, "expected", expected, "actual", actual)));
    }

    private static ValidationResult<BinaryRepresentation> inconsistent(String check, String actual) {
        return new ValidationResult<>(null, List.of(OperationError.of(ErrorCode.ENGINE_RESULT_INCONSISTENT,
                "check", check, "actual", actual)));
    }
}
