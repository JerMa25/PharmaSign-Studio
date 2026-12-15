// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
package com.ledmatrix.domain;

/** Le moteur binaire (F-2) ; implémentation : LogicalBinaryEncoderImpl (C08). */
public interface LogicalBinaryEncoder {
    BinaryRepresentation encode(Pattern pattern);
}
