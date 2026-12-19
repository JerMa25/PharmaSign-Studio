package com.ledmatrix.presentation;

import com.ledmatrix.domain.AnimationEffect;
import com.ledmatrix.domain.HardwareAdaptedOutput;
import com.ledmatrix.domain.HardwareMemory;
import com.ledmatrix.domain.HardwareProfile;
import java.util.stream.Collectors;

/** Textes de l'étape 3 et du dialogue d'export, construits à partir du profil du montage (sans JavaFX, testés). */
final class HardwareTexts {

    private HardwareTexts() {
    }

    /** « U4, U5 ». */
    static String names(HardwareProfile p) {
        return p.memories().stream().map(HardwareMemory::name).collect(Collectors.joining(", "));
    }

    /** « _U4.bin + _U5.bin ». */
    static String suffixes(HardwareProfile p) {
        return p.memories().stream().map(m -> "_" + m.name() + ".bin").collect(Collectors.joining(" + "));
    }

    /** « U4 + U5 : 2 × 8 192 octets ». */
    static String size(HardwareProfile p) {
        int n = p.memories().size();
        return p.memories().stream().map(HardwareMemory::name).collect(Collectors.joining(" + "))
                + " : " + (n > 1 ? n + " × " : "") + thousands(p.bytesPerMemory()) + " octets";
    }

    /** « Les 2 fichiers à programmer : EPROM U4, EPROM U5. » */
    static String header(HardwareProfile p) {
        int n = p.memories().size();
        return (n > 1 ? "Les " + n + " fichiers" : "Le fichier") + " à programmer : "
                + p.memories().stream().map(HardwareMemory::component).collect(Collectors.joining(", ")) + ".";
    }

    /** Taille du motif et du panneau. */
    static String sizes(int rows, int columns, HardwareProfile p) {
        return "Motif : " + rows + " × " + columns + "      Panneau du montage : " + p.panelRows() + " × " + p.panelColumns();
    }

    /** Résumé : taille du motif, place sur le panneau, et défilement éventuel. */
    static String describe(int rows, int columns, HardwareAdaptedOutput output) {
        HardwareProfile p = output.profile();
        String size = sizes(rows, columns, p);
        if (output.scrolling()) {
            return size + "\nLe motif est plus large que le panneau : il défile de droite à gauche, en boucle.";
        }
        boolean full = rows == p.panelRows() && columns == p.panelColumns();
        return size + (full ? "\nImage fixe." : "\nImage fixe, centrée sur le panneau.");
    }

    /** Résumé d'une animation : nombre d'images et partage de la mémoire lue. */
    static String describeAnimation(int rows, int columns, AnimationEffect effect, HardwareAdaptedOutput output) {
        if (output.steps() == output.profile().imagesRead()) {   // boucle longue : l'animation s'y répète
            return sizes(rows, columns, output.profile()) + "\nAnimation « " + effect.label() + " » : répétée sur les "
                    + output.steps() + " images lues par le montage, puis la boucle recommence.";
        }
        return sizes(rows, columns, output.profile()) + "\nAnimation « " + effect.label() + " » : "
                + output.steps() + " images, réparties sur les " + output.profile().imagesRead()
                + " écrans lus par le montage, puis elle recommence.";
    }

    /** Résumé de plusieurs animations dans le même fichier. */
    static String describeSequence(int animations, HardwareProfile p) {
        return animations + " animations à la suite, réparties sur les " + p.imagesRead()
                + " écrans lus par le montage, puis la boucle recommence.";
    }

    /** 8192 → « 8 192 » (espace fine insécable). */
    static String thousands(int n) {
        return String.format("%,d", n).replace(',', '\u202F').replace('\u00A0', '\u202F');
    }
}
