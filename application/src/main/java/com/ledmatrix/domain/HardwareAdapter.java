// PROPOSITION du membre 4 (15 déc. 2026), à valider par Rolainn : le SDD classe C14 « Future ».
package com.ledmatrix.domain;

/**
 * Adaptateur matériel (C14 du SDD) : convertit la représentation LOGIQUE du SDD en contenu des
 * mémoires d'UN montage, sans modifier le moteur logique de référence.
 *
 * <p>Pour un nouveau montage : écrire une classe qui implémente cette interface, la tester, et la
 * donner à ExportBinaryUseCase dans {@code com.ledmatrix.Launcher}. L'export et l'interface
 * n'utilisent que cette interface et le profil : ils n'ont pas à changer.</p>
 */
public interface HardwareAdapter {

    /** Description du montage (C13) : dimensions, mémoires, libellés. */
    HardwareProfile profile();

    /**
     * Produit le contenu des mémoires.
     *
     * @throws IllegalArgumentException si le motif dépasse les limites du profil
     *         (ExportBinaryUseCase le vérifie avant, avec un message pour l'utilisateur)
     */
    HardwareAdaptedOutput adapt(BinaryRepresentation logical);
}
