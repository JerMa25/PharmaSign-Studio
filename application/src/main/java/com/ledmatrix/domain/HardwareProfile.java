// PROPOSITION du membre 4 (15 déc. 2026), à valider par Rolainn : le SDD classe C13 « Future ».
package com.ledmatrix.domain;

import java.time.Duration;
import java.util.Optional;

import java.util.List;
import java.util.Objects;

/**
 * Fiche d'identité d'un montage (C13 du SDD, réduit à ce dont l'export et l'interface ont besoin).
 * Ce sont des DONNÉES, sans calcul : la conversion est faite par {@link HardwareAdapter}.
 *
 * @param name nom du montage
 * @param panelRows hauteur du panneau, donc hauteur maximale d'un motif
 * @param panelColumns largeur du panneau
 * @param maxColumns largeur maximale d'un motif (plus que le panneau si le montage sait défiler)
 * @param memories mémoires à programmer, dans l'ordre des fichiers
 * @param bytesPerMemory taille de chaque mémoire (toutes de même taille)
 * @param imagesRead nombre d'images que le circuit lit avant de recommencer
 * @param ledsByAddress LED décrites par chaque adresse d'une image (une entrée par octet de l'image)
 * @param convention règle de rangement des octets, en clair, pour le dialogue d'export
 * @param imagePeriod durée d'affichage d'une image par le circuit, ou null si elle n'est pas connue
 *                    (elle dépend de l'horloge du montage)
 */
public record HardwareProfile(String name, int panelRows, int panelColumns, int maxColumns,
                              List<HardwareMemory> memories, int bytesPerMemory, int imagesRead,
                              List<String> ledsByAddress, String convention, Duration imagePeriod) {

    /** Montage dont on ne connaît pas l'horloge : durée d'une image inconnue. */
    public HardwareProfile(String name, int panelRows, int panelColumns, int maxColumns,
                           List<HardwareMemory> memories, int bytesPerMemory, int imagesRead,
                           List<String> ledsByAddress, String convention) {
        this(name, panelRows, panelColumns, maxColumns, memories, bytesPerMemory, imagesRead, ledsByAddress, convention, null);
    }

    public HardwareProfile {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(convention, "convention");
        memories = List.copyOf(memories);
        ledsByAddress = List.copyOf(ledsByAddress);
        if (panelRows < 1 || panelColumns < 1 || maxColumns < panelColumns) {
            throw new IllegalArgumentException("dimensions du panneau incohérentes");
        }
        if (memories.isEmpty() || memories.stream().map(HardwareMemory::name).distinct().count() != memories.size()) {
            throw new IllegalArgumentException("il faut au moins une mémoire, et des noms tous différents");
        }
        if (imagePeriod != null && (imagePeriod.isNegative() || imagePeriod.isZero())) {
            throw new IllegalArgumentException("durée d'une image nulle ou négative");
        }
        if (ledsByAddress.isEmpty() || imagesRead < 1
                || (long) imagesRead * ledsByAddress.size() > bytesPerMemory) {
            throw new IllegalArgumentException("les images lues ne tiennent pas dans la mémoire");
        }
    }

    /** Durée d'une image, si l'horloge du montage est connue. */
    public Optional<Duration> imageDuration() {
        return Optional.ofNullable(imagePeriod);
    }

    /** Octets d'une image dans chaque mémoire. */
    public int bytesPerImage() {
        return ledsByAddress.size();
    }
}
