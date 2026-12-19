// PROPOSITION du membre 4 (15 déc. 2026), à valider par Rolainn : le SDD classe C13 « Future ».
package com.ledmatrix.domain;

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
 * @param imageSeconds durée d'une image sur le circuit, en secondes : elle règle l'aperçu et le rythme des animations
 * @param ledsByAddress LED décrites par chaque adresse d'une image (une entrée par octet de l'image)
 * @param convention règle de rangement des octets, en clair, pour le dialogue d'export
 */
public record HardwareProfile(String name, int panelRows, int panelColumns, int maxColumns,
                              List<HardwareMemory> memories, int bytesPerMemory, int imagesRead, double imageSeconds,
                              List<String> ledsByAddress, String convention) {

    public HardwareProfile {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(convention, "convention");
        memories = List.copyOf(memories);
        ledsByAddress = List.copyOf(ledsByAddress);
        if (panelRows < 1 || panelColumns < 1 || maxColumns < panelColumns) {
            throw new IllegalArgumentException("dimensions du panneau incohérentes");
        }
        if (!(imageSeconds > 0)) {
            throw new IllegalArgumentException("une image dure un temps positif");
        }
        if (memories.isEmpty() || memories.stream().map(HardwareMemory::name).distinct().count() != memories.size()) {
            throw new IllegalArgumentException("il faut au moins une mémoire, et des noms tous différents");
        }
        if (ledsByAddress.isEmpty() || imagesRead < 1
                || (long) imagesRead * ledsByAddress.size() > bytesPerMemory) {
            throw new IllegalArgumentException("les images lues ne tiennent pas dans la mémoire");
        }
    }

    /** Durée de la boucle du circuit, en secondes. */
    public double loopSeconds() {
        return imagesRead * imageSeconds;
    }

    /** Octets d'une image dans chaque mémoire. */
    public int bytesPerImage() {
        return ledsByAddress.size();
    }
}
