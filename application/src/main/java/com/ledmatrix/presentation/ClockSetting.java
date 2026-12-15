package com.ledmatrix.presentation;

import com.ledmatrix.domain.HardwareClock;
import java.util.Optional;

/**
 * Horloge réglée par l'utilisateur pour un montage : une horloge connue, ou « inconnue » (la durée
 * en secondes n'est alors plus affichée). L'absence de réglage, elle, veut dire « horloge du schéma ».
 */
record ClockSetting(HardwareClock value) {

    static final ClockSetting UNKNOWN = new ClockSetting(null);

    Optional<HardwareClock> clock() {
        return Optional.ofNullable(value);
    }
}
