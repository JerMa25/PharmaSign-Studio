package com.ledmatrix.acceptance;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ledmatrix.application.usecase.ExportBinaryUseCase;
import com.ledmatrix.application.validation.MatrixLimits;
import com.ledmatrix.domain.CellState;
import com.ledmatrix.domain.TwoEpromPanelAdapter;
import com.ledmatrix.domain.LogicalBinaryEncoderImpl;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternOrigin;
import com.ledmatrix.domain.Project;
import com.ledmatrix.infrastructure.JsonProjectRepository;
import com.ledmatrix.infrastructure.LocalBinaryFileWriter;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * TC-34 (PERF-01, PERF-04 ; seuils PROPOSÉS par l'UXD D-14, OPEN-08 non tranché), partie hors
 * interface, sur la matrice maximale 64 × 256 (SDD § 7.4 : chronométrer le moteur sur la dimension
 * maximale ; mesurer l'écriture du plus grand payload). Médiane de 21 essais après 5 de chauffe.
 * La partie interface (case changée jusqu'à l'image affichée) se mesure dans l'application.
 */
class PerformanceTest {

    @TempDir
    Path dir;

    private static final int ROWS = 64;
    private static final int COLUMNS = 256;

    private static Pattern damier() {
        Pattern p = new Pattern(UUID.randomUUID(), "damier", PatternOrigin.GRAPHICAL, new MatrixConfiguration(ROWS, COLUMNS), null);
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLUMNS; c++) {
                if ((r + c) % 2 == 0) {
                    p.setCellState(r, c, CellState.ON);
                }
            }
        }
        return p;
    }

    private static double medianMillis(Runnable action) {
        for (int i = 0; i < 5; i++) {
            action.run();
        }
        long[] t = new long[21];
        for (int i = 0; i < t.length; i++) {
            long start = System.nanoTime();
            action.run();
            t[i] = System.nanoTime() - start;
        }
        Arrays.sort(t);
        return t[t.length / 2] / 1e6;
    }

    @Test
    @DisplayName("D-14 : changer une case puis régénérer le binaire de 64 × 256 en moins de 0,1 s")
    void caseEtBinaire() {
        Pattern p = damier();
        var encoder = new LogicalBinaryEncoderImpl();
        int[] i = {0};
        double ms = medianMillis(() -> {
            int k = i[0]++;
            p.setCellState(k % ROWS, (k * 7) % COLUMNS, p.cellAt(k % ROWS, (k * 7) % COLUMNS).isOn() ? CellState.OFF : CellState.ON);
            encoder.encode(p);
        });
        assertTrue(ms < 100, "médiane " + ms + " ms");
    }

    @Test
    @DisplayName("D-14 : enregistrer puis ouvrir un .ledproj de 64 × 256 en moins de 1 s chacun")
    void enregistrerOuvrir() {
        var repo = new JsonProjectRepository("perf", MatrixLimits.PROVISIONAL);
        Path file = dir.resolve("grand.ledproj");
        Project project = new Project(UUID.randomUUID(), "grand", Project.CURRENT_SCHEMA_VERSION, Instant.now(), Instant.now(), damier());
        double save = medianMillis(() -> repo.save(project, file));
        double open = medianMillis(() -> repo.load(file));
        assertTrue(save < 1000, "enregistrer : " + save + " ms");
        assertTrue(open < 1000, "ouvrir : " + open + " ms");
    }

    @Test
    @DisplayName("D-14 : exporter les deux fichiers du montage (2 × 8 192 octets, défilement le plus long) en moins de 1 s")
    void exporter() {
        Pattern band = new Pattern(UUID.randomUUID(), "bande", PatternOrigin.TEXT, new MatrixConfiguration(16, 240), null);
        for (int c = 0; c < 240; c += 3) {
            band.setCellState(c % 16, c, CellState.ON);
        }
        var logical = new LogicalBinaryEncoderImpl().encode(band);
        var useCase = new ExportBinaryUseCase(new LocalBinaryFileWriter(), new TwoEpromPanelAdapter());
        double ms = medianMillis(() -> useCase.execute(logical, dir, "grand"));
        assertTrue(ms < 1000, "exporter : " + ms + " ms");
    }
}
