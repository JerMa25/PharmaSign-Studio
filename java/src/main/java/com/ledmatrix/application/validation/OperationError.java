package com.ledmatrix.application.validation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Un problème rencontré pendant une opération : un code et des détails
 * (les valeurs utiles pour expliquer, par exemple min et max).
 *
 * <p>C'est un « record » Java : un objet immuable, qu'on ne peut plus
 * modifier une fois créé. Immuable = pas de surprise quand il passe d'une
 * couche à l'autre.</p>
 */
public record OperationError(ErrorCode code, Map<String, Object> details) {

    public OperationError {
        Objects.requireNonNull(code, "code");
        details = Collections.unmodifiableMap(new LinkedHashMap<>(details == null ? Map.of() : details));
    }

    /** Raccourci : OperationError.of(DIMENSION_OUT_OF_RANGE, "field", "rows", "min", 1, "max", 64). */
    public static OperationError of(ErrorCode code, Object... keysAndValues) {
        if (keysAndValues.length % 2 != 0) {
            throw new IllegalArgumentException("clés et valeurs doivent aller par paires");
        }
        Map<String, Object> details = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            details.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return new OperationError(code, details);
    }

    public Object detail(String key) {
        return details.get(key);
    }
}
