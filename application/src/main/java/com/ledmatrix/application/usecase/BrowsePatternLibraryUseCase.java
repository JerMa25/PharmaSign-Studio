package com.ledmatrix.application.usecase;

import com.ledmatrix.application.port.PatternCatalogPort;
import com.ledmatrix.domain.PatternCategory;
import com.ledmatrix.domain.PatternSummary;
import java.util.List;
import java.util.Objects;

/**
 * OS-04 (SDD) : parcourir la bibliothèque (FR-04, FR-05).
 * Signatures F-2 : findCategories() et findPatterns(categoryId).
 * Les listes renvoyées sont des copies non modifiables : l'interface ne peut pas altérer le catalogue.
 */
public final class BrowsePatternLibraryUseCase {

    private final PatternCatalogPort catalog;

    public BrowsePatternLibraryUseCase(PatternCatalogPort catalog) {
        this.catalog = Objects.requireNonNull(catalog);
    }

    public List<PatternCategory> findCategories() {
        return List.copyOf(catalog.findCategories());
    }

    public List<PatternSummary> findPatterns(String categoryId) {
        Objects.requireNonNull(categoryId, "categoryId");
        return List.copyOf(catalog.findByCategory(categoryId));
    }
}
