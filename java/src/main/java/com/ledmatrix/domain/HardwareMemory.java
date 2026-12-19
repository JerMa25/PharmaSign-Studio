// PROPOSITION du membre 4 (15 déc. 2026), à valider par Rolainn : le SDD classe C13 « Future ».
package com.ledmatrix.domain;

import java.util.Objects;

/**
 * Une mémoire à programmer sur un montage ; l'export écrit un fichier « nom_NAME.bin » pour chacune.
 *
 * @param name nom court, repris dans le nom du fichier (« U4 »)
 * @param leds partie du panneau pilotée (« C1-C8 »)
 * @param component composant à programmer, en clair (« EPROM U4 »)
 */
public record HardwareMemory(String name, String leds, String component) {

    public HardwareMemory {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(leds, "leds");
        Objects.requireNonNull(component, "component");
        if (!name.matches("[A-Za-z0-9-]+")) {
            throw new IllegalArgumentException("nom de mémoire inutilisable dans un nom de fichier : " + name);
        }
    }
}
