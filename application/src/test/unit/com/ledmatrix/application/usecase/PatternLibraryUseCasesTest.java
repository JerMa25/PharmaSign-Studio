package com.ledmatrix.application.usecase;

import com.ledmatrix.application.port.PatternCatalogPort;
import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternCategory;
import com.ledmatrix.domain.PatternSummary;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** OS-04 / FR-04 à FR-06 : BrowsePatternLibraryUseCase et LoadPatternUseCase avec un FAUX catalogue (TC-40). */
class PatternLibraryUseCasesTest {

    private static final PatternCategory FORMES = new PatternCategory("formes", "Formes", null);
    private static final PatternCategory FLECHES = new PatternCategory("fleches", "Flèches", "Directions");
    private static final PatternSummary CROIX = new PatternSummary("formes/croix", "Croix", "formes");

    /** Faux catalogue en mémoire : 2 catégories, 1 motif. */
    private static final class FakeCatalog implements PatternCatalogPort {
        final Pattern croix = Fixtures.sdd3x5();
        final Map<String, List<PatternSummary>> byCategory = Map.of("formes", List.of(CROIX), "fleches", List.of());

        @Override
        public List<PatternCategory> findCategories() {
            return List.of(FORMES, FLECHES);
        }

        @Override
        public List<PatternSummary> findByCategory(String categoryId) {
            return byCategory.getOrDefault(categoryId, List.of());
        }

        @Override
        public Optional<Pattern> findById(String patternId) {
            return "formes/croix".equals(patternId) ? Optional.of(croix) : Optional.empty();
        }
    }

    private final FakeCatalog catalog = new FakeCatalog();
    private final BrowsePatternLibraryUseCase browse = new BrowsePatternLibraryUseCase(catalog);
    private final LoadPatternUseCase load = new LoadPatternUseCase(catalog);

    @Test
    @DisplayName("FR-04 : les catégories du catalogue sont renvoyées dans leur ordre")
    void categories() {
        assertEquals(List.of(FORMES, FLECHES), browse.findCategories());
    }

    @Test
    @DisplayName("FR-05 : les motifs d'une catégorie sont renvoyés")
    void motifsDUneCategorie() {
        assertEquals(List.of(CROIX), browse.findPatterns("formes"));
    }

    @Test
    @DisplayName("UXD tableau 19 : catégorie vide → liste vide (l'écran affiche « Aucun motif dans cette catégorie »)")
    void categorieVide() {
        assertEquals(List.of(), browse.findPatterns("fleches"));
        assertEquals(List.of(), browse.findPatterns("inconnue"));
    }

    @Test
    @DisplayName("La liste renvoyée ne peut pas être modifiée par l'interface")
    void listeNonModifiable() {
        assertThrows(UnsupportedOperationException.class, () -> browse.findPatterns("formes").clear());
        assertThrows(UnsupportedOperationException.class, () -> browse.findCategories().clear());
    }

    @Test
    @DisplayName("FR-06 : charger un motif existant renvoie le motif du catalogue")
    void chargerUnMotif() {
        assertSame(catalog.croix, load.execute("formes/croix"));
    }

    @Test
    @DisplayName("Motif introuvable → PATTERN_NOT_FOUND (proposition, affiché avec MSG-16), avec son identifiant")
    void motifIntrouvable() {
        OperationException e = assertThrows(OperationException.class, () -> load.execute("formes/licorne"));
        assertEquals(ErrorCode.PATTERN_NOT_FOUND, e.code());
        assertEquals("formes/licorne", e.error().detail("patternId"));
    }

    @Test
    @DisplayName("Identifiants absents : NullPointerException")
    void parametresNull() {
        assertThrows(NullPointerException.class, () -> browse.findPatterns(null));
        assertThrows(NullPointerException.class, () -> load.execute(null));
    }
}
