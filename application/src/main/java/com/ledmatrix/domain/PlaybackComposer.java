package com.ledmatrix.domain;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Animations et vitesse de défilement, pour n'importe quel montage.
 *
 * <p>Le circuit lit ses images l'une après l'autre, à la cadence de son horloge, puis recommence :
 * la vitesse se règle donc en répétant chaque étape sur plusieurs images. Une étape est une image du
 * panneau : une image d'une animation, ou une position d'un texte qui défile.</p>
 *
 * <p>Méthode : chaque étape est d'abord adaptée par le montage comme une image fixe (qui occupe
 * alors toutes les images de la mémoire à l'identique), puis on recopie, image par image, les
 * octets de l'étape voulue. Les adaptateurs ne changent donc pas, et le rangement des octets reste
 * le leur. Le cycle (étapes × images par étape) est répété tant qu'il tient dans les images lues ;
 * les images restantes sont éteintes, comme pour le défilement des adaptateurs. Au-delà des images
 * lues, la mémoire répète le début (lignes d'adresse hautes à la masse).</p>
 */
public final class PlaybackComposer {

    private PlaybackComposer() {
    }

    /**
     * Les positions d'un texte qui défile de droite à gauche sur un panneau de {@code panelColumns}
     * colonnes : il entre par la droite et sort par la gauche, soit colonnes + panelColumns positions
     * (mêmes positions que les adaptateurs).
     */
    public static List<BinaryRepresentation> scrollSteps(BinaryRepresentation band, int panelColumns) {
        Objects.requireNonNull(band, "band");
        if (panelColumns < 1) {
            throw new IllegalArgumentException("panneau sans colonne");
        }
        List<BinaryRepresentation> steps = new ArrayList<>(band.columns() + panelColumns);
        for (int step = 0; step < band.columns() + panelColumns; step++) {
            steps.add(window(band, step - panelColumns, panelColumns));
        }
        return steps;
    }

    /**
     * La partie de la bande vue par un panneau de {@code width} colonnes dont la colonne de gauche
     * montre la colonne {@code firstColumn} de la bande (négative : le texte n'est pas encore entré).
     */
    public static BinaryRepresentation window(BinaryRepresentation band, int firstColumn, int width) {
        int bytesPerRow = (width + 7) / 8;
        byte[] source = band.payload();
        byte[] out = new byte[band.rows() * bytesPerRow];
        for (int row = 0; row < band.rows(); row++) {
            for (int x = 0; x < width; x++) {
                int column = firstColumn + x;
                if (column >= 0 && column < band.columns()
                        && (source[row * band.bytesPerRow() + column / 8] & (0x80 >>> (column % 8))) != 0) {
                    out[row * bytesPerRow + x / 8] |= (byte) (0x80 >>> (x % 8));
                }
            }
        }
        return new BinaryRepresentation(out, band.rows(), width, bytesPerRow, band.encoding());
    }

    /**
     * Bornes de la vitesse automatique d'une animation. Le plancher suit WCAG 2.2, critère 2.3.1
     * (pas plus de 3 flashs par seconde, par précaution pour les personnes photosensibles) ; le plafond
     * garde l'animation vivante ; la cible se lit sans effort.
     */
    public static final Duration MIN_AUTOMATIC_STEP = Duration.ofMillis(334);
    public static final Duration TARGET_AUTOMATIC_STEP = Duration.ofMillis(500);
    public static final Duration MAX_AUTOMATIC_STEP = Duration.ofSeconds(1);

    /**
     * Vitesse automatique : nombre d'images du circuit par étape.
     *
     * <ul>
     *   <li>Une seule étape (image fixe) : elle remplit toutes les images lues.</li>
     *   <li>Horloge connue : parmi les durées d'étape comprises entre {@link #MIN_AUTOMATIC_STEP} et
     *       {@link #MAX_AUTOMATIC_STEP}, celle qui laisse le moins d'images éteintes en fin de mémoire
     *       (pas de trou noir à chaque boucle), puis la plus proche de {@link #TARGET_AUTOMATIC_STEP}.</li>
     *   <li>Horloge inconnue, ou aucune durée dans ces bornes : chaque étape est tenue le plus longtemps
     *       possible, le cycle remplit les images lues.</li>
     * </ul>
     */
    public static int automaticImagesPerStep(HardwareProfile profile, int steps) {
        if (steps < 1) {
            throw new IllegalArgumentException("au moins une étape");
        }
        int longest = Math.max(1, profile.imagesRead() / steps);
        if (steps == 1 || profile.imageDuration().isEmpty()) {
            return longest;
        }
        Duration image = profile.imageDuration().get();
        int best = -1;
        long bestRest = Long.MAX_VALUE, bestGap = Long.MAX_VALUE;
        for (int hold = 1; hold <= longest; hold++) {
            Duration step = image.multipliedBy(hold);
            if (step.compareTo(MIN_AUTOMATIC_STEP) < 0 || step.compareTo(MAX_AUTOMATIC_STEP) > 0) {
                continue;
            }
            long rest = profile.imagesRead() % ((long) steps * hold);
            long gap = Math.abs(step.minus(TARGET_AUTOMATIC_STEP).toNanos());
            if (rest < bestRest || (rest == bestRest && gap < bestGap)) {
                best = hold;
                bestRest = rest;
                bestGap = gap;
            }
        }
        return best > 0 ? best : longest;
    }

    /** Nombre maximal d'étapes, ou d'images par étape, pour que le cycle tienne dans les images lues. */
    public static int maxSteps(HardwareProfile profile, int imagesPerStep) {
        return profile.imagesRead() / Math.max(1, imagesPerStep);
    }

    /**
     * Range les étapes dans les mémoires du montage, chacune tenue {@code imagesPerStep} images.
     *
     * @param steps images du panneau, au plus aussi hautes et larges que lui
     * @throws IllegalArgumentException si une étape dépasse le panneau ou si le cycle ne tient pas
     *         dans les images lues (l'appelant contrôle avant, pour un message clair)
     */
    public static HardwareAdaptedOutput compose(HardwareAdapter adapter, List<BinaryRepresentation> steps, int imagesPerStep) {
        Objects.requireNonNull(adapter, "adapter");
        HardwareProfile profile = adapter.profile();
        if (steps.isEmpty() || imagesPerStep < 1) {
            throw new IllegalArgumentException("au moins une étape, tenue au moins une image");
        }
        int cycle = steps.size() * imagesPerStep;
        if (cycle > profile.imagesRead()) {
            throw new IllegalArgumentException("le cycle (" + cycle + " images) dépasse les "
                    + profile.imagesRead() + " images lues");
        }
        int memories = profile.memories().size();
        int imageBytes = profile.bytesPerImage();
        List<List<byte[]>> fixed = new ArrayList<>(steps.size());
        for (BinaryRepresentation step : steps) {
            if (step.rows() > profile.panelRows() || step.columns() > profile.panelColumns()) {
                throw new IllegalArgumentException("une étape dépasse le panneau");
            }
            HardwareAdaptedOutput still = adapter.adapt(step);
            List<byte[]> perMemory = new ArrayList<>(memories);
            for (int m = 0; m < memories; m++) {
                perMemory.add(still.memory(m));
            }
            fixed.add(perMemory);
        }
        int repetitions = profile.imagesRead() / cycle;
        int used = repetitions * cycle;
        int readBytes = profile.imagesRead() * imageBytes;
        List<byte[]> contents = new ArrayList<>(memories);
        for (int m = 0; m < memories; m++) {
            byte[] memory = new byte[profile.bytesPerMemory()];
            for (int image = 0; image < used; image++) {
                byte[] source = fixed.get((image % cycle) / imagesPerStep).get(m);
                System.arraycopy(source, image * imageBytes, memory, image * imageBytes, imageBytes);
            }
            for (int address = readBytes; address < memory.length; address++) {
                memory[address] = memory[address % readBytes];
            }
            contents.add(memory);
        }
        return new HardwareAdaptedOutput(profile, contents, cycle, repetitions, steps.size());
    }
}
