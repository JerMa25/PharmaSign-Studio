package com.ledmatrix.presentation;

import com.ledmatrix.domain.HardwareAdaptedOutput;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Texte du tableau « Données binaires » (étape 3) : les octets exportés pour le montage, une ligne
 * par adresse de l'image choisie, une colonne par mémoire. Les LED concernées viennent du profil.
 * Les 256 écritures d'un octet sont calculées une fois pour toutes.
 */
final class BinaryRows {

    private static final String[] CELL = new String[256];

    static {
        for (int b = 0; b < 256; b++) {
            CELL[b] = String.format("%8s", Integer.toBinaryString(b)).replace(' ', '0') + String.format("  0x%02X", b);
        }
    }

    private BinaryRows() {
    }

    /** Un octet : ses 8 bits (bit 7 à gauche), puis sa valeur hexadécimale. */
    static String cell(int value) {
        return CELL[value & 0xFF];
    }

    static List<MainView.BinaryRow> of(HardwareAdaptedOutput output, int image) {
        List<String> leds = output.profile().ledsByAddress();
        int memories = output.profile().memories().size();
        List<MainView.BinaryRow> out = new ArrayList<>(leds.size());
        for (int a = 0; a < leds.size(); a++) {
            int address = image * leds.size() + a;
            List<String> bytes = IntStream.range(0, memories).mapToObj(m -> cell(output.byteAt(m, address))).toList();
            out.add(new MainView.BinaryRow(String.format("0x%04X", address), bytes, leds.get(a)));
        }
        return out;
    }
}
