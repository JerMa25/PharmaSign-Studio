package com.ledmatrix.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternCategory;
import com.ledmatrix.domain.PatternOrigin;
import com.ledmatrix.domain.PatternSummary;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** TC-05 / TC-06 : la bibliothèque intégrée (C04) : 19 motifs de pharmacie 16 × 16, 9 enseignes défilantes, puis les 30 motifs 8 × 8 de l'UXD D-16. */
class BuiltInPatternCatalogTest {

    private final BuiltInPatternCatalog catalog = new BuiltInPatternCatalog();

    private static String rows(Pattern p) {
        StringBuilder s = new StringBuilder();
        MatrixConfiguration c = p.matrixConfiguration();
        for (int r = 0; r < c.rows(); r++) {
            s.append(r > 0 ? "/" : "");
            for (int col = 0; col < c.columns(); col++) {
                s.append(p.cellAt(r, col).isOn() ? '1' : '0');
            }
        }
        return s.toString();
    }

    @Test
    @DisplayName("Pharmacie et enseignes en premier (demande de l'utilisatrice), puis les 6 catégories de D-16")
    void categories() {
        assertEquals(List.of("Pharmacie", "Enseignes qui défilent", "Formes", "Flèches", "Symboles", "Chiffres", "Visages", "Signalisation"),
                catalog.findCategories().stream().map(PatternCategory::name).toList());
    }

    @Test
    @DisplayName("58 motifs : 19 pharmacie, 9 enseignes, 5 formes, 5 flèches, 5 symboles, 10 chiffres, 3 visages, 2 signalisation")
    void nombreDeMotifs() {
        Map<String, Integer> counts = catalog.findCategories().stream().collect(Collectors.toMap(
                PatternCategory::id, c -> catalog.findByCategory(c.id()).size()));
        assertEquals(Map.of("pharmacie", 19, "enseignes", 9, "formes", 5, "fleches", 5, "symboles", 5, "chiffres", 10, "visages", 3, "signalisation", 2), counts);
    }

    @Test
    @DisplayName("Chaque motif : 16 × 16 (pharmacie), 16 lignes (enseignes) ou 8 × 8, origine PREDEFINED, même nom que sa vignette, au moins une LED allumée")
    void chaqueMotif() {
        for (PatternCategory c : catalog.findCategories()) {
            for (PatternSummary s : catalog.findByCategory(c.id())) {
                Pattern p = catalog.findById(s.id()).orElseThrow();
                if (c.id().equals("enseignes")) {   // plus large que le panneau, mais acceptée par le montage
                    assertEquals(16, p.matrixConfiguration().rows(), s.id());
                    int columns = p.matrixConfiguration().columns();
                    assertTrue(columns > 16 && columns <= 112, s.id() + " : " + columns);
                } else {
                    int size = c.id().equals("pharmacie") ? 16 : 8;
                    assertEquals(new MatrixConfiguration(size, size), p.matrixConfiguration(), s.id());
                }
                assertEquals(PatternOrigin.PREDEFINED, p.origin());
                assertEquals(s.name(), p.name());
                assertEquals(c.id(), s.categoryId());
                assertNull(p.sourceText());
                assertTrue(rows(p).contains("1"), s.id());
            }
        }
    }

    @Test
    @DisplayName("Les motifs de Tasse sont repris à l'identique (croix, flèche haut, cœur, carré)")
    void motifsDeTasse() {
        assertEquals("00011000/00011000/00011000/11111111/11111111/00011000/00011000/00011000",
                rows(catalog.findById("formes/croix").orElseThrow()));
        assertEquals("00011000/00111100/01111110/11011011/00011000/00011000/00011000/00011000",
                rows(catalog.findById("fleches/haut").orElseThrow()));
        assertEquals("00000000/01100110/11111111/11111111/11111111/01111110/00111100/00011000",
                rows(catalog.findById("symboles/coeur").orElseThrow()));
        assertEquals("11111111/10000001/10000001/10000001/10000001/10000001/10000001/11111111",
                rows(catalog.findById("formes/carre").orElseThrow()));
    }

    @Test
    @DisplayName("Tous les motifs sont différents")
    void distincts() {
        List<String> all = catalog.findCategories().stream()
                .flatMap(c -> catalog.findByCategory(c.id()).stream())
                .map(s -> rows(catalog.findById(s.id()).orElseThrow())).toList();
        assertEquals(all.size(), all.stream().distinct().count());
    }

    @Test
    @DisplayName("Chaque chargement donne une copie neuve : modifier l'une ne change pas la bibliothèque")
    void copieNeuve() {
        Pattern first = catalog.findById("formes/carre").orElseThrow();
        first.clear();
        assertTrue(rows(catalog.findById("formes/carre").orElseThrow()).startsWith("11111111"));
        assertFalse(first.id().equals(catalog.findById("formes/carre").orElseThrow().id()));
    }

    @Test
    @DisplayName("Identifiant ou catégorie inconnus : vide, sans erreur")
    void inconnus() {
        assertTrue(catalog.findById("formes/inexistant").isEmpty());
        assertTrue(catalog.findByCategory("inexistante").isEmpty());
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"absent.json", "mauvaise-largeur.json", "mauvaise-hauteur.json", "symbole-invalide.json",
            "categorie-inconnue.json", "identifiant-double.json", "version-inconnue.json", "dimension-nulle.json", "tronque.json"})
    @DisplayName("Ressource absente ou mal formée → LIBRARY_UNAVAILABLE (MSG-16), sans planter l'application")
    void ressourceInvalide(String file) {
        BuiltInPatternCatalog bad = new BuiltInPatternCatalog("library-test/" + file);   // construire ne lève rien
        OperationException e = assertThrows(OperationException.class, bad::findCategories);
        assertEquals(ErrorCode.LIBRARY_UNAVAILABLE, e.error().code());
    }
}
