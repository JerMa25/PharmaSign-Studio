package com.ledmatrix.application.validation;

import java.util.Locale;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Transforme une {@link OperationError} en phrase compréhensible (C12,
 * SDD § 3.3.4 ; textes de l'UXD § 10).
 *
 * <p>Les phrases sont dans {@code messages/erreurs.properties} (français).
 * Pour traduire, on ajoutera {@code erreurs_en.properties} sans toucher au
 * code (UXD D-18). Dans les phrases, {min} est remplacé par le détail « min »
 * de l'erreur.</p>
 */
public final class ErrorMessages {

    /**
     * Phrases de secours, écrites dans le code : elles servent seulement si le fichier de textes
     * est absent ou incomplet (installation abîmée). Ainsi, afficher une erreur ne peut jamais
     * provoquer une seconde erreur (PR-07).
     */
    public static final String FALLBACK_UNEXPECTED = "Une erreur inattendue s'est produite. Le motif n'a pas été modifié.";
    public static final String FALLBACK_STARTUP =
            "L'application n'a pas pu démarrer\u00A0: un de ses fichiers internes est absent ou abîmé. Réinstallez l'application.";

    private static final String BASE_NAME = "messages.erreurs";
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\w+)}");
    private final ResourceBundle bundle;   // null si le fichier de textes est introuvable

    public ErrorMessages(Locale locale) {
        this(BASE_NAME, locale);
    }

    /** Pour les tests : un autre fichier de textes (éventuellement absent ou incomplet). */
    ErrorMessages(String baseName, Locale locale) {
        ResourceBundle found;
        try {
            found = ResourceBundle.getBundle(baseName, locale);
        } catch (MissingResourceException missing) {
            found = null;
        }
        this.bundle = found;
    }

    public static ErrorMessages french() {
        return new ErrorMessages(Locale.FRENCH);
    }

    public String message(OperationError error) {
        // Ne jamais montrer une trace technique à l'utilisateur (SDD § 4.3.1) : texte du code,
        // sinon texte générique, sinon phrase de secours.
        String template = text(error.code().name()).orElseGet(this::unexpected);
        if (bundle == null) {
            return template;
        }
        Map<String, Object> details = new java.util.HashMap<>(error.details());
        // « rows » devient « lignes » : le nom du champ est traduit lui aussi.
        Object field = details.get("field");
        if (field != null && bundle.containsKey("field." + field)) {
            details.put("fieldLabel", bundle.getString("field." + field));
        }
        return fill(template, details);
    }

    /** Erreur imprévue (un défaut du programme) : message générique, sans aucun détail technique. */
    public String unexpected() {
        return text("GENERIC").orElse(FALLBACK_UNEXPECTED);
    }

    /** L'application ne peut pas démarrer (ressource interne absente ou abîmée). */
    public String startupFailure() {
        return text("STARTUP_FAILED").orElse(FALLBACK_STARTUP);
    }

    /** Vrai si un texte existe pour ce code (utilisé par les tests de complétude). */
    public boolean hasMessageFor(ErrorCode code) {
        return bundle != null && bundle.containsKey(code.name());
    }

    private java.util.Optional<String> text(String key) {
        if (bundle == null || !bundle.containsKey(key)) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(bundle.getString(key));
    }

    private static String fill(String template, Map<String, Object> details) {
        Matcher m = PLACEHOLDER.matcher(template);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            Object value = details.get(m.group(1));
            m.appendReplacement(out, Matcher.quoteReplacement(value == null ? m.group() : value.toString()));
        }
        m.appendTail(out);
        return out.toString();
    }
}
