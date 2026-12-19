package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.ErrorMessages;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le rattrapeur d'erreurs de l'interface (PR-07 ; SDD § 4.3.1 : pas de trace technique brute ;
 * SDD « Journalisation » : informations utiles au diagnostic).
 */
class ErrorReporterTest {

    /** Ce que l'utilisateur a vu. */
    record Shown(String title, String message) {
    }

    /** Une ligne du journal de diagnostic. */
    record Logged(System.Logger.Level level, String message, Throwable thrown) {
    }

    private final List<Shown> shown = new ArrayList<>();
    private final List<Logged> journal = new ArrayList<>();
    private final ErrorMessages messages = ErrorMessages.french();
    private MutableClock clock;
    private ErrorReporter reporter;

    /** Affichage de test : montre immédiatement, puis signale la fermeture du dialogue. */
    private final ErrorReporter.Display display = (title, message, closed) -> {
        shown.add(new Shown(title, message));
        closed.run();
    };

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-15T10:00:00Z"));
        reporter = new ErrorReporter(messages, new FakeLogger(journal), display, clock);
    }

    @Test
    @DisplayName("Erreur prévue (OperationException) → son message MSG-xx, rien d'alarmant au journal")
    void erreurPrevue() {
        OperationException e = new OperationException(OperationError.of(ErrorCode.DISK_FULL, "name", "a.bin"));
        reporter.report(e);
        assertEquals(1, shown.size());
        assertEquals(messages.message(e.error()), shown.get(0).message());
        assertTrue(journal.stream().noneMatch(l -> l.level() == System.Logger.Level.ERROR));
    }

    @Test
    @DisplayName("Erreur imprévue → message générique, SANS détail technique (ni classe, ni chemin)")
    void erreurImprevue() {
        reporter.report(new IllegalStateException("/home/utilisateur/secret.ledproj : index 99"));
        assertEquals(1, shown.size());
        String text = shown.get(0).message();
        assertEquals(messages.unexpected(), text);
        assertFalse(text.contains("IllegalState") || text.contains("/home") || text.contains("99"), text);
    }

    @Test
    @DisplayName("Erreur imprévue → la trace complète va au journal de diagnostic, niveau ERROR")
    void imprevueJournalisee() {
        IllegalStateException bug = new IllegalStateException("panne");
        reporter.report(bug);
        assertEquals(1, journal.size());
        assertEquals(System.Logger.Level.ERROR, journal.get(0).level());
        assertSame(bug, journal.get(0).thrown());
    }

    @Test
    @DisplayName("Une OperationException emballée dans une autre exception garde son message MSG-xx")
    void causeRetrouvee() {
        OperationException cause = new OperationException(OperationError.of(ErrorCode.WRITE_FAILED, "name", "a.bin"));
        reporter.report(new RuntimeException("emballage", cause));
        assertEquals(messages.message(cause.error()), shown.get(0).message());
    }

    @Test
    @DisplayName("Une erreur pendant l'affichage d'une autre n'ouvre pas un 2e dialogue (pas de boucle)")
    void pasDeBoucle() {
        List<Shown> seen = new ArrayList<>();
        ErrorReporter[] self = new ErrorReporter[1];
        ErrorReporter.Display reentrant = (title, message, closed) -> {
            seen.add(new Shown(title, message));
            self[0].report(new IllegalStateException("erreur pendant le dialogue"));
            closed.run();
        };
        self[0] = new ErrorReporter(messages, new FakeLogger(journal), reentrant, clock);
        self[0].report(new IllegalStateException("première"));
        assertEquals(1, seen.size());
        assertEquals(2, journal.size(), "la seconde est quand même journalisée");
    }

    @Test
    @DisplayName("Tant que le dialogue n'est pas fermé, les erreurs suivantes sont seulement journalisées")
    void dialogueOuvert() {
        List<Runnable> pending = new ArrayList<>();
        ErrorReporter.Display later = (title, message, closed) -> {
            shown.add(new Shown(title, message));
            pending.add(closed);   // l'utilisateur n'a pas encore cliqué OK
        };
        ErrorReporter r = new ErrorReporter(messages, new FakeLogger(journal), later, clock);
        r.report(new IllegalStateException("a"));
        r.report(new IllegalArgumentException("b"));
        assertEquals(1, shown.size());
        pending.get(0).run();
        r.report(new IllegalArgumentException("c"));
        assertEquals(2, shown.size(), "après fermeture, une nouvelle erreur s'affiche");
    }

    @Test
    @DisplayName("La même erreur imprévue en rafale (< 5 s) ne rouvre pas le dialogue en boucle")
    void rafale() {
        Supplier<IllegalStateException> sameBug = () -> new IllegalStateException("dessin");
        reporter.report(sameBug.get());
        clock.advance(Duration.ofSeconds(1));
        reporter.report(sameBug.get());
        assertEquals(1, shown.size());
        assertEquals(2, journal.size());
        clock.advance(Duration.ofSeconds(6));
        reporter.report(sameBug.get());
        assertEquals(2, shown.size(), "passé 5 s, elle s'affiche de nouveau");
    }

    @Test
    @DisplayName("Si l'affichage lui-même échoue, report() ne lève rien et l'échec est journalisé")
    void affichageEnPanne() {
        ErrorReporter.Display broken = (title, message, closed) -> {
            throw new IllegalStateException("pas de fenêtre");
        };
        ErrorReporter r = new ErrorReporter(messages, new FakeLogger(journal), broken, clock);
        assertDoesNotThrow(() -> r.report(new IllegalStateException("x")));
        assertEquals(2, journal.size());
        assertDoesNotThrow(() -> r.report(new IllegalArgumentException("y")), "et le suivant n'est pas bloqué");
    }

    @Test
    @DisplayName("Une Error grave (mémoire saturée) est traitée sans lever d'exception")
    void errorGrave() {
        assertDoesNotThrow(() -> reporter.report(new OutOfMemoryError("Java heap space")));
        assertEquals(messages.unexpected(), shown.get(0).message());
    }

    // ================================================================== doublures

    static final class FakeLogger implements System.Logger {
        private final List<Logged> lines;

        FakeLogger(List<Logged> lines) {
            this.lines = lines;
        }

        @Override public String getName() { return "test"; }
        @Override public boolean isLoggable(Level level) { return true; }
        @Override public void log(Level level, ResourceBundle bundle, String msg, Throwable thrown) {
            lines.add(new Logged(level, msg, thrown));
        }
        @Override public void log(Level level, ResourceBundle bundle, String format, Object... params) {
            lines.add(new Logged(level, format, null));
        }
    }

    static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant start) {
            now = start;
        }

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
