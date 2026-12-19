package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** UXD D-18 : textes de l'interface dans messages/interface.properties, complets et bien écrits. */
class TextsTest {

    private static final Path SOURCES = Path.of("src", "main", "java", "com", "ledmatrix", "presentation");
    private static final ResourceBundle BUNDLE = Texts.load(Texts.BASE_NAME, Locale.FRENCH);
    /**
     * Clés composées dans le code : « tint. » + nom de la teinte, « help.shortcut. » + nom du raccourci,
     * « montage. » + mémoires du montage.
     */
    private static final List<String> DYNAMIC_PREFIXES = List.of("tint.", "help.shortcut.", "montage.");

    @Nested
    @DisplayName("Remplacement des paramètres")
    class Filling {

        @Test
        @DisplayName("Paramètre nommé remplacé, apostrophe gardée telle quelle")
        void parametreNomme() {
            assertEquals("L'image 3 sur 5", Texts.fill("L'image {n} sur {total}", "n", 3, "total", 5));
        }

        @Test
        @DisplayName("Paramètre inconnu laissé visible, sans erreur")
        void parametreInconnu() {
            assertEquals("Image {n}", Texts.fill("Image {n}", "autre", 1));
        }

        @Test
        @DisplayName("Paramètres passés par paires seulement")
        void parametresParPaires() {
            assertThrows(IllegalArgumentException.class, () -> Texts.fill("{n}", "n"));
        }

        @Test
        @DisplayName("Pluriel : 0 et 1 au singulier, au-delà au pluriel (règle du français)")
        void pluriel() {
            assertEquals("0 caractère saisi", Texts.count("text.counter", 0));
            assertEquals("1 caractère saisi", Texts.count("text.counter", 1));
            assertEquals("2 caractères saisis", Texts.count("text.counter", 2));
        }

        @Test
        @DisplayName("Clé absente : la clé s'affiche, l'interface ne plante pas")
        void cleAbsente() {
            assertEquals("cle.absente", Texts.get("cle.absente"));
        }
    }

    @Nested
    @DisplayName("Fichier des textes")
    class File {

        @Test
        @DisplayName("Le fichier des textes est présent")
        void present() {
            assertNotNull(BUNDLE);
        }

        @Test
        @DisplayName("Chaque clé employée dans le code existe (ou ses formes .one et .many)")
        void clesEmployeesPresentes() throws IOException {
            List<String> missing = new ArrayList<>();
            for (String key : keysUsedInCode()) {
                boolean plural = BUNDLE.containsKey(key + ".one") && BUNDLE.containsKey(key + ".many");
                if (!BUNDLE.containsKey(key) && !plural) {
                    missing.add(key);
                }
            }
            assertTrue(missing.isEmpty(), "clés absentes de interface.properties : " + missing);
        }

        @Test
        @DisplayName("Chaque texte du fichier sert dans le code")
        void textesEmployes() throws IOException {
            Set<String> used = keysUsedInCode();
            List<String> unused = new ArrayList<>();
            for (String key : BUNDLE.keySet()) {
                String base = key.replaceFirst("\\.(one|many)$", "");
                boolean dynamic = DYNAMIC_PREFIXES.stream().anyMatch(key::startsWith);
                if (!used.contains(key) && !used.contains(base) && !dynamic) {
                    unused.add(key);
                }
            }
            assertTrue(unused.isEmpty(), "textes jamais employés : " + unused);
        }

        @Test
        @DisplayName("Chaque teinte de LED a son libellé")
        void teintes() {
            for (LedTint tint : LedTint.values()) {
                assertTrue(BUNDLE.containsKey("tint." + tint.name()), tint.name());
            }
        }

        @Test
        @DisplayName("Montages de l'application : nom et convention viennent du fichier, identiques au domaine")
        void montages() {
            for (var profile : List.of(new com.ledmatrix.domain.TwoEpromPanelAdapter().profile(),
                    new com.ledmatrix.domain.SingleEpromPanelAdapter().profile())) {
                assertEquals(profile.name(), HardwareTexts.label(profile));
                assertEquals(profile.convention().replace(" ;", "\u00A0;").replace("« ", "«\u00A0").replace(" »", "\u00A0»"),
                        HardwareTexts.convention(profile));
            }
        }

        @Test
        @DisplayName("Montage sans texte dans le fichier : le nom du domaine sert de secours")
        void montageSansTexte() {
            var other = new com.ledmatrix.domain.OtherPanelAdapter().profile();
            assertEquals(other.name(), HardwareTexts.label(other));
        }

        @Test
        @DisplayName("Chaque raccourci de l'aide a ses touches")
        void raccourcis() {
            for (String key : BUNDLE.keySet()) {
                if (key.startsWith("help.shortcut.") && !key.endsWith(".keys")) {
                    assertTrue(BUNDLE.containsKey(key + ".keys"), key);
                }
            }
        }

        @Test
        @DisplayName("Ponctuation française : espace insécable avant : ; ! ? et dans les guillemets ; aucun tiret long")
        void typographie() {
            Pattern breakable = Pattern.compile(" [:;!?]|« | »");
            for (String key : BUNDLE.keySet()) {
                String text = BUNDLE.getString(key);
                assertTrue(!breakable.matcher(text).find(), key + " : espace sécable dans « " + text + " »");
                assertTrue(!text.contains("\u2014") && !text.contains("-".repeat(2)), key + " : tiret long");
            }
        }
    }

    /** Toutes les chaînes du code de présentation qui ont la forme d'une clé du fichier. */
    private static Set<String> keysUsedInCode() throws IOException {
        Set<String> prefixes = new TreeSet<>();
        for (String key : BUNDLE.keySet()) {
            prefixes.add(key.substring(0, key.indexOf('.') + 1));
        }
        Pattern literal = Pattern.compile("\"([a-z][A-Za-z]*(?:\\.[A-Za-z0-9]+)+)\"");
        Set<String> keys = new TreeSet<>();
        try (Stream<Path> files = Files.list(SOURCES)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = literal.matcher(Files.readString(file));
                while (m.find()) {
                    String candidate = m.group(1);
                    if (prefixes.stream().anyMatch(candidate::startsWith)) {
                        keys.add(candidate);
                    }
                }
            }
        }
        return keys;
    }
}
