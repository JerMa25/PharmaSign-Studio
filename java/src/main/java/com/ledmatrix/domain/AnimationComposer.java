// PROPOSITION du membre 4 (16 déc. 2026), à valider par l'équipe (voir AnimationEffect).
package com.ledmatrix.domain;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Range les images d'une animation dans les mémoires d'un montage, quel qu'il soit.
 *
 * <p>Principe : l'adaptateur du montage sait déjà produire une image fixe, recopiée dans tous les écrans.
 * On adapte donc chaque image séparément, puis on prend l'écran n° s dans l'image qui doit être visible à
 * ce moment. Les n images se partagent également les écrans lus (128 pour l'EPROM U7). Ni le circuit, ni
 * les adaptateurs ne changent.</p>
 */
public final class AnimationComposer {

    private final HardwareAdapter adapter;

    public AnimationComposer(HardwareAdapter adapter) {
        this.adapter = Objects.requireNonNull(adapter);
    }

    /** Numéro de l'image visible sur un écran du montage. */
    public static int frameAt(int screen, int frames, int screens) {
        return (int) ((long) screen * frames / screens);
    }

    /** @throws IllegalArgumentException si une image dépasse le panneau, ou s'il y a plus d'images que d'écrans */
    public HardwareAdaptedOutput compose(List<BinaryRepresentation> frames) {
        HardwareProfile profile = adapter.profile();
        int screens = profile.imagesRead();
        if (frames.isEmpty() || frames.size() > screens) {
            throw new IllegalArgumentException("il faut de 1 à " + screens + " images");
        }
        if (frames.stream().anyMatch(f -> f.columns() > profile.panelColumns())) {
            throw new IllegalArgumentException("une image d'animation ne dépasse pas la largeur du panneau");
        }
        Map<BinaryRepresentation, HardwareAdaptedOutput> known = new IdentityHashMap<>();   // une image tenue longtemps revient plusieurs fois
        List<HardwareAdaptedOutput> still = frames.stream().map(f -> known.computeIfAbsent(f, adapter::adapt)).toList();
        int size = profile.bytesPerImage();
        List<byte[]> memories = new ArrayList<>();
        for (int m = 0; m < profile.memories().size(); m++) {
            byte[] content = new byte[profile.bytesPerMemory()];
            for (int address = 0; address < content.length; address++) {
                // au-delà des écrans lus, la mémoire recopie le début (A12 à la masse ou non : même résultat)
                int screen = address / size % screens;
                content[address] = (byte) still.get(frameAt(screen, frames.size(), screens)).byteAt(m, address);
            }
            memories.add(content);
        }
        return new HardwareAdaptedOutput(profile, memories, screens, 1, frames.size());
    }
}
