package com.ledmatrix.infrastructure;

import com.ledmatrix.domain.Glyph;
import com.ledmatrix.domain.GlyphBitmap;
import com.ledmatrix.domain.GlyphCatalogPort;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Adaptateur du port GlyphCatalogPort (SDD F-2, composant C06) : lit la police embarquée
 * dans les ressources de l'application (SDD § 5.2 C : lecture seule, livrée avec le code).
 *
 * Le fichier est lu une seule fois, au démarrage ; ensuite chaque recherche est un simple
 * accès à une table (Map), donc instantanée.
 *
 * Format du fichier (proposition membre 4) :
 * {"format":"led-glyph-catalog","schemaVersion":1,
 *  "glyphs":[{"codePoint":65,"character":"A","width":5,"height":7,"rows":["01110",...]}]}
 */
public final class ResourceGlyphCatalog implements GlyphCatalogPort {

    public static final String DEFAULT_RESOURCE = "glyphs/font-5x7.json";
    private static final String FORMAT = "led-glyph-catalog";
    private static final int SCHEMA_VERSION = 1;

    private final Map<Integer, Glyph> glyphs;

    public ResourceGlyphCatalog() {
        this(DEFAULT_RESOURCE);
    }

    /**
     * Un fichier absent ou mal formé est une erreur de livraison de l'application, pas une
     * erreur de l'utilisateur : on lève IllegalStateException dès la construction.
     */
    public ResourceGlyphCatalog(String resourceName) {
        try (InputStream in = ResourceGlyphCatalog.class.getClassLoader().getResourceAsStream(resourceName)) {
            if (in == null) {
                throw new IllegalStateException("ressource de glyphes introuvable : " + resourceName);
            }
            this.glyphs = Collections.unmodifiableMap(parse(JsonMapper.builder().build().readTree(in)));
        } catch (IOException | JacksonException | IllegalArgumentException e) {
            throw new IllegalStateException("ressource de glyphes illisible : " + resourceName, e);
        }
    }

    @Override
    public Optional<Glyph> findGlyph(int codePoint) {
        return Optional.ofNullable(glyphs.get(codePoint));
    }

    /** Nombre de glyphes chargés (utile aux tests ; ne fait pas partie du port). */
    public int size() {
        return glyphs.size();
    }

    private static Map<Integer, Glyph> parse(JsonNode root) {
        if (!FORMAT.equals(root.path("format").asString(null)) || root.path("schemaVersion").asInt(-1) != SCHEMA_VERSION) {
            throw new IllegalArgumentException("format ou version inattendu");
        }
        Map<Integer, Glyph> result = new HashMap<>();
        for (JsonNode node : root.path("glyphs")) {
            int codePoint = node.path("codePoint").asInt(-1);
            int width = node.path("width").asInt(0);
            int height = node.path("height").asInt(0);
            JsonNode rows = node.path("rows");
            if (codePoint < 0 || rows.size() != height) {
                throw new IllegalArgumentException("glyphe mal formé : " + codePoint);
            }
            boolean[][] pixels = new boolean[height][];
            for (int y = 0; y < height; y++) {
                pixels[y] = toPixels(rows.get(y).asString(""), width, codePoint);
            }
            // GlyphBitmap vérifie lui-même width, height et la forme de pixels (invariant du SDD).
            if (result.put(codePoint, new Glyph(codePoint, new GlyphBitmap(width, height, pixels))) != null) {
                throw new IllegalArgumentException("code point en double : " + codePoint);
            }
        }
        return result;
    }

    private static boolean[] toPixels(String row, int width, int codePoint) {
        if (row.length() != width) {
            throw new IllegalArgumentException("ligne de mauvaise largeur, code point " + codePoint);
        }
        boolean[] line = new boolean[width];
        for (int x = 0; x < width; x++) {
            char c = row.charAt(x);
            if (c != '0' && c != '1') {
                throw new IllegalArgumentException("symbole autre que 0/1, code point " + codePoint);
            }
            line[x] = c == '1';
        }
        return line;
    }
}
