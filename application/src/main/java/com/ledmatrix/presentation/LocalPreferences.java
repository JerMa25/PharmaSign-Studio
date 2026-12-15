package com.ledmatrix.presentation;

import java.util.Objects;
import java.util.Optional;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Préférences locales de l'interface (UXD D-19) : montage choisi pour l'export et teinte des LED de
 * l'aperçu (D-20). Elles sont rangées par java.util.prefs (sous Linux dans ~/.java/.userPrefs, sous Windows
 * dans le registre de l'utilisateur), jamais dans le projet .ledproj ni dans les fichiers exportés.
 * Elles ne contiennent aucune donnée personnelle. Si le stockage est indisponible, l'application
 * garde ses valeurs par défaut et le note dans le journal.
 */
final class LocalPreferences {

    private static final System.Logger LOG = System.getLogger(LocalPreferences.class.getName());
    /** Clés de stockage : des données, gardées telles quelles pour relire les préférences existantes. */
    private static final String MONTAGE = "montage";
    private static final String LED_TINT = "teinte-led";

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
