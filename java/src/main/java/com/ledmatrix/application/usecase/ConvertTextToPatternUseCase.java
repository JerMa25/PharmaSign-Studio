package com.ledmatrix.application.usecase;

import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.MatrixLimits;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.application.validation.TextInputValidator;
import com.ledmatrix.application.validation.ValidationResult;
import com.ledmatrix.domain.GlyphCatalogPort;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.TextInput;
import com.ledmatrix.domain.TextPatternConverter;
import java.util.List;
import java.util.Objects;

/**
 * OS-03 (SDD) : convertir un texte en motif. Signature F-2 : execute(input, config) : Pattern.
 *
 * Contrôles AVANT conversion, dans l'ordre du tableau 16 de l'UXD :
 * 1. texte vide → TEXT_EMPTY (MSG-04) ;
 * 2. matrice de moins de 7 lignes → MATRIX_TOO_SHORT (MSG-13) ;
 * 3. texte de plus de 256 colonnes → TEXT_TOO_WIDE (MSG-14).
 * Puis le texte, normalisé (é en un seul caractère), est confié au convertisseur.
 *
 * Ce qui n'est PAS ici : le dessin du texte et la règle du texte plus large que la matrice
 * (R-01, tranchée le 15 déc. : bande, UXD D-02), qui appartiennent au convertisseur TextPatternConverterImpl.
 */
public final class ConvertTextToPatternUseCase {

    /** Police 5 × 7, une colonne vide entre deux caractères (UXD D-09, proposition non validée). */
    static final int GLYPH_WIDTH = 5;
    static final int GLYPH_HEIGHT = 7;
    static final int SPACING = 1;

    private final TextPatternConverter converter;
    private final TextInputValidator validator;
    private final MatrixLimits limits;

    public ConvertTextToPatternUseCase(TextPatternConverter converter, GlyphCatalogPort glyphs, MatrixLimits limits) {
        this.converter = Objects.requireNonNull(converter);
        Objects.requireNonNull(glyphs);
        this.validator = new TextInputValidator(cp -> glyphs.findGlyph(cp).isPresent());
        this.limits = Objects.requireNonNull(limits);
    }

    public Pattern execute(TextInput input, MatrixConfiguration config) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(config, "config");

        String text = validator.validate(input.content()).orThrow();            // 1. vide ? + normalisation NFC
        if (config.rows() < GLYPH_HEIGHT) {                                       // 2. assez de lignes ?
            throw new OperationException(OperationError.of(ErrorCode.MATRIX_TOO_SHORT, "required", GLYPH_HEIGHT));
        }
        int width = requiredColumns(text);                                        // 3. pas trop large ?
        if (width > limits.maxColumns()) {
            throw new OperationException(OperationError.of(ErrorCode.TEXT_TOO_WIDE, "n", width, "max", limits.maxColumns()));
        }

        Pattern pattern = converter.convert(new TextInput(text), config);
        if (pattern == null) {
            throw new OperationException(OperationError.of(ErrorCode.INVALID_PATTERN));
        }
        return pattern;
    }

    /**
     * PROPOSITION membre 4 (hors F-2, à valider avec Tasse) : les caractères absents de la police,
     * avec leur position, pour les surligner (MSG-03). Ils n'empêchent pas la conversion.
     */
    public List<OperationError> warnings(TextInput input) {
        Objects.requireNonNull(input, "input");
        ValidationResult<String> result = validator.validate(input.content());
        return result.warnings();
    }

    /** n caractères → n × 5 colonnes + (n − 1) colonnes vides. Un emoji compte pour un caractère. */
    static int requiredColumns(String text) {
        int n = (int) text.codePoints().count();
        return n * GLYPH_WIDTH + (n - 1) * SPACING;
    }
}
