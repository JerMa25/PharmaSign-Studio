package com.ledmatrix.application.validation;

import java.util.List;
import java.util.Optional;

/**
 * Résultat d'une validation : la valeur propre (si tout va bien) et la liste
 * des problèmes trouvés, erreurs et avertissements mélangés.
 *
 * <p>Pourquoi une liste et pas une exception ? Parce que l'interface veut
 * afficher TOUTES les erreurs d'un formulaire d'un coup (lignes ET colonnes),
 * pas seulement la première.</p>
 *
 * @param <T> type de la valeur validée (ex. Dimensions, String)
 */
public record ValidationResult<T>(T value, List<OperationError> problems) {

    public ValidationResult {
        problems = List.copyOf(problems);
    }

    public static <T> ValidationResult<T> ok(T value) {
        return new ValidationResult<>(value, List.of());
    }

    /** Valide = aucune ERREUR (les avertissements n'empêchent pas). */
    public boolean isValid() {
        return problems.stream().noneMatch(p -> p.code().isBlocking());
    }

    public List<OperationError> errors() {
        return problems.stream().filter(p -> p.code().isBlocking()).toList();
    }

    public List<OperationError> warnings() {
        return problems.stream().filter(p -> !p.code().isBlocking()).toList();
    }

    /** La valeur si la validation a réussi. */
    public Optional<T> validValue() {
        return isValid() ? Optional.ofNullable(value) : Optional.empty();
    }

    /** Pour les cas d'utilisation : renvoie la valeur ou lève la première erreur. */
    public T orThrow() {
        if (!isValid()) {
            throw new OperationException(errors().get(0));
        }
        return value;
    }
}
