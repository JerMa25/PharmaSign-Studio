package com.ledmatrix.application.usecase;

import com.ledmatrix.application.validation.DimensionValidator;
import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.MatrixLimits;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.MatrixConfigurationService;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/** OS-01 / FR-01 à FR-03 : ConfigureMatrixUseCase avec un FAUX service de configuration (TC-40). */
class ConfigureMatrixUseCaseTest {

    /** Faux service : il note chaque appel et fabrique la configuration demandée. */
    private static final class FakeService implements MatrixConfigurationService {
        final List<String> calls = new ArrayList<>();

        @Override
        public MatrixConfiguration configure(int rows, int columns) {
            calls.add(rows + "x" + columns);
            return new MatrixConfiguration(rows, columns);
        }

        @Override
        public boolean isSupported(int rows, int columns) {
            return true;
        }
    }

    private final FakeService service = new FakeService();
    private final ConfigureMatrixUseCase useCase =
            new ConfigureMatrixUseCase(service, new DimensionValidator(MatrixLimits.PROVISIONAL));

    @Test
    @DisplayName("TC-01 : 8 x 8 → le service est appelé une fois et sa configuration est renvoyée")
    void nominal() {
        assertEquals(new MatrixConfiguration(8, 8), useCase.execute(8, 8));
        assertEquals(List.of("8x8"), service.calls);
    }

    @Test
    @DisplayName("TC-01 : les bornes 1 x 1 et 64 x 256 sont acceptées")
    void bornes() {
        useCase.execute(1, 1);
        useCase.execute(64, 256);
        assertEquals(List.of("1x1", "64x256"), service.calls);
    }

    @ParameterizedTest(name = "TC-02 / CA-04 : {0} x {1} → DIMENSION_OUT_OF_RANGE, service jamais appelé")
    @CsvSource({"0,8", "65,8", "8,0", "8,257", "-1,-1"})
    void horsBornes(int rows, int columns) {
        OperationException e = assertThrows(OperationException.class, () -> useCase.execute(rows, columns));
        assertEquals(ErrorCode.DIMENSION_OUT_OF_RANGE, e.code());
        assertEquals(List.of(), service.calls);
    }
}
