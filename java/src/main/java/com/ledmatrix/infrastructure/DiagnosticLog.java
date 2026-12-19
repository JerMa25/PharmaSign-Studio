package com.ledmatrix.infrastructure;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Journal de diagnostic local (SDD § 4.3 « Journalisation » : « messages d'erreur et informations
 * d'exécution utiles au diagnostic » ; pas de journal d'audit).
 *
 * <p>Les avertissements et erreurs de l'application ({@code com.ledmatrix.*}) sont écrits dans
 * {@code erreurs-0.log}, avec leur trace complète. L'utilisateur ne voit jamais ces traces (SDD
 * § 4.3.1) ; elles servent à corriger un défaut. Taille bornée : 2 fichiers de 512 Kio au plus
 * (le plus ancien est écrasé). Le fichier reste sur le poste : rien n'est envoyé nulle part.</p>
 *
 * <p>Outil : {@code java.util.logging}, inclus dans le JDK (aucune dépendance ajoutée).</p>
 */
public final class DiagnosticLog implements AutoCloseable {

    static final int MAX_BYTES = 512 * 1024;
    static final int FILE_COUNT = 2;
    private static final String APPLICATION_LOGGER = "com.ledmatrix";

    private final Logger logger;   // référence forte : sinon le Logger (et son fichier) peut être oublié
    private final FileHandler handler;

    private DiagnosticLog(Logger logger, FileHandler handler) {
        this.logger = logger;
        this.handler = handler;
    }

    /** Le journal dans {@code ~/.pharmasign/}, à côté des projets récents. */
    public static Optional<DiagnosticLog> inUserHome() {
        return install(Path.of(System.getProperty("user.home"), JsonRecentProjects.FOLDER));
    }

    /**
     * Branche le journal sur {@code directory}. Si c'est impossible (dossier interdit en écriture,
     * disque plein…), l'application fonctionne sans journal : renvoie vide, ne lève rien.
     */
    public static Optional<DiagnosticLog> install(Path directory) {
        try {
            Files.createDirectories(directory);
            FileHandler handler = new FileHandler(directory.resolve("erreurs-%g.log").toString(), MAX_BYTES, FILE_COUNT, true);
            handler.setEncoding("UTF-8");
            handler.setFormatter(new SimpleFormatter());
            handler.setLevel(Level.WARNING);
            Logger logger = Logger.getLogger(APPLICATION_LOGGER);
            logger.addHandler(handler);
            return Optional.of(new DiagnosticLog(logger, handler));
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    @Override
    public void close() {
        logger.removeHandler(handler);
        handler.close();
    }
}
