package com.ledmatrix.application.validation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.*;

/** Les messages viennent de l'UXD (§ 10) et sont complets. */
class ErrorMessagesTest {

    private final ErrorMessages messages = ErrorMessages.french();

    @ParameterizedTest(name = "Le code {0} a un texte")
    @EnumSource(ErrorCode.class)
    void chaqueCodeAUnTexte(ErrorCode code) {
        assertTrue(messages.hasMessageFor(code), "texte manquant pour " + code);
    }

    @Test
    @DisplayName("MSG-01 : les valeurs et le nom du champ sont insérés")
    void msg01() {
        OperationError e = OperationError.of(ErrorCode.DIMENSION_OUT_OF_RANGE,
                "field", "rows", "value", "65", "min", 1, "max", 64);
        assertEquals("Le nombre de lignes doit être compris entre 1 et 64.", messages.message(e));
    }

    @Test
    @DisplayName("MSG-02 : le champ colonnes est nommé en français")
    void msg02() {
        assertEquals("Indiquez un nombre entier de colonnes.",
                messages.message(OperationError.of(ErrorCode.NOT_AN_INTEGER, "field", "columns")));
    }

    @Test
    @DisplayName("MSG-03 : le caractère fautif est cité")
    void msg03() {
        String m = messages.message(OperationError.of(ErrorCode.UNSUPPORTED_CHARACTER, "character", "ñ"));
        assertTrue(m.contains("« ñ »"), m);
    }

    @Test
    @DisplayName("Aucun message ne laisse passer une accolade non remplie quand les détails sont fournis")
    void pasDAccoladeOubliee() {
        String m = messages.message(OperationError.of(ErrorCode.MATRIX_TOO_SHORT, "required", 7));
        assertFalse(m.contains("{"), m);
    }

    @Test
    @DisplayName("Un code de gravité AVERTISSEMENT n'est pas bloquant")
    void gravite() {
        assertFalse(ErrorCode.UNSUPPORTED_CHARACTER.isBlocking());
        assertFalse(ErrorCode.PATTERN_ALL_OFF.isBlocking());
        assertTrue(ErrorCode.DISK_FULL.isBlocking());
    }

    // ---------- Messages ajoutés par la mise à jour de l'UXD du 14 déc. 2026 (MSG-14 à MSG-19) ----------

    /** Espace insécable, exigée avant « : ; ! ? » par l'UXD § 12. */
    private static final String NBSP = "\u00A0";

    @Test
    @DisplayName("MSG-14 : texte trop long, avec le nombre de colonnes demandé et la limite")
    void msg14() {
        assertEquals("MSG-14", ErrorCode.TEXT_TOO_WIDE.uxdMessageId());
        assertEquals("Ce texte demande 257 colonnes" + NBSP + "; la limite est de 256. Raccourcissez-le.",
                messages.message(OperationError.of(ErrorCode.TEXT_TOO_WIDE, "n", 257, "max", 256)));
    }

    @Test
    @DisplayName("MSG-15 : projet d'une version plus récente (et non plus MSG-08)")
    void msg15() {
        assertEquals("MSG-15", ErrorCode.UNSUPPORTED_SCHEMA_VERSION.uxdMessageId());
        assertEquals("Ce projet a été créé avec une version plus récente de l'application. "
                + "Mettez l'application à jour pour l'ouvrir.",
                messages.message(OperationError.of(ErrorCode.UNSUPPORTED_SCHEMA_VERSION, "version", 2)));
    }

    @Test
    @DisplayName("MSG-18 : écriture interrompue, avec le nom du fichier")
    void msg18() {
        assertEquals("MSG-18", ErrorCode.WRITE_INTERRUPTED.uxdMessageId());
        assertTrue(ErrorCode.WRITE_INTERRUPTED.isBlocking());
        assertEquals("L'écriture de « croix.bin » a été interrompue. L'ancien fichier, s'il existait, "
                + "n'a pas été modifié. Recommencez ou choisissez un autre emplacement.",
                messages.message(OperationError.of(ErrorCode.WRITE_INTERRUPTED, "name", "croix.bin")));
    }

    @ParameterizedTest(name = "MSG-19 : contrôle du binaire en échec ({0})")
    @EnumSource(value = ErrorCode.class, names = {"ENGINE_RESULT_INCONSISTENT", "PADDING_BITS_NOT_ZERO"})
    void msg19(ErrorCode code) {
        assertEquals("MSG-19", code.uxdMessageId());
        assertEquals("Le fichier .bin n'a pas pu être préparé correctement. Votre motif est intact" + NBSP
                + ": enregistrez-le, puis redémarrez l'application.",
                messages.message(OperationError.of(code)));
    }

    // ---------- Montage de l'équipe (export U4 / U5, 15 déc.) : messages PROPOSÉS, sans numéro UXD ----------

    @Test
    @DisplayName("TC-51 : motif trop haut pour le montage, avec la hauteur du motif et celle du panneau")
    void circuitTropHaut() {
        assertNull(ErrorCode.CIRCUIT_TOO_TALL.uxdMessageId());
        assertTrue(ErrorCode.CIRCUIT_TOO_TALL.isBlocking());
        assertEquals("Le panneau du montage a 16 lignes" + NBSP + "; ce motif en a 20. "
                + "Réduisez la hauteur de la matrice à 16 lignes pour pouvoir l'exporter.",
                messages.message(OperationError.of(ErrorCode.CIRCUIT_TOO_TALL, "rows", 20, "max", 16)));
    }

    @Test
    @DisplayName("TC-51 : motif trop long pour défiler sur le montage")
    void circuitTropLong() {
        assertNull(ErrorCode.CIRCUIT_TOO_LONG.uxdMessageId());
        assertEquals("Ce motif fait 250 colonnes" + NBSP + "; pour défiler sur le montage, il doit en faire 240 au plus. "
                + "Raccourcissez-le.",
                messages.message(OperationError.of(ErrorCode.CIRCUIT_TOO_LONG, "columns", 250, "max", 240)));
    }

    @ParameterizedTest(name = "UXD § 12 : pas d'espace ordinaire avant « : ; ! ? » ({0})")
    @EnumSource(ErrorCode.class)
    void espaceInsecableAvantPonctuationDouble(ErrorCode code) {
        String m = messages.message(OperationError.of(code));
        assertFalse(m.matches("(?s).* [:;!?].*"), m);
    }

    @Test
    @DisplayName("Robustesse : erreur imprévue → message générique de C12")
    void messageImprevu() {
        assertEquals("Une erreur inattendue s'est produite. Le motif n'a pas été modifié.",
                ErrorMessages.french().unexpected());
    }

    @Test
    @DisplayName("Robustesse : échec du démarrage → message clair, sans détail technique")
    void messageDemarrage() {
        String text = ErrorMessages.french().startupFailure();
        assertTrue(text.contains("n'a pas pu démarrer"), text);
    }

    @Test
    @DisplayName("Robustesse : sans fichier de textes, une phrase de secours est affichée (jamais d'exception)")
    void fichierDeTextesAbsent() {
        ErrorMessages broken = new ErrorMessages("messages.inexistant", java.util.Locale.FRENCH);
        String text = broken.message(OperationError.of(ErrorCode.WRITE_FAILED, "name", "a.bin"));
        assertEquals(ErrorMessages.FALLBACK_UNEXPECTED, text);
        assertEquals(ErrorMessages.FALLBACK_UNEXPECTED, broken.unexpected());
        assertEquals(ErrorMessages.FALLBACK_STARTUP, broken.startupFailure());
    }

    @Test
    @DisplayName("Robustesse : fichier de textes incomplet (ni le code ni GENERIC) → phrase de secours")
    void fichierDeTextesIncomplet() {
        ErrorMessages partial = new ErrorMessages("messages-test.incomplet", java.util.Locale.FRENCH);
        assertEquals(ErrorMessages.FALLBACK_UNEXPECTED,
                partial.message(OperationError.of(ErrorCode.DISK_FULL, "name", "a.bin")));
        assertEquals("Seul message présent.", partial.message(OperationError.of(ErrorCode.TEXT_EMPTY)));
    }
}
