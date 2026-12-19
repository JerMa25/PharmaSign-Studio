package com.ledmatrix.acceptance;

import com.ledmatrix.application.usecase.GenerateBinaryUseCase;
import com.ledmatrix.application.validation.BinaryIntegrityValidator;
import com.ledmatrix.domain.BinaryRepresentation;
import com.ledmatrix.domain.LogicalBinaryEncoder;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * CA-03 / TC-28 : les 14 motifs de référence, du motif jusqu'aux octets logiques du SDD.
 * Le fichier exporté (montage U4 / U5) est vérifié par MontageReferenceTest.
 */
class Ca03ReferenceVectorsTest {

    /** Implémentation du moteur prévue par le SDD (F-2). */
    private static final String REAL_ENGINE = "com.ledmatrix.domain.LogicalBinaryEncoderImpl";

    static List<ReferenceVectors> vectors() {
        return ReferenceVectors.load();
    }

    // ========== 1. Les données de référence elles-mêmes sont saines ==========

    @Test
    @DisplayName("Les 14 vecteurs sont présents, avec des noms uniques, dont les 2 du SDD recopiés à l'identique")
    void fichierDeReference() {
        List<ReferenceVectors> all = vectors();
        assertEquals(14, all.size());
        assertEquals(14, new HashSet<>(all.stream().map(ReferenceVectors::name).toList()).size());
        assertEquals("C860B8", hex(find("sdd_3x5").expected()));
        assertEquals("AAC0", hex(find("sdd_1x10").expected()));
    }

    @ParameterizedTest(name = "Vecteur {0} : cellules et octets attendus cohérents avec la convention du SDD")
    @MethodSource("vectors")
    void vecteurCoherent(ReferenceVectors v) {
        assertEquals(v.rows(), v.cells().size());
        v.cells().forEach(line -> {
            assertEquals(v.columns(), line.length());
            assertTrue(line.matches("[01]+"));
        });
        int bytesPerRow = (v.columns() + 7) / 8;
        assertTrue(new BinaryIntegrityValidator()
                .validate(new BinaryRepresentation(v.expected(), v.rows(), v.columns(), bytesPerRow)).isValid());
    }

    // ========== 2. La chaîne Générer (contrôles) avec un faux moteur ==========
    // Depuis le 15 déc. (décision de l'utilisatrice), le fichier exporté est celui du montage
    // (U4 / U5, voir MontageReferenceTest) : la convention logique du SDD est l'étape intermédiaire,
    // vérifiée ici à la sortie de GenerateBinaryUseCase.

    @ParameterizedTest(name = "CA-03 chaîne : {0} → octets logiques identiques après contrôles")
    @MethodSource("vectors")
    void chaineGenerer(ReferenceVectors v) {
        // Faux moteur : il renvoie les octets attendus de CE vecteur. On teste ici la chaîne
        // (contrôles d'intégrité), pas l'encodage : c'est le rôle du test suivant.
        LogicalBinaryEncoder stub = pattern -> new BinaryRepresentation(v.expected(), v.rows(), v.columns(), (v.columns() + 7) / 8);
        BinaryRepresentation generated = new GenerateBinaryUseCase(stub).execute(v.toPattern());
        assertArrayEquals(v.expected(), generated.payload());
    }

    // ========== 3. TC-28 : le vrai moteur (LogicalBinaryEncoderImpl) ==========

    @ParameterizedTest(name = "TC-28 vrai moteur : {0}")
    @MethodSource("vectors")
    void vraiMoteur(ReferenceVectors v) {
        Optional<LogicalBinaryEncoder> engine = realEngine();
        assumeTrue(engine.isPresent(), "En attente de " + REAL_ENGINE + " (T11)");

        BinaryRepresentation generated = new GenerateBinaryUseCase(engine.get()).execute(v.toPattern());

        // Toujours comparer aux octets écrits À L'AVANCE, jamais au moteur lui-même (R-09).
        assertEquals(hex(v.expected()), hex(generated.payload()), v.name() + " (" + v.source() + ")");
    }

    /** Cherche la classe du moteur sans en dépendre à la compilation : le test s'active seul à sa livraison. */
    private static Optional<LogicalBinaryEncoder> realEngine() {
        try {
            return Optional.of((LogicalBinaryEncoder) Class.forName(REAL_ENGINE).getDeclaredConstructor().newInstance());
        } catch (ClassNotFoundException absent) {
            return Optional.empty();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("le moteur existe mais ne se construit pas sans argument", e);
        }
    }

    private static ReferenceVectors find(String name) {
        return vectors().stream().filter(v -> v.name().equals(name)).findFirst().orElseThrow();
    }

    private static String hex(byte[] bytes) {
        return HexFormat.of().withUpperCase().formatHex(bytes);
    }
}
