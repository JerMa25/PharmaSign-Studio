package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ledmatrix.domain.BinaryRepresentation;
import com.ledmatrix.domain.HardwareAdaptedOutput;
import com.ledmatrix.domain.OtherPanelAdapter;
import com.ledmatrix.domain.TwoEpromPanelAdapter;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le texte du tableau « Données binaires » : depuis le 15 déc., les octets réellement exportés
 * pour le montage, une ligne par adresse de l'image affichée (16 lignes), U4 et U5 côte à côte.
 */
class BinaryRowsTest {

    /** Vecteur du SDD 3 × 5 « 11001 / 01100 / 10111 », adapté au montage. */
    private static HardwareAdaptedOutput sdd() {
        return new TwoEpromPanelAdapter().adapt(new BinaryRepresentation(new byte[] {(byte) 0xC8, 0x60, (byte) 0xB8}, 3, 5, 1));
    }

    @Test
    @DisplayName("16 lignes par image ; adresse, octet de U4, octet de U5, LED concernées")
    void imageFixe() {
        List<MainView.BinaryRow> rows = BinaryRows.of(sdd(), 0);
        assertEquals(16, rows.size());
        assertEquals(new MainView.BinaryRow("0x0000", List.of("00000101  0x05", "00000000  0x00"), "C1 et C9, L1-L8"), rows.get(0));
        assertEquals(new MainView.BinaryRow("0x0004", List.of("00000101  0x05", "00000000  0x00"), "C5 et C13, L1-L8"), rows.get(4));
        assertEquals(new MainView.BinaryRow("0x0008", List.of("00000000  0x00", "00000000  0x00"), "C1 et C9, L9-L16"), rows.get(8));
        assertEquals("C8 et C16, L9-L16", rows.get(15).leds());
    }

    @Test
    @DisplayName("Image 3 : adresses à partir de 3 × 16 = 0x0030")
    void adressesDeLImage() {
        assertEquals("0x0030", BinaryRows.of(sdd(), 3).getFirst().address());
        assertEquals("0x003F", BinaryRows.of(sdd(), 3).getLast().address());
    }

    @Test
    @DisplayName("Tous les octets de 0x00 à 0xFF s'écrivent sur 8 bits puis 2 chiffres hexadécimaux majuscules")
    void tousLesOctets() {
        for (int b = 0; b < 256; b++) {
            assertEquals(String.format("%8s", Integer.toBinaryString(b)).replace(' ', '0') + String.format("  0x%02X", b),
                    BinaryRows.cell(b));
        }
    }

    @Test
    @DisplayName("TC-52 : un autre montage donne ses propres lignes (32 adresses, une seule mémoire, ses libellés)")
    void autreMontage() {
        HardwareAdaptedOutput out = new OtherPanelAdapter().adapt(
                new BinaryRepresentation(new byte[] {(byte) 0xC8, 0x60, (byte) 0xB8}, 3, 5, 1));
        List<MainView.BinaryRow> rows = BinaryRows.of(out, 0);
        assertEquals(32, rows.size());
        assertEquals(new MainView.BinaryRow("0x0004", List.of("01100000  0x60"), "L2, C1-C8"), rows.get(4));
    }
}
