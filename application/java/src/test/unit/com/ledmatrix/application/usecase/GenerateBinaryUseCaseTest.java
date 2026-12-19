package com.ledmatrix.application.usecase;

import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.BinaryRepresentation;
import com.ledmatrix.domain.LogicalBinaryEncoder;
import com.ledmatrix.domain.Pattern;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TC-30, TC-38, TC-40 : GenerateBinaryUseCase avec un FAUX moteur.
 * Le faux moteur renvoie des octets écrits à l'avance : on teste le cas d'utilisation
 * (appel, contrôles, erreurs), pas l'encodage, vérifié par LogicalBinaryEncoderImplTest et (TC-28).
 */
class GenerateBinaryUseCaseTest {

    private static LogicalBinaryEncoder fakeEncoder(BinaryRepresentation answer, AtomicInteger calls) {
        return pattern -> {
            calls.incrementAndGet();
            return answer;
        };
    }

    @Test
    @DisplayName("TC-40 : le cas d'utilisation appelle le moteur une fois et renvoie son résultat contrôlé")
    void nominal() {
        AtomicInteger calls = new AtomicInteger();
        BinaryRepresentation expected = new BinaryRepresentation(new byte[] {(byte) 0xC8, 0x60, (byte) 0xB8}, 3, 5, 1);
        BinaryRepresentation result = new GenerateBinaryUseCase(fakeEncoder(expected, calls)).execute(Fixtures.sdd3x5());
        assertEquals(1, calls.get());
        assertEquals("C8 60 B8", result.toHexString());
    }

    @Test
    @DisplayName("TC-30 : le moteur renvoie une mauvaise taille → ENGINE_RESULT_INCONSISTENT")
    void moteurMauvaiseTaille() {
        BinaryRepresentation wrong = new BinaryRepresentation(new byte[] {(byte) 0xC8, 0x60}, 3, 5, 1);
        OperationException e = assertThrows(OperationException.class,
                () -> new GenerateBinaryUseCase(fakeEncoder(wrong, new AtomicInteger())).execute(Fixtures.sdd3x5()));
        assertEquals(ErrorCode.ENGINE_RESULT_INCONSISTENT, e.code());
    }

    @Test
    @DisplayName("Le moteur renvoie les dimensions d'un autre motif → ENGINE_RESULT_INCONSISTENT")
    void moteurAutresDimensions() {
        BinaryRepresentation other = new BinaryRepresentation(new byte[] {0, 0, 0, 0}, 4, 5, 1);
        OperationException e = assertThrows(OperationException.class,
                () -> new GenerateBinaryUseCase(fakeEncoder(other, new AtomicInteger())).execute(Fixtures.sdd3x5()));
        assertEquals(ErrorCode.ENGINE_RESULT_INCONSISTENT, e.code());
    }

    @Test
    @DisplayName("TC-38 : le moteur laisse un bit de remplissage à 1 → PADDING_BITS_NOT_ZERO")
    void moteurRemplissageFaux() {
        BinaryRepresentation dirty = new BinaryRepresentation(new byte[] {(byte) 0xC9, 0x60, (byte) 0xB8}, 3, 5, 1);
        OperationException e = assertThrows(OperationException.class,
                () -> new GenerateBinaryUseCase(fakeEncoder(dirty, new AtomicInteger())).execute(Fixtures.sdd3x5()));
        assertEquals(ErrorCode.PADDING_BITS_NOT_ZERO, e.code());
    }

    @Test
    @DisplayName("Le moteur renvoie null → ENGINE_RESULT_INCONSISTENT (pas de NullPointerException)")
    void moteurRenvoieNull() {
        OperationException e = assertThrows(OperationException.class,
                () -> new GenerateBinaryUseCase(fakeEncoder(null, new AtomicInteger())).execute(Fixtures.sdd3x5()));
        assertEquals(ErrorCode.ENGINE_RESULT_INCONSISTENT, e.code());
    }

    @Test
    @DisplayName("Un motif absent est une erreur de programmation : NullPointerException, moteur non appelé")
    void motifNull() {
        AtomicInteger calls = new AtomicInteger();
        assertThrows(NullPointerException.class,
                () -> new GenerateBinaryUseCase(fakeEncoder(null, calls)).execute((Pattern) null));
        assertEquals(0, calls.get());
    }
}
