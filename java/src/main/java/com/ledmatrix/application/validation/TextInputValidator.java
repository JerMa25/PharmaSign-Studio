package com.ledmatrix.application.validation;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.IntPredicate;

/**
 * Valide un texte saisi avant sa conversion en motif (FR-11, FR-27, UXD D-10,
 * MSG-03, MSG-04 ; SDD : TextInput, codePoints()).
 *
 * <p>Deux pièges que ce validateur évite :</p>
 * <ul>
 *   <li>un « é » peut être tapé en deux morceaux (e + accent) : on normalise
 *       en NFC pour le recoller ;</li>
 *   <li>un emoji occupe deux « char » Java : on travaille donc en
 *       code points (un code point = un caractère vu par l'utilisateur).</li>
 * </ul>
 *
 * <p>Un caractère sans glyphe n'est PAS une erreur : c'est un avertissement
 * (l'opération continue, l'interface le surligne).</p>
 */
public final class TextInputValidator {

    private final IntPredicate hasGlyph;

    /** @param hasGlyph répond « vrai » si la police contient ce code point (fourni par le catalogue de glyphes). */
    public TextInputValidator(IntPredicate hasGlyph) {
        this.hasGlyph = Objects.requireNonNull(hasGlyph);
    }

    /** Renvoie le texte normalisé, avec un avertissement par caractère non pris en charge. */
    public ValidationResult<String> validate(String input) {
        String text = input == null ? "" : Normalizer.normalize(input, Normalizer.Form.NFC);
        if (text.isEmpty()) {
            return new ValidationResult<>(null, List.of(OperationError.of(ErrorCode.TEXT_EMPTY)));
        }
        List<OperationError> problems = new ArrayList<>();
        int[] codePoints = text.codePoints().toArray();
        for (int position = 0; position < codePoints.length; position++) {
            int cp = codePoints[position];
            if (!hasGlyph.test(cp)) {
                problems.add(OperationError.of(ErrorCode.UNSUPPORTED_CHARACTER,
                        "position", position, "character", new String(Character.toChars(cp))));
            }
        }
        return new ValidationResult<>(text, problems);
    }
}
