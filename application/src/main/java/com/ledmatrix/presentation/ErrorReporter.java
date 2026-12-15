package com.ledmatrix.presentation;

import com.ledmatrix.application.validation.ErrorMessages;
import com.ledmatrix.application.validation.OperationException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Dernier filet de sécurité de l'interface (SRS PR-07 : pas d'arrêt inattendu). Toute erreur qui
 * remonte d'une action passe ici :
 * <ul>
 *   <li>erreur PRÉVUE ({@link OperationException}, même emballée) : son message MSG-xx ;</li>
 *   <li>erreur IMPRÉVUE (défaut du programme) : le message générique de C12, sans classe, ni
 *       chemin, ni trace (SDD § 4.3.1), et la trace complète au journal de diagnostic
 *       (SDD § 4.3, « Journalisation »).</li>
 * </ul>
 * Deux protections évitent qu'une erreur répétée rende la fenêtre inutilisable : un seul dialogue
 * à la fois, et la même erreur imprévue n'est pas réaffichée avant {@link #REPEAT_WINDOW}.
 *
 * <p>Sans JavaFX : l'affichage est injecté ({@link Display}), ce qui permet de tester sans fenêtre.</p>
 */
public final class ErrorReporter {

    /** Délai pendant lequel la même erreur imprévue n'est plus réaffichée (seulement journalisée). */
    static final Duration REPEAT_WINDOW = Duration.ofSeconds(5);

    /** Montre un message à l'utilisateur, puis appelle {@code closed} quand il a fermé le dialogue. */
    @FunctionalInterface
    public interface Display {
        void show(String title, String message, Runnable closed);
    }

    private final ErrorMessages messages;
    private final System.Logger log;
    private final Display display;
    private final Clock clock;

    private boolean showing;
    private String lastSignature;
    private Instant lastShownAt = Instant.MIN;

    public ErrorReporter(ErrorMessages messages, System.Logger log, Display display, Clock clock) {
        this.messages = Objects.requireNonNull(messages);
        this.log = Objects.requireNonNull(log);
        this.display = Objects.requireNonNull(display);
        this.clock = Objects.requireNonNull(clock);
    }

    /** Traite une erreur ; ne lève JAMAIS d'exception (sinon le filet aurait lui-même un trou). */
    public void report(Throwable error) {
        try {
            OperationException expected = findExpected(error);
            if (expected != null) {
                show(Texts.get("dialog.operationImpossible"), messages.message(expected.error()));
                return;
            }
            log.log(System.Logger.Level.ERROR, "Erreur inattendue", error);
            String signature = signature(error);
            Instant now = clock.instant();
            if (signature.equals(lastSignature) && now.isBefore(lastShownAt.plus(REPEAT_WINDOW))) {
                return;   // même erreur en rafale (par exemple à chaque redessin) : journal seulement
            }
            if (show(Texts.get("dialog.unexpectedError"), messages.unexpected())) {
                lastSignature = signature;
                lastShownAt = now;
            }
        } catch (Throwable reportFailure) {
            // Ne pas laisser l'affichage d'une erreur en provoquer une autre.
            safeLog("Impossible d'afficher une erreur", reportFailure);
        }
    }

    /** Ouvre le dialogue sauf s'il y en a déjà un ; renvoie vrai si le message a été montré. */
    private boolean show(String title, String message) {
        if (showing) {
            return false;
        }
        showing = true;
        try {
            display.show(title, message, () -> showing = false);
            return true;
        } catch (RuntimeException e) {
            showing = false;
            throw e;
        }
    }

    /** Cherche une erreur prévue dans la chaîne des causes (au plus 10 niveaux, contre les boucles). */
    private static OperationException findExpected(Throwable error) {
        Throwable t = error;
        for (int depth = 0; t != null && depth < 10; depth++, t = t.getCause()) {
            if (t instanceof OperationException expected) {
                return expected;
            }
        }
        return null;
    }

    /** « Même erreur » = même type et même endroit du code (1re ligne de la pile). */
    private static String signature(Throwable error) {
        StackTraceElement[] stack = error.getStackTrace();
        return error.getClass().getName() + (stack.length > 0 ? "@" + stack[0] : "");
    }

    private void safeLog(String message, Throwable error) {
        try {
            log.log(System.Logger.Level.ERROR, message, error);
        } catch (Throwable ignored) {
            // Rien de plus à faire : le journal lui-même est en panne.
        }
    }
}
