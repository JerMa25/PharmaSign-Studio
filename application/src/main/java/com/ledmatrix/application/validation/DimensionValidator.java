package com.ledmatrix.application.validation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Valide les dimensions saisies par l'utilisateur (FR-01 à FR-03, FR-27,
 * CA-04, scénario OS-01 du SDD).
 *
 * <p>Il reçoit le TEXTE tapé dans les champs (« 16 », «  8 », « abc »), car
 * c'est ce que l'interface possède. Il renvoie les deux erreurs d'un coup si
 * les deux champs sont faux.</p>
 */
public final class DimensionValidator {

    public static final String ROWS = "rows";
    public static final String COLUMNS = "columns";

    private final MatrixLimits limits;

    public DimensionValidator(MatrixLimits limits) {
        this.limits = Objects.requireNonNull(limits);
    }

    public ValidationResult<Dimensions> validate(String rowsInput, String columnsInput) {
        List<OperationError> problems = new ArrayList<>();
        Integer rows = parseField(rowsInput, ROWS, limits.minRows(), limits.maxRows(), problems);
        Integer columns = parseField(columnsInput, COLUMNS, limits.minColumns(), limits.maxColumns(), problems);
        Dimensions value = problems.isEmpty() ? new Dimensions(rows, columns) : null;
        return new ValidationResult<>(value, problems);
    }

    /** Variante pour des entiers déjà connus (fichier .ledproj, motif prédéfini). */
    public ValidationResult<Dimensions> validate(int rows, int columns) {
        return validate(Integer.toString(rows), Integer.toString(columns));
    }

    private static Integer parseField(String input, String field, int min, int max, List<OperationError> problems) {
        if (input == null || input.isBlank()) {
            problems.add(OperationError.of(ErrorCode.EMPTY_FIELD, "field", field));
            return null;
        }
        String text = input.strip();
        // Uniquement des chiffres ASCII, avec un signe facultatif : refuse « 8.5 », « 0x10 », « ٣ ».
        if (!text.matches("[+-]?[0-9]+")) {
            problems.add(OperationError.of(ErrorCode.NOT_AN_INTEGER, "field", field));
            return null;
        }
        long value;
        try {
            value = Long.parseLong(text);
        } catch (NumberFormatException tooLong) {      // ex. 99999999999999999999
            value = text.startsWith("-") ? Long.MIN_VALUE : Long.MAX_VALUE;
        }
        if (value < min || value > max) {
            problems.add(OperationError.of(ErrorCode.DIMENSION_OUT_OF_RANGE,
                    "field", field, "value", text, "min", min, "max", max));
            return null;
        }
        return (int) value;
    }
}
