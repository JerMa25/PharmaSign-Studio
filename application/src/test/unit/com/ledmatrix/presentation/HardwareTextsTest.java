package com.ledmatrix.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        assertEquals("U4 + U5\u00A0: 2 × 8\u202F192 octets", HardwareTexts.size(TEAM));
        assertEquals("Les 2 fichiers à programmer\u00A0: EPROM U4, EPROM U5.", HardwareTexts.header(TEAM));
    }

    @Test
    @DisplayName("Autre montage : une seule mémoire, textes au singulier")
    void autreMontage() {
        assertEquals("ROM", HardwareTexts.names(OTHER));
        assertEquals("_ROM.bin", HardwareTexts.suffixes(OTHER));
        assertEquals("ROM\u00A0: 64 octets", HardwareTexts.size(OTHER));
        assertEquals("Le fichier à programmer\u00A0: EPROM unique.", HardwareTexts.header(OTHER));
    }

    @Test
    @DisplayName("TC-53 : montage à une EPROM : défilement étalé, positions tenues plusieurs images")
    void defilementEtale() {
        var single = new SingleEpromPanelAdapter();
        assertEquals("U7\u00A0: 8\u202F192 octets", HardwareTexts.size(single.profile()));
        assertEquals("Motif\u00A0: 1 × 35      Panneau du montage\u00A0: 16 × 16\nLe motif défile de droite à gauche en 51 positions, "
                + "chacune tenue 2 à 3 images\u00A0: un passage dure 128 images, soit toute la mémoire lue.",
                HardwareTexts.describe(1, 35, single.adapt(new BinaryRepresentation(new byte[5], 1, 35, 5))));
        assertEquals("Motif\u00A0: 1 × 48      Panneau du montage\u00A0: 16 × 16\nLe motif défile de droite à gauche en 64 positions, "
                + "chacune tenue 2 images\u00A0: un passage dure 128 images, soit toute la mémoire lue.",
                HardwareTexts.describe(1, 48, single.adapt(new BinaryRepresentation(new byte[6], 1, 48, 6))));
    }

    @Test
    @DisplayName("Résumé : image fixe, plein panneau, défilement")
    void resume() {
        var team = new TwoEpromPanelAdapter();
        assertEquals("Motif\u00A0: 1 × 8      Panneau du montage\u00A0: 16 × 16\nImage fixe, placée en haut à gauche du panneau.",
                HardwareTexts.describe(1, 8, team.adapt(new BinaryRepresentation(new byte[1], 1, 8, 1))));
        assertEquals("Motif\u00A0: 16 × 16      Panneau du montage\u00A0: 16 × 16\nImage fixe.",
                HardwareTexts.describe(16, 16, team.adapt(new BinaryRepresentation(new byte[32], 16, 16, 2))));
        assertEquals("Motif\u00A0: 1 × 20      Panneau du montage\u00A0: 16 × 16\nLe motif défile de droite à gauche, une colonne "
                + "par image\u00A0: un passage dure 36 images, répété 7 fois dans les 256 images lues.",
                HardwareTexts.describe(1, 20, team.adapt(new BinaryRepresentation(new byte[3], 1, 20, 3))));
        assertEquals("Motif\u00A0: 8 × 32      Panneau du montage\u00A0: 8 × 32\nImage fixe.",
                HardwareTexts.describe(8, 32, new OtherPanelAdapter().adapt(new BinaryRepresentation(new byte[32], 8, 32, 4))));
    }

    @Test
    @DisplayName("Vitesse : étapes, images par étape, cycle, répétitions, reste éteint et durée en secondes")
    void vitesse() {
        var two = new com.ledmatrix.domain.TwoEpromPanelAdapter();
        var image = new BinaryRepresentation(new byte[32], 16, 16, 2);
        var out = com.ledmatrix.domain.PlaybackComposer.compose(two, java.util.List.of(image, image), 3);
        assertEquals("2 étapes, chacune tenue 3 images\u00A0: un cycle dure 6 images, répété 42 fois dans les 256 images lues, "
                + "puis 4 images éteintes. Soit environ 0,15\u00A0s par étape et 0,31\u00A0s par cycle.",
                HardwareTexts.speed(out));
    }

    @Test
    @DisplayName("Durées : millisecondes sous la seconde, secondes au-delà ; résumé court de la vitesse")
    void durees() {
        assertEquals("50,9\u00A0ms", HardwareTexts.duration(TEAM.imageDuration().orElseThrow()));
        assertEquals("400\u00A0ms", HardwareTexts.duration(java.time.Duration.ofMillis(400)));
        assertEquals("13,02\u00A0s", HardwareTexts.duration(TEAM.imageDuration().orElseThrow().multipliedBy(256)));
        var image = new BinaryRepresentation(new byte[32], 16, 16, 2);
        var known = com.ledmatrix.domain.PlaybackComposer.compose(new TwoEpromPanelAdapter(), java.util.List.of(image, image), 8);
        assertEquals("407\u00A0ms par étape · 814\u00A0ms par cycle", HardwareTexts.speedShort(known));
        var unknown = com.ledmatrix.domain.PlaybackComposer.compose(new SingleEpromPanelAdapter(), java.util.List.of(image, image), 64);
        assertEquals("2 étapes · cycle de 128 images", HardwareTexts.speedShort(unknown));
    }

    @Test
    @DisplayName("Vitesse sur un montage d'horloge inconnue : pas de secondes inventées")
    void vitesseSansHorloge() {
        var single = new com.ledmatrix.domain.SingleEpromPanelAdapter();
        var image = new BinaryRepresentation(new byte[32], 16, 16, 2);
        var out = com.ledmatrix.domain.PlaybackComposer.compose(single, java.util.List.of(image), 128);
        assertTrue(HardwareTexts.speed(out).endsWith("Durée en secondes inconnue pour ce montage\u00A0: elle dépend de son horloge."));
    }
}
