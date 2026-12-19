// PROPOSITION du membre 4 (15 déc. 2026), à valider par Rolainn : le SDD classe C14 « Future ».
package com.ledmatrix.domain;

import java.util.List;
import java.util.Objects;

/**
 * Résultat de l'adaptation à un montage (C14 du SDD) : le contenu de chaque mémoire, dans l'ordre
 * de {@code profile.memories()}. Immuable : les octets sont copiés à l'entrée et à la sortie.
 */
public final class HardwareAdaptedOutput {

    private final HardwareProfile profile;
    private final List<byte[]> contents;
    private final int cycleImages;
    private final int repetitions;
    private final int steps;

    /** Cas courant : le motif avance à chaque image. */
    public HardwareAdaptedOutput(HardwareProfile profile, List<byte[]> contents, int cycleImages, int repetitions) {
        this(profile, contents, cycleImages, repetitions, cycleImages);
    }

    /**
     * @param cycleImages nombre d'images d'un cycle : 1 pour une image fixe
     * @param repetitions nombre de cycles complets dans les images lues
     * @param steps positions différentes du motif dans un cycle ; moins que cycleImages si chacune est tenue
     *        plusieurs images (défilement ralenti)
     */
    public HardwareAdaptedOutput(HardwareProfile profile, List<byte[]> contents, int cycleImages, int repetitions,
                                 int steps) {
        this.profile = Objects.requireNonNull(profile, "profile");
        if (contents.size() != profile.memories().size()) {
            throw new IllegalArgumentException("il faut un contenu par mémoire du montage");
        }
        if (contents.stream().anyMatch(c -> c.length != profile.bytesPerMemory())) {
            throw new IllegalArgumentException("chaque mémoire contient " + profile.bytesPerMemory() + " octets");
        }
        this.contents = contents.stream().map(byte[]::clone).toList();
        this.cycleImages = cycleImages;
        this.repetitions = repetitions;
        this.steps = steps;
    }

    public HardwareProfile profile() {
        return profile;
    }

    /** Copie du contenu d'une mémoire (0 = la première). */
    public byte[] memory(int index) {
        return contents.get(index).clone();
    }

    /** Un octet (0 à 255), sans copie, pour l'affichage. */
    public int byteAt(int memory, int address) {
        return contents.get(memory)[address] & 0xFF;
    }

    public int cycleImages() {
        return cycleImages;
    }

    public int repetitions() {
        return repetitions;
    }

    /** Positions différentes du motif dans un cycle. */
    public int steps() {
        return steps;
    }

    /** Vrai si le motif défile (plus d'une image par cycle). */
    public boolean scrolling() {
        return cycleImages > 1;
    }
}
