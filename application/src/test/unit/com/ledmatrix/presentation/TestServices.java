package com.ledmatrix.presentation;

import com.ledmatrix.application.port.BinaryFileWriterPort;
import com.ledmatrix.application.port.PatternCatalogPort;
import com.ledmatrix.application.port.ProjectRepositoryPort;
import com.ledmatrix.application.port.RecentProject;
import com.ledmatrix.application.port.RecentProjectsPort;
import com.ledmatrix.application.usecase.BrowsePatternLibraryUseCase;
import com.ledmatrix.application.usecase.ConvertTextToPatternUseCase;
import com.ledmatrix.application.usecase.LoadPatternUseCase;
import com.ledmatrix.application.usecase.RecentProjectsUseCase;
import com.ledmatrix.application.usecase.ConfigureMatrixUseCase;
import com.ledmatrix.application.usecase.CreateOrEditPatternUseCase;
import com.ledmatrix.application.usecase.ExportBinaryUseCase;
import com.ledmatrix.domain.HardwareAdapter;
import com.ledmatrix.domain.TwoEpromPanelAdapter;
import com.ledmatrix.application.usecase.GenerateBinaryUseCase;
import com.ledmatrix.application.usecase.OpenProjectUseCase;
import com.ledmatrix.application.usecase.SaveProjectUseCase;
import com.ledmatrix.application.validation.DimensionValidator;
import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.MatrixLimits;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.BinaryRepresentation;
import com.ledmatrix.domain.CellState;
import com.ledmatrix.domain.LogicalBinaryEncoder;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.MatrixConfigurationService;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternOrigin;
import com.ledmatrix.domain.PatternCategory;
import com.ledmatrix.domain.PatternService;
import com.ledmatrix.domain.PatternSummary;
import com.ledmatrix.domain.Project;
import com.ledmatrix.domain.TextPatternConverterImpl;
import com.ledmatrix.infrastructure.ResourceGlyphCatalog;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Services de test du modèle de présentation : faux ports (disque, bibliothèque, préférences) et
 * faux services simples ; le texte utilise le vrai convertisseur et la vraie police.
 */
final class TestServices {

    private static final ResourceGlyphCatalog FONT = new ResourceGlyphCatalog();

    final Map<Path, Project> disk = new HashMap<>();

    /** Pannes simulées (tests de robustesse) : au-delà de ce nombre de cellules changées, panne. */
    int cellChangesBeforeFailure = Integer.MAX_VALUE;
    boolean clearFails;
    boolean recentStorageFails;
    final Map<Path, byte[]> exported = new HashMap<>();

    private final MatrixConfigurationService matrixService = new MatrixConfigurationService() {
        @Override public MatrixConfiguration configure(int rows, int columns) { return new MatrixConfiguration(rows, columns); }
        @Override public boolean isSupported(int rows, int columns) { return true; }
    };

    private final PatternService patternService = new PatternService() {
        @Override public Pattern createEmpty(MatrixConfiguration config) {
            return new Pattern(UUID.randomUUID(), "Sans titre", PatternOrigin.GRAPHICAL, config, null);
        }
        @Override public Pattern setCellState(Pattern p, int row, int column, CellState state) {
            if (cellChangesBeforeFailure-- <= 0) {
                throw new IllegalStateException("panne simulée");
            }
            p.setCellState(row, column, state);
            return p;
        }
        @Override public Pattern clear(Pattern p) {
            if (clearFails) {
                throw new IllegalStateException("panne simulée");
            }
            p.clear();
            return p;
        }
    };

    /** Convention du SDD § 5.1, réécrite ici pour que le test ne dépende pas du moteur provisoire. */
    private final LogicalBinaryEncoder encoder = p -> {
        int rows = p.matrixConfiguration().rows(), cols = p.matrixConfiguration().columns(), w = (cols + 7) / 8;
        byte[] out = new byte[rows * w];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (p.cellAt(r, c).isOn()) {
                    out[r * w + c / 8] |= (byte) (0x80 >>> (c % 8));
                }
            }
        }
        return new BinaryRepresentation(out, rows, cols, w);
    };

    private final ProjectRepositoryPort repository = new ProjectRepositoryPort() {
        @Override public void save(Project project, Path destination) { disk.put(destination, project); }
        @Override public Project load(Path source) {
            Project p = disk.get(source);
            if (p == null) {
                throw new OperationException(OperationError.of(ErrorCode.FILE_NOT_FOUND, "name", source.getFileName().toString()));
            }
            return p;
        }
    };

    private final BinaryFileWriterPort writer = (destination, data) -> exported.put(destination, data.clone());

    /** Bibliothèque de test : « petit » 2 × 2 tout allumé ; « grand » 10 × 10 avec la 5e ligne allumée. */
    private final PatternCatalogPort catalog = new PatternCatalogPort() {
        @Override public List<PatternCategory> findCategories() {
            return List.of(new PatternCategory("test", "Test", null));
        }
        @Override public List<PatternSummary> findByCategory(String id) {
            return id.equals("test") ? List.of(new PatternSummary("test/petit", "Petit", "test"),
                    new PatternSummary("test/grand", "Grand", "test")) : List.of();
        }
        @Override public Optional<Pattern> findById(String id) {
            return switch (id) {
                case "test/petit" -> Optional.of(filled(2, 2, (r, c) -> true, "Petit"));
                case "test/grand" -> Optional.of(filled(10, 10, (r, c) -> r == 4, "Grand"));
                default -> Optional.empty();
            };
        }
    };

    final List<RecentProject> recent = new ArrayList<>();
    private final RecentProjectsPort recentPort = new RecentProjectsPort() {
        @Override public List<RecentProject> load() { return List.copyOf(recent); }
        @Override public void store(List<RecentProject> projects) {
            if (recentStorageFails) {
                throw new IllegalStateException("panne simulée des préférences");
            }
            recent.clear();
            recent.addAll(projects);
        }
    };

    interface CellRule {
        boolean on(int r, int c);
    }

    static Pattern filled(int rows, int cols, CellRule rule, String name) {
        Pattern p = new Pattern(UUID.randomUUID(), name, PatternOrigin.PREDEFINED, new MatrixConfiguration(rows, cols), null);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (rule.on(r, c)) {
                    p.setCellState(r, c, CellState.ON);
                }
            }
        }
        return p;
    }

    ApplicationServices services() {
        return services(List.of(new TwoEpromPanelAdapter()));
    }

    /** Mêmes doublures, avec les montages proposés à l'export (le premier est choisi au départ). */
    ApplicationServices services(List<HardwareAdapter> montages) {
        return new ApplicationServices(
                new ConfigureMatrixUseCase(matrixService, new DimensionValidator(MatrixLimits.PROVISIONAL)),
                new CreateOrEditPatternUseCase(patternService),
                new GenerateBinaryUseCase(encoder),
                new SaveProjectUseCase(repository),
                new OpenProjectUseCase(repository),
                new ExportBinaryUseCase(writer, montages),
                new ConvertTextToPatternUseCase(new TextPatternConverterImpl(FONT), FONT, MatrixLimits.PROVISIONAL),
                new BrowsePatternLibraryUseCase(catalog),
                new LoadPatternUseCase(catalog),
                new RecentProjectsUseCase(recentPort),
                new DimensionValidator(MatrixLimits.PROVISIONAL),
                MatrixLimits.PROVISIONAL);
    }
}
