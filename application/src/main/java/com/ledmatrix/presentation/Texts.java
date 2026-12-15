package com.ledmatrix.presentation;

import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Textes de l'interface (UXD D-18) : tous rangés dans {@code messages/interface.properties}, jamais
 * écrits dans le code. Pour traduire, on ajoutera {@code interface_en.properties} sans toucher au code,
 * comme pour {@code messages/erreurs.properties}.
 *
 * <p>Dans un texte, {nom} est remplacé par la valeur passée sous ce nom :
 * {@code Texts.get("main.status.matrix", "rows", 8, "columns", 8)}. Les paramètres sont nommés, et non
 * numérotés à la façon de MessageFormat, pour que les apostrophes du français s'écrivent telles quelles.</p>
 *
 * <p>Un texte absent ne fait jamais échouer l'interface : sa clé s'affiche à la place, et le test
 * {@code TextsTest} vérifie que chaque clé employée dans le code existe.</p>
 */
final class Texts {

    private static final System.Logger LOG = System.getLogger(Texts.class.getName());
    static final String BASE_NAME = "messages.interface";
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\w+)}");
    private static final ResourceBundle BUNDLE = load(BASE_NAME, Locale.FRENCH);

    private Texts() {
    }

    static ResourceBundle load(String baseName, Locale locale) {
        try {
            return ResourceBundle.getBundle(baseName, locale);
        } catch (MissingResourceException e) {
            LOG.log(System.Logger.Level.ERROR, "Fichier des textes de l'interface introuvable : " + baseName, e);
            return null;
        }
    }

    /** Texte de la clé, avec ses paramètres nommés : clé, valeur, clé, valeur… */
    static String get(String key, Object... namesAndValues) {
        return fill(raw(key), namesAndValues);
    }

    /**
     * Texte qui dépend d'un nombre : la clé {@code key.one} pour 0 ou 1 (règle du français), sinon
     * {@code key.many}. Le nombre est disponible sous le nom {n}.
     */
    static String count(String key, long n, Object... namesAndValues) {
        Object[] all = new Object[namesAndValues.length + 2];
        all[0] = "n";
        all[1] = n;
        System.arraycopy(namesAndValues, 0, all, 2, namesAndValues.length);
        return fill(raw(key + (n > 1 ? ".many" : ".one")), all);
    }

    static boolean contains(String key) {
        return BUNDLE != null && BUNDLE.containsKey(key);
    }

    private static String raw(String key) {
        if (contains(key)) {
            return BUNDLE.getString(key);
        }
        LOG.log(System.Logger.Level.WARNING, "Texte de l'interface absent : " + key);
        return key;
    }

    static String fill(String template, Object... namesAndValues) {
        if (namesAndValues.length % 2 != 0) {
            throw new IllegalArgumentException("paramètres attendus par paires nom, valeur");
        }
        if (namesAndValues.length == 0) {
            return template;
        }
        Matcher m = PLACEHOLDER.matcher(template);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = m.group();
            for (int i = 0; i < namesAndValues.length; i += 2) {
                if (m.group(1).equals(namesAndValues[i])) {
                    value = String.valueOf(namesAndValues[i + 1]);
                    break;
                }
            }
            m.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        m.appendTail(out);
        return out.toString();
    }
}
