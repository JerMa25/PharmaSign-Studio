package com.ledmatrix.application.port;

import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternCategory;
import com.ledmatrix.domain.PatternSummary;
import java.util.List;
import java.util.Optional;

/**
 * Port de la bibliothèque de motifs prédéfinis (SDD F-2, « Ports applicatifs », composant C04).
 * Implémentation : BuiltInPatternCatalog (infrastructure), écrite par le membre 4 (contenu : UXD D-16).
 */
public interface PatternCatalogPort {
    List<PatternCategory> findCategories();

    List<PatternSummary> findByCategory(String categoryId);

    Optional<Pattern> findById(String patternId);
}
