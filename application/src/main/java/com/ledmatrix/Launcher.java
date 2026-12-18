package com.ledmatrix;

import com.ledmatrix.application.usecase.BrowsePatternLibraryUseCase;
import com.ledmatrix.application.usecase.ConfigureMatrixUseCase;
import com.ledmatrix.application.usecase.ConvertTextToPatternUseCase;
import com.ledmatrix.application.usecase.CreateOrEditPatternUseCase;
import com.ledmatrix.application.usecase.ExportBinaryUseCase;
import com.ledmatrix.application.usecase.GenerateBinaryUseCase;
import com.ledmatrix.application.usecase.LoadPatternUseCase;
import com.ledmatrix.application.usecase.OpenProjectUseCase;
import com.ledmatrix.application.usecase.RecentProjectsUseCase;
import com.ledmatrix.application.usecase.SaveProjectUseCase;
import com.ledmatrix.application.validation.DimensionValidator;
import com.ledmatrix.application.validation.MatrixLimits;
import com.ledmatrix.domain.LogicalBinaryEncoderImpl;
import com.ledmatrix.domain.MatrixConfigurationServiceImpl;
import com.ledmatrix.domain.PatternServiceImpl;
import com.ledmatrix.domain.TextPatternConverterImpl;
import com.ledmatrix.domain.SingleEpromPanelAdapter;
import com.ledmatrix.domain.TwoEpromPanelAdapter;
import com.ledmatrix.infrastructure.BuiltInPatternCatalog;
import com.ledmatrix.infrastructure.DiagnosticLog;
import com.ledmatrix.infrastructure.JsonProjectRepository;
import com.ledmatrix.infrastructure.JsonRecentProjects;
import com.ledmatrix.infrastructure.LocalBinaryFileWriter;
import com.ledmatrix.infrastructure.ResourceGlyphCatalog;
import com.ledmatrix.presentation.ApplicationServices;
import com.ledmatrix.presentation.LedMatrixApp;

/**
 * Classe de démarrage (« composition root ») : le SEUL endroit qui connaît toutes les couches.
 * Elle crée les adaptateurs (infrastructure) et les services (domaine), les injecte par
 * constructeur dans les cas d'utilisation (SDD : « injection par constructeurs »), puis lance
 * l'interface. Changer une implémentation ne change que cette classe.
 *
 * <p>Lancement : {@code ./mvnw javafx:run}.</p>
 */
public final class Launcher {

    static final String APPLICATION_VERSION = "0.1.0";

    /** Gardé ici pour toute la durée de l'application (sinon le journal pourrait être libéré). */
    private static java.util.Optional<DiagnosticLog> diagnostics = java.util.Optional.empty();

    private Launcher() {
    }

    static ApplicationServices assemble() {
        MatrixLimits limits = MatrixLimits.PROVISIONAL;   // UXD D-08 : 1 à 64 lignes, 1 à 256 colonnes
        var repository = new JsonProjectRepository(APPLICATION_VERSION, limits);
        var font = new ResourceGlyphCatalog();
        var library = new BuiltInPatternCatalog();
        return new ApplicationServices(
                new ConfigureMatrixUseCase(new MatrixConfigurationServiceImpl(limits.maxRows(), limits.maxColumns()),
                        new DimensionValidator(limits)),
                new CreateOrEditPatternUseCase(new PatternServiceImpl()),
                new GenerateBinaryUseCase(new LogicalBinaryEncoderImpl()),
                new SaveProjectUseCase(repository),
                new OpenProjectUseCase(repository),
                // Montages proposés à l'export ; le premier est choisi au départ. L'interface permet d'en changer.
                new ExportBinaryUseCase(new LocalBinaryFileWriter(),
                        java.util.List.of(new TwoEpromPanelAdapter(), new SingleEpromPanelAdapter())),
                new ConvertTextToPatternUseCase(new TextPatternConverterImpl(font), font, limits),
                new BrowsePatternLibraryUseCase(library),
                new LoadPatternUseCase(library),
                new RecentProjectsUseCase(JsonRecentProjects.inUserHome()),
                new DimensionValidator(limits),
                limits);
    }

    public static void main(String[] args) {
        // Journal de diagnostic d'abord, pour qu'il note aussi un échec de démarrage.
        diagnostics = DiagnosticLog.inUserHome();   // vide si impossible : l'application marche sans journal
        // Fils autres que celui de l'interface : une erreur non rattrapée est au moins journalisée.
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> System.getLogger(Launcher.class.getName())
                .log(System.Logger.Level.ERROR, "Erreur non rattrapée (" + thread.getName() + ")", error));
        LedMatrixApp.launchWith(Launcher::assemble, args);
    }
}
