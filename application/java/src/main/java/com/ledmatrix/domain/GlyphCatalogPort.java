// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
// F-2 range ce port dans « Services et ports du domaine ».
package com.ledmatrix.domain;

import java.util.Optional;

/** Accès aux glyphes (F-2) ; implémenté par ResourceGlyphCatalog (infrastructure, membre 4). */
public interface GlyphCatalogPort {
    Optional<Glyph> findGlyph(int codePoint);
}
