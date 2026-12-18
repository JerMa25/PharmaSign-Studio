package com.ledmatrix.domain;

import java.time.Duration;

/**
 * Horloge d'un montage : fréquence de l'oscillateur et diviseur placé entre le compteur de balayage
 * et le compteur d'images.
 *
 * <p>À chaque coup d'horloge, le circuit lit l'adresse suivante d'une image (une colonne ou une ligne
 * du balayage). Après les {@code adressesParImage} adresses, le diviseur compte un balayage complet ;
 * au bout de {@code divider} balayages, le compteur d'images passe à l'image suivante. Une image dure
 * donc {@code adressesParImage × divider / frequencyHz} secondes. Sans diviseur, {@code divider} vaut 1.</p>
 *
 * <p>Exemple, schéma Proteus de l'équipe : horloge de 2 516 Hz, 16 adresses par image, diviseur par 8
 * (U8:A, 74LS393, sortie Q10) : 16 × 8 / 2 516 = 50,87 ms par image.</p>
 *
 * @param frequencyHz fréquence de l'horloge, en hertz (strictement positive et finie)
 * @param divider nombre de balayages complets par image (1 sans diviseur)
 */
public record HardwareClock(double frequencyHz, int divider) {

    /** Bornes de saisie : au-delà, la valeur est presque sûrement une faute de frappe. */
    public static final double MAX_FREQUENCY_HZ = 100_000_000;
    public static final int MAX_DIVIDER = 65_536;

    public HardwareClock {
        if (!(frequencyHz > 0) || frequencyHz > MAX_FREQUENCY_HZ) {
            throw new IllegalArgumentException("fréquence hors de ]0 ; 100 MHz]");
        }
        if (divider < 1 || divider > MAX_DIVIDER) {
            throw new IllegalArgumentException("diviseur hors de [1 ; 65 536]");
        }
    }

    /** Durée d'une image pour un balayage de {@code addressesPerImage} adresses. */
    public Duration imagePeriod(int addressesPerImage) {
        if (addressesPerImage < 1) {
            throw new IllegalArgumentException("au moins une adresse par image");
        }
        double seconds = (double) addressesPerImage * divider / frequencyHz;
        return Duration.ofNanos(Math.max(1, Math.round(seconds * 1e9)));
    }
}
