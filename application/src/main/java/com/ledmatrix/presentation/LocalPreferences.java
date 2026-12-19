package com.ledmatrix.presentation;

import com.ledmatrix.domain.HardwareClock;
import java.util.Objects;
import java.util.Optional;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Préférences locales de l'interface (UXD D-19) : montage choisi pour l'export, teinte des LED de
 * l'aperçu (D-20) et horloge réglée pour chaque montage (D-23). Elles sont rangées par java.util.prefs (sous Linux dans ~/.java/.userPrefs, sous Windows
 * dans le registre de l'utilisateur), jamais dans le projet .ledproj ni dans les fichiers exportés.
 * Elles ne contiennent aucune donnée personnelle. Si le stockage est indisponible, l'application
 * garde ses valeurs par défaut et le note dans le journal.
 */
final class LocalPreferences {

    private static final System.Logger LOG = System.getLogger(LocalPreferences.class.getName());
    /** Clés de stockage : des données, gardées telles quelles pour relire les préférences existantes. */
    private static final String MONTAGE = "montage";
    private static final String LED_TINT = "teinte-led";
    private static final String CLOCK = "horloge-";
    private static final String UNKNOWN_CLOCK = "inconnue";

    private final Preferences node;

    LocalPreferences(Preferences node) {
        this.node = Objects.requireNonNull(node);
    }

    /** Nœud de l'utilisateur courant, propre à l'application. */
    static LocalPreferences forUser() {
        return new LocalPreferences(Preferences.userRoot().node("com/ledmatrix/generateur-led"));
    }

    /** Nom du montage choisi lors de la dernière session ({@code HardwareProfile.name()}). */
    Optional<String> hardwareProfile() {
        return read(MONTAGE);
    }

    void hardwareProfile(String name) {
        write(MONTAGE, name);
    }

    /** Teinte des LED de l'aperçu ; GREEN si rien n'est enregistré ou si la valeur est inconnue. */
    LedTint ledTint() {
        return read(LED_TINT).flatMap(LedTint::parse).orElse(LedTint.GREEN);
    }

    void ledTint(LedTint tint) {
        write(LED_TINT, tint.name());
    }

    /**
     * Horloge réglée pour un montage : vide si l'utilisateur n'a rien réglé (horloge du schéma) ;
     * sinon le réglage, éventuellement « horloge inconnue ». Une valeur illisible est ignorée.
     */
    Optional<ClockSetting> clock(String montage) {
        return read(CLOCK + montage).flatMap(value -> {
            if (UNKNOWN_CLOCK.equals(value)) {
                return Optional.of(ClockSetting.UNKNOWN);
            }
            String[] parts = value.split(";");
            try {
                return Optional.of(new ClockSetting(new HardwareClock(Double.parseDouble(parts[0]), Integer.parseInt(parts[1]))));
            } catch (RuntimeException e) {
                LOG.log(System.Logger.Level.WARNING, "Horloge enregistrée illisible : " + value, e);
                return Optional.empty();
            }
        });
    }

    void clock(String montage, ClockSetting setting) {
        write(CLOCK + montage, setting.clock().map(c -> c.frequencyHz() + ";" + c.divider()).orElse(UNKNOWN_CLOCK));
    }

    /** Revient à l'horloge du schéma pour ce montage. */
    void forgetClock(String montage) {
        try {
            node.remove(CLOCK + montage);
            node.flush();
        } catch (RuntimeException | BackingStoreException e) {
            LOG.log(System.Logger.Level.WARNING, "Préférence non effacée : " + CLOCK + montage, e);
        }
    }

    private Optional<String> read(String key) {
        try {
            return Optional.ofNullable(node.get(key, null));
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "Préférence illisible : " + key, e);
            return Optional.empty();
        }
    }

    private void write(String key, String value) {
        try {
            node.put(key, Objects.requireNonNull(value));
            node.flush();
        } catch (RuntimeException | BackingStoreException e) {
            LOG.log(System.Logger.Level.WARNING, "Préférence non enregistrée : " + key, e);
        }
    }
}
