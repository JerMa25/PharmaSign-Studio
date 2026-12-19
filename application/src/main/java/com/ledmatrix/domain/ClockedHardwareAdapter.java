package com.ledmatrix.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Un montage dont l'horloge a été corrigée par l'utilisateur (mesurée sur la carte, ou autre schéma).
 * Les octets produits sont ceux du montage d'origine ; seul le profil change, donc la durée d'une
 * image, la vitesse automatique et les textes qui en dépendent.
 */
public final class ClockedHardwareAdapter implements HardwareAdapter {

    private final HardwareAdapter base;
    private final HardwareProfile profile;

    /** @param clock horloge à appliquer, ou null si elle est inconnue */
    public ClockedHardwareAdapter(HardwareAdapter base, HardwareClock clock) {
        this.base = Objects.requireNonNull(base, "base");
        this.profile = base.profile().withClock(clock);
    }

    @Override
    public HardwareProfile profile() {
        return profile;
    }

    @Override
    public HardwareAdaptedOutput adapt(BinaryRepresentation logical) {
        HardwareAdaptedOutput out = base.adapt(logical);
        List<byte[]> contents = new ArrayList<>(profile.memories().size());
        for (int i = 0; i < profile.memories().size(); i++) {
            contents.add(out.memory(i));
        }
        return new HardwareAdaptedOutput(profile, contents, out.cycleImages(), out.repetitions(), out.steps());
    }
}
