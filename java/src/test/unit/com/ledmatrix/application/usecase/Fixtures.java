package com.ledmatrix.application.usecase;

import com.ledmatrix.domain.CellState;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternOrigin;
import com.ledmatrix.domain.Project;
import java.time.Instant;
import java.util.UUID;

/** Objets de test partagés : le motif 3 x 5 du SDD (11001 / 01100 / 10111). */
final class Fixtures {
    private Fixtures() {
    }

    static Pattern sdd3x5() {
        Pattern p = new Pattern(UUID.randomUUID(), "Test Pattern", PatternOrigin.GRAPHICAL, new MatrixConfiguration(3, 5), null);
        String[] rows = {"11001", "01100", "10111"};
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                p.setCellState(r, c, rows[r].charAt(c) == '1' ? CellState.ON : CellState.OFF);
            }
        }
        return p;
    }

    static Project project(String name) {
        Instant t = Instant.parse("2026-12-14T08:00:00Z");
        return new Project(UUID.randomUUID(), name, Project.CURRENT_SCHEMA_VERSION, t, t, sdd3x5());
    }
}
