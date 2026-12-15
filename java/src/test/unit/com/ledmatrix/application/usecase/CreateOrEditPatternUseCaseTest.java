package com.ledmatrix.application.usecase;

import com.ledmatrix.domain.CellState;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternOrigin;
import com.ledmatrix.domain.PatternService;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** OS-02 / FR-07 à FR-10 : CreateOrEditPatternUseCase avec un FAUX PatternService (TC-40). */
class CreateOrEditPatternUseCaseTest {

    /** Faux service : il note les appels et fait le travail minimal sur le motif provisoire. */
    private static final class FakeService implements PatternService {
        final List<String> calls = new ArrayList<>();

        @Override
        public Pattern createEmpty(MatrixConfiguration config) {
            calls.add("createEmpty " + config.rows() + "x" + config.columns());
            return new Pattern(UUID.randomUUID(), "Sans titre", PatternOrigin.GRAPHICAL, config, null);
        }

        @Override
        public Pattern setCellState(Pattern pattern, int row, int column, CellState state) {
            calls.add("setCellState " + row + "," + column + " " + state);
            pattern.setCellState(row, column, state);
            return pattern;
        }

        @Override
        public Pattern clear(Pattern pattern) {
            calls.add("clear");
            pattern.clear();
            return pattern;
        }
    }

    private final FakeService service = new FakeService();
    private final CreateOrEditPatternUseCase useCase = new CreateOrEditPatternUseCase(service);

    @Test
    @DisplayName("FR-07 : create délègue à createEmpty et renvoie un motif tout éteint")
    void creer() {
        Pattern p = useCase.create(new MatrixConfiguration(8, 8));
        assertEquals(List.of("createEmpty 8x8"), service.calls);
        assertFalse(p.cellAt(0, 0).isOn());
    }

    @Test
    @DisplayName("FR-08 : changeCellState délègue au service et renvoie le motif à jour")
    void changerUneCellule() {
        Pattern p = useCase.create(new MatrixConfiguration(3, 5));
        Pattern updated = useCase.changeCellState(p, 2, 4, CellState.ON);
        assertTrue(updated.cellAt(2, 4).isOn());
        assertEquals("setCellState 2,4 ON", service.calls.get(1));
    }

    @Test
    @DisplayName("FR-10 : clear délègue au service")
    void effacer() {
        Pattern p = Fixtures.sdd3x5();
        Pattern cleared = useCase.clear(p);
        assertEquals(List.of("clear"), service.calls);
        assertFalse(cleared.cellAt(0, 0).isOn());
    }

    @Test
    @DisplayName("Cellule hors de la grille : IndexOutOfBoundsException, service jamais appelé")
    void horsGrille() {
        Pattern p = Fixtures.sdd3x5();
        assertThrows(IndexOutOfBoundsException.class, () -> useCase.changeCellState(p, 3, 0, CellState.ON));
        assertThrows(IndexOutOfBoundsException.class, () -> useCase.changeCellState(p, 0, -1, CellState.ON));
        assertEquals(List.of(), service.calls);
    }

    @Test
    @DisplayName("Paramètres absents : NullPointerException, service jamais appelé")
    void parametresNull() {
        assertThrows(NullPointerException.class, () -> useCase.create(null));
        assertThrows(NullPointerException.class, () -> useCase.changeCellState(null, 0, 0, CellState.ON));
        assertThrows(NullPointerException.class, () -> useCase.changeCellState(Fixtures.sdd3x5(), 0, 0, null));
        assertThrows(NullPointerException.class, () -> useCase.clear(null));
        assertEquals(List.of(), service.calls);
    }
}
