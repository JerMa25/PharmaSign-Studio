package com.ledmatrix.domain;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/**
 * FAUX montage, pour les tests seulement : il prouve que l'export et l'interface ne connaissent pas
 * le montage de l'équipe. Il est volontairement différent : panneau 8 × 32, UNE seule mémoire de
 * 64 octets, une LIGNE par groupe de 4 octets (bit 7 à gauche), pas de défilement.
 */
public final class OtherPanelAdapter implements HardwareAdapter {

    private static final HardwareProfile PROFILE = new HardwareProfile("Panneau d'essai", 8, 32, 32,
            List.of(new HardwareMemory("ROM", "C1-C32", "EPROM unique")), 64, 2, 1,
            IntStream.range(0, 32).mapToObj(a -> "L" + (a / 4 + 1) + ", C" + (a % 4 * 8 + 1) + "-C" + (a % 4 * 8 + 8)).toList(),
            "Une ligne du panneau par groupe de 4 octets.");

    @Override
    public HardwareProfile profile() {
        return PROFILE;
    }

    @Override
    public HardwareAdaptedOutput adapt(BinaryRepresentation logical) {
        byte[] rom = new byte[64];
        byte[] payload = logical.payload();
        for (int row = 0; row < logical.rows(); row++) {
            System.arraycopy(payload, row * logical.bytesPerRow(), rom, row * 4, logical.bytesPerRow());
        }
        System.arraycopy(Arrays.copyOf(rom, 32), 0, rom, 32, 32);
        return new HardwareAdaptedOutput(PROFILE, List.of(rom), 1, 2);
    }
}
