package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ledmatrix.domain.BinaryRepresentation;
import com.ledmatrix.domain.HardwareProfile;
import com.ledmatrix.domain.OtherPanelAdapter;
import com.ledmatrix.domain.SingleEpromPanelAdapter;
import com.ledmatrix.domain.TwoEpromPanelAdapter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** TC-52 : les textes de l'étape 3 et du dialogue d'export viennent du profil du montage. */
class HardwareTextsTest {

    private static final HardwareProfile TEAM = new TwoEpromPanelAdapter().profile();
    private static final HardwareProfile OTHER = new OtherPanelAdapter().profile();

    @Test
    @DisplayName("Montage de l'équipe : mêmes libellés qu'avant (U4, U5)")
    void montageDeLEquipe() {
        assertEquals("U4, U5", HardwareTexts.names(TEAM));
        assertEquals("_U4.bin + _U5.bin", HardwareTexts.suffixes(TEAM));
        assertEquals("U4 + U5 : 2 × 8\u202F192 octets", HardwareTexts.size(TEAM));
        assertEquals("Les 2 fichiers à programmer : EPROM U4, EPROM U5.", HardwareTexts.header(TEAM));
    }

    @Test
    @DisplayName("Autre montage : une seule mémoire, textes au singulier")
    void autreMontage() {
        assertEquals("ROM", HardwareTexts.names(OTHER));
        assertEquals("_ROM.bin", HardwareTexts.suffixes(OTHER));
        assertEquals("ROM : 64 octets", HardwareTexts.size(OTHER));
        assertEquals("Le fichier à programmer : EPROM unique.", HardwareTexts.header(OTHER));
    }

    @Test
    @DisplayName("TC-53 : montage à une EPROM : mêmes textes, sans U4 ni U5")
    void montageUneEprom() {
        var single = new SingleEpromPanelAdapter();
        assertEquals("U7 : 8\u202F192 octets", HardwareTexts.size(single.profile()));
        assertEquals("Motif : 1 × 35      Panneau du montage : 16 × 16\nLe motif est plus large que le panneau : il défile "
                + "de droite à gauche, en boucle.",
                HardwareTexts.describe(1, 35, single.adapt(new BinaryRepresentation(new byte[5], 1, 35, 5))));
    }

    @Test
    @DisplayName("Résumé : image fixe, plein panneau, défilement")
    void resume() {
        var team = new TwoEpromPanelAdapter();
        assertEquals("Motif : 1 × 8      Panneau du montage : 16 × 16\nImage fixe, centrée sur le panneau.",
                HardwareTexts.describe(1, 8, team.adapt(new BinaryRepresentation(new byte[1], 1, 8, 1))));
        assertEquals("Motif : 16 × 16      Panneau du montage : 16 × 16\nImage fixe.",
                HardwareTexts.describe(16, 16, team.adapt(new BinaryRepresentation(new byte[32], 16, 16, 2))));
        assertEquals("Motif : 1 × 20      Panneau du montage : 16 × 16\nLe motif est plus large que le panneau : il "
                + "défile de droite à gauche, en boucle.",
                HardwareTexts.describe(1, 20, team.adapt(new BinaryRepresentation(new byte[3], 1, 20, 3))));
        assertEquals("Motif : 8 × 32      Panneau du montage : 8 × 32\nImage fixe.",
                HardwareTexts.describe(8, 32, new OtherPanelAdapter().adapt(new BinaryRepresentation(new byte[32], 8, 32, 4))));
    }
}
