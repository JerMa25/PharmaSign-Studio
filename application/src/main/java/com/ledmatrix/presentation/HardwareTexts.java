package com.ledmatrix.presentation;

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
        if (output.scrolling() && output.steps() < output.cycleImages()) {
            int least = output.cycleImages() / output.steps();
            boolean even = output.cycleImages() % output.steps() == 0;
            return size + "\nLe motif défile de droite à gauche en " + output.steps() + " positions, chacune tenue "
                    + least + (even ? "" : " à " + (least + 1)) + " images : un passage dure " + output.cycleImages()
                    + " images, soit toute la mémoire lue.";
        }
        if (output.scrolling()) {
            return size + "\nLe motif défile de droite à gauche, une colonne par image : un passage dure "
                    + output.cycleImages() + " images, répété " + output.repetitions() + " fois dans les "
                    + p.imagesRead() + " images lues.";
        }
        boolean full = rows == p.panelRows() && columns == p.panelColumns();
        return size + (full ? "\nImage fixe." : "\nImage fixe, placée en haut à gauche du panneau.");
    }

    /**
     * Vitesse d'une animation ou d'un défilement réglé : « 4 étapes, chacune tenue 3 images : un cycle
     * dure 12 images, répété 21 fois dans les 256 images lues, puis 4 images éteintes. » Avec la durée
     * en secondes si l'horloge du montage est connue.
     */
    static String speed(HardwareAdaptedOutput output) {
        HardwareProfile p = output.profile();
        int steps = output.steps(), hold = output.cycleImages() / Math.max(1, steps);
        int rest = p.imagesRead() - output.repetitions() * output.cycleImages();
        StringBuilder text = new StringBuilder()
                .append(steps).append(steps > 1 ? " étapes, chacune tenue " : " étape, tenue ")
                .append(hold).append(hold > 1 ? " images" : " image")
                .append(" : un cycle dure ").append(output.cycleImages()).append(" images, répété ")
                .append(output.repetitions()).append(" fois dans les ").append(p.imagesRead()).append(" images lues");
        if (rest > 0) {
            text.append(", puis ").append(rest).append(rest > 1 ? " images éteintes" : " image éteinte");
        }
        text.append('.');
        p.imageDuration().ifPresentOrElse(d -> text.append(" Soit environ ").append(seconds(d.multipliedBy(hold)))
                        .append(" par étape et ").append(seconds(d.multipliedBy(output.cycleImages()))).append(" par cycle."),
                () -> text.append(" Durée en secondes inconnue pour ce montage : elle dépend de son horloge."));
        return text.toString();
    }

    /** Résumé d'export d'une animation : tailles, nombre d'images et vitesse. */
    static String describeAnimation(int rows, int columns, int frames, HardwareAdaptedOutput output) {
        return sizes(rows, columns, output.profile()) + "\n"
                + (frames > 1 ? "Animation de " + frames + " images. " : "Défilement à vitesse réglée. ") + speed(output);
    }

    /** 0,4096 s → « 0,41 s ». */
    static String seconds(java.time.Duration d) {
        return String.format(java.util.Locale.FRANCE, "%.2f\u00A0s", d.toNanos() / 1e9);
    }

    /** 8192 → « 8 192 » (espace fine insécable). */
    static String thousands(int n) {
        return String.format("%,d", n).replace(',', '\u202F').replace('\u00A0', '\u202F');
    }
}
