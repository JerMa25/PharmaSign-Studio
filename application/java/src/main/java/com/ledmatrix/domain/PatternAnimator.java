// PROPOSITION du membre 4 (16 déc. 2026), à valider par l'équipe (voir AnimationEffect).
package com.ledmatrix.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Calcule les images d'un motif animé, à la taille du panneau. Le motif n'est jamais modifié.
 *
 * <p>Motif qui tient sur le panneau : il est centré et l'effet s'applique à lui. Motif plus large (texte) :
 * il défile avec l'effet (défiler, va-et-vient, vague, cadre), ou il est coupé en pages aux colonnes vides, entre deux
 * lettres, et l'effet s'applique à chaque page. Au-delà de {@link #MAX_PAGES} pages l'ensemble clignoterait
 * trop vite (UXD, section 11 : 3 fois par seconde au plus) : le motif défile simplement.</p>
 */
public final class PatternAnimator {

    /** Pour une boucle de 2 s (EPROM U7) : 6 pages donnent 3 changements par seconde. Autres durées : {@link #maxPages}. */
    public static final int MAX_PAGES = 6;
    private static final int IMAGES = 60;
    /** Une page ne se montre pas moins longtemps (3 changements par seconde au plus)... */
    private static final double PAGE_MIN_SECONDS = 0.336;
    /** ... ni avec moins d'images que cela. */
    private static final int PAGE_IMAGES = 10;
    /** Rythme voulu quand le montage laisse le temps : un effet, une page d'un texte, une vitesse en colonnes par seconde. */
    private static final double EFFECT_SECONDS = 3;
    private static final double PAGE_SECONDS = 1.5;
    private static final double SCROLL_SPEED = 8;
    /** Part des LED libres qui peuvent devenir une étoile. */
    private static final double STARS = 0.12;

    private final int rows;
    private final int columns;

    /** Une grille lisible sans se soucier des bords : éteint en dehors. */
    @FunctionalInterface
    private interface Bits {
        boolean on(int x, int y);
    }

    public PatternAnimator(int panelRows, int panelColumns) {
        this.rows = panelRows;
        this.columns = panelColumns;
    }

    /** Vrai si le motif est trop long pour cet effet : il défilera. */
    public boolean fallsBackToScrolling(Pattern p, AnimationEffect effect) {
        return fallsBackToScrolling(p, effect, MAX_PAGES);
    }

    /** @param maxPages moins de pages quand l'animation ne dure qu'une partie de la boucle */
    public boolean fallsBackToScrolling(Pattern p, AnimationEffect effect, int maxPages) {
        return switch (effect) {
            case NONE, SCROLL_LEFT, SCROLL_RIGHT, PING_PONG, WAVE, FRAME -> false;
            default -> wide(p) && pages(p).size() > maxPages;
        };
    }

    /** Nombre de pages qu'un texte peut montrer, l'une après l'autre, pendant {@code screens} écrans d'un montage. */
    public static int maxPages(int screens, double screenSeconds) {
        return Math.clamp((long) (screens * screenSeconds / PAGE_MIN_SECONDS), 1, Math.max(1, screens / PAGE_IMAGES));
    }

    /**
     * Étale une animation sur les écrans d'un montage. Boucle courte (EPROM U7, 2 s) : les images sont rendues telles
     * quelles, un seul passage. Boucle longue : l'animation est rejouée un nombre entier de fois, à un rythme naturel,
     * au lieu d'être étirée ; il y a alors une image par écran. Un texte avance d'une colonne par écran au plus.
     */
    public List<Pattern> paced(List<Pattern> frames, Pattern p, AnimationEffect effect, int maxPages, int screens, double screenSeconds) {
        if (frames.size() < 2) {
            return frames;
        }
        boolean scrolls = scrolls(p, effect, maxPages);
        double cycle;
        if (scrolls || effect == AnimationEffect.SCROLL_LEFT || effect == AnimationEffect.SCROLL_RIGHT) {
            int width = p.matrixConfiguration().columns();
            int travel = effect == AnimationEffect.PING_PONG ? 2 * (width - columns) : width + columns;
            cycle = travel / Math.min(SCROLL_SPEED, 1 / screenSeconds);
        } else {
            cycle = wide(p) ? PAGE_SECONDS * pages(p).size() : EFFECT_SECONDS;
        }
        int times = (int) (screens * screenSeconds / cycle + 1e-9);
        if (times < 2) {
            return frames;
        }
        List<Pattern> out = new ArrayList<>(screens);
        for (int s = 0; s < screens; s++) {
            out.add(frames.get((int) ((long) s * times * frames.size() / screens % frames.size())));
        }
        return out;
    }

    /** Les images, montrées pendant la même durée. Vide si l'effet est NONE ou si aucune LED n'est allumée. */
    public List<Pattern> frames(Pattern p, AnimationEffect effect) {
        return frames(p, effect, MAX_PAGES);
    }

    /** Comme {@link #frames}, mais un motif sans effet donne aussi ses images : fixe et centré, ou défilant s'il est large. */
    public List<Pattern> framesOrStill(Pattern p, AnimationEffect effect, int maxPages) {
        if (effect != AnimationEffect.NONE || !anyLit(p)) {
            return frames(p, effect, maxPages);
        }
        // la 1re image de « Clignoter » est le motif entier, centré
        return wide(p) ? frames(p, AnimationEffect.SCROLL_LEFT, maxPages)
                : List.of(frames(p, AnimationEffect.BLINK, maxPages).getFirst());
    }

    /** Vrai si le motif traverse le panneau de droite à gauche (ou l'inverse), une colonne après l'autre. */
    public boolean scrolls(Pattern p, AnimationEffect effect, int maxPages) {
        return wide(p) && switch (effect) {
            case NONE, SCROLL_LEFT, SCROLL_RIGHT, PING_PONG, WAVE, FRAME -> true;
            default -> fallsBackToScrolling(p, effect, maxPages);
        };
    }

    /** @param maxPages nombre de pages d'un texte long au-delà duquel il défile */
    public List<Pattern> frames(Pattern p, AnimationEffect effect, int maxPages) {
        MatrixConfiguration size = p.matrixConfiguration();
        if (size.rows() > rows) {
            throw new IllegalArgumentException("le motif dépasse la hauteur du panneau");
        }
        if (effect == AnimationEffect.NONE || !anyLit(p)) {
            return List.of();
        }
        int top = (rows - size.rows()) / 2, left = (columns - size.columns()) / 2;
        Bits source = bits(p, top, 0);
        AnimationEffect e = fallsBackToScrolling(p, effect, maxPages) ? AnimationEffect.SCROLL_LEFT : effect;
        boolean wide = wide(p);
        List<Pattern> out = new ArrayList<>();
        if (e == AnimationEffect.SCROLL_LEFT || e == AnimationEffect.SCROLL_RIGHT
                || wide && (e == AnimationEffect.WAVE || e == AnimationEffect.FRAME)) {
            int n = size.columns() + columns;
            int amplitude = amplitude(p);
            for (int i = 0; i < n; i++) {
                int shift = e == AnimationEffect.SCROLL_RIGHT ? size.columns() - i : i - columns;
                int step = i;
                double t = (double) i / n;
                out.add(image(p, switch (e) {
                    case WAVE -> (x, y) -> source.on(x + shift, y - wave(x, t, amplitude));
                    case FRAME -> (x, y) -> source.on(x + shift, y)
                            || (y == 0 || y == rows - 1) && dot(x + dots(step, n));
                    default -> (x, y) -> source.on(x + shift, y);
                }));
            }
            return out;
        }
        if (wide && e == AnimationEffect.PING_PONG) {   // du début à la fin du texte, puis retour
            for (int i = 0; i < 2 * IMAGES; i++) {
                int shift = (int) Math.round((size.columns() - columns) * (1 - Math.cos(Math.PI * i / IMAGES)) / 2);
                out.add(image(p, (x, y) -> source.on(x + shift, y)));
            }
            return out;
        }
        List<Bits> pages = wide ? pages(p).stream().map(c -> page(source, c)).toList() : List.of(p.origin() == PatternOrigin.TEXT ? centred(source) : bits(p, top, left));
        int each = Math.max(PAGE_IMAGES, IMAGES / pages.size());
        for (Bits page : pages) {
            for (int i = 0; i < each; i++) {
                out.add(image(p, effect(page, e, i, each, pages.size() == 1, amplitude(p))));
            }
        }
        return out;
    }

    /** L'image n° i sur n d'un effet, pour un contenu qui tient sur le panneau. */
    private Bits effect(Bits s, AnimationEffect e, int i, int n, boolean single, int amplitude) {
        double t = (double) i / n;
        double in = ease(t / 0.3);               // 0 → 1 : arrivée
        double out = ease((t - 0.75) / 0.25);    // 0 → 1 : départ
        double shown = Math.min(in, 1 - out);    // part visible du motif
        return switch (e) {
            case SCROLL_UP, SCROLL_DOWN -> {
                int offset = (int) Math.round((1 - in) * rows - out * rows) * (e == AnimationEffect.SCROLL_UP ? 1 : -1);
                yield (x, y) -> s.on(x, y - offset);
            }
            case BLINK -> (single ? t * 2 % 1 : t) < 0.65 ? s : (x, y) -> false;
            case WIPE -> (x, y) -> s.on(x, y) && x < Math.ceil(in * columns) && x >= Math.round(out * columns);
            case FILL -> (x, y) -> s.on(x, y) && rows - y <= Math.ceil(shown * rows);
            case GROW -> scaled(s, shown, shown);
            case TURN -> scaled(s, Math.abs(Math.cos(2 * Math.PI * t)), 1);
            case BEAT -> {
                double pulse = Math.max(Math.sin(Math.PI * Math.clamp((t - 0.05) / 0.22, 0, 1)),
                        Math.sin(Math.PI * Math.clamp((t - 0.3) / 0.26, 0, 1)));
                double scale = 0.72 + 0.28 * pulse;
                yield scaled(s, scale, scale);
            }
            case WAVE -> (x, y) -> s.on(x, y - wave(x, t, amplitude));
            case RIPPLE -> {
                int step = 8 * i / n;
                yield (x, y) -> s.on(x, y) && Math.floorMod(distance(x, y) - step, 4) < 2;
            }
            case SPARKLE -> (x, y) -> s.on(x, y) && disorder(x, y) < in && disorder(y, x) >= out;
            case NEGATIVE -> t < 0.5 ? s : (x, y) -> !s.on(x, y);
            case FRAME -> {
                int turn = dots(i, n);
                yield (x, y) -> s.on(x, y) || border(x, y) >= 0 && dot(border(x, y) - turn);
            }
            case PING_PONG -> {
                int offset = (int) Math.round(sideRoom(s) * Math.sin(2 * Math.PI * t));
                yield (x, y) -> s.on(x - offset, y);
            }
            case CURTAIN -> (x, y) -> s.on(x, y) && Math.abs(x - (columns - 1) / 2.0) < shown * columns / 2;
            case BLINDS -> (x, y) -> s.on(x, y) && y % 4 < Math.ceil(shown * 4);
            case SPIRAL -> {
                double[][] rank = spiral();
                double part = Math.min(ease(t / 0.55), 1 - out);
                yield (x, y) -> s.on(x, y) && rank[y][x] < part;
            }
            case RAIN -> (x, y) -> s.on(x, y - rain(x, t));
            case TYPE -> {
                int[] letter = letters(s);
                int count = letter[columns];
                if (count < 2) {
                    yield effect(s, AnimationEffect.WIPE, i, n, single, amplitude);   // un dessin d'un seul bloc
                }
                double written = t > 0.93 ? 0 : Math.ceil(Math.min(1, t / 0.6) * count);
                yield (x, y) -> s.on(x, y) && letter[x] <= written;
            }
            case WHEEL -> rotated(s, 2 * Math.PI * t);
            case SWING -> rotated(s, Math.toRadians(16) * Math.sin(2 * Math.PI * t));
            case BOUNCE -> {
                int height = (int) Math.round(bounce(t));
                yield (x, y) -> s.on(x, y + height);
            }
            case SHINE -> {
                double at = -4 + t * 1.5 * (rows + columns + 4);
                yield (x, y) -> s.on(x, y) && !(x + y >= at && x + y < at + 4);
            }
            case RADAR -> (x, y) -> {
                double angle = Math.atan2(y - (rows - 1) / 2.0, x - (columns - 1) / 2.0) / (2 * Math.PI);
                return s.on(x, y) && (angle - t + 2) % 1 >= 0.22;
            };
            case STARS -> {
                boolean room = hasRoomForStars(s);   // motif qui remplit tout : les étoiles s'y creusent
                yield (x, y) -> s.on(x, y) != (star(x, y, t) && (!room || free(s, x, y)));
            }
            default -> s;
        };
    }

    // ------------------------------------------------------------------ outils

    /** Pour chaque point de l'image, l'endroit correspondant du motif. */
    @FunctionalInterface
    private interface Place {
        double[] of(double x, double y);
    }

    /**
     * Motif agrandi, réduit ou tourné. Chaque LED est jugée sur 16 points : elle s'allume si plus d'un tiers
     * tombe sur le motif. Les traits fins (lettres) restent ainsi lisibles, et les contours bougent sans saccade.
     */
    private Bits moved(Bits s, Place place) {
        return (x, y) -> {
            int hits = 0;
            for (int k = 0; k < 16; k++) {
                double[] from = place.of(x + (k % 4 - 1.5) / 4, y + (k / 4 - 1.5) / 4);
                hits += s.on((int) Math.round(from[0]), (int) Math.round(from[1])) ? 1 : 0;
            }
            return hits >= 6;
        };
    }

    private Bits scaled(Bits s, double sx, double sy) {
        double cx = (columns - 1) / 2.0, cy = (rows - 1) / 2.0;
        double wx = Math.max(sx, 0.12), wy = Math.max(sy, 0.12);
        return moved(s, (x, y) -> new double[] {cx + (x - cx) / wx, cy + (y - cy) / wy});
    }

    private Bits rotated(Bits s, double angle) {
        double cx = (columns - 1) / 2.0, cy = (rows - 1) / 2.0, cos = Math.cos(angle), sin = Math.sin(angle);
        return moved(s, (x, y) -> new double[] {cx + (x - cx) * cos + (y - cy) * sin, cy + (y - cy) * cos - (x - cx) * sin});
    }

    /** Départ et arrivée en douceur (0 → 1), au lieu d'une vitesse constante. */
    private static double ease(double u) {
        double v = Math.clamp(u, 0, 1);
        return v * v * (3 - 2 * v);
    }

    /** Hauteur au-dessus de la position finale : chute, deux rebonds, repos, départ vers le haut. */
    private double bounce(double t) {
        if (t < 0.2) {
            double u = t / 0.2;
            return rows * (1 - u * u);
        }
        if (t < 0.42) {
            return arc((t - 0.2) / 0.22, rows * 0.35);
        }
        if (t < 0.56) {
            return arc((t - 0.42) / 0.14, rows * 0.13);
        }
        return rows * ease((t - 0.85) / 0.15);
    }

    private static double arc(double u, double height) {
        return 4 * height * u * (1 - u);
    }

    /** Colonne par colonne : la chute commence à un moment différent pour chacune. */
    private int rain(int x, double t) {
        double delay = disorder(x + 1, 3) * 0.15;
        return (int) Math.round(rows * (ease((t - 0.8 - delay / 3) / 0.15) - 1 + ease((t - delay) / 0.2)));
    }

    /** Numéro de la lettre de chaque colonne (groupes séparés par une colonne vide) ; la dernière case donne leur nombre. */
    private int[] letters(Bits s) {
        int[] letter = new int[columns + 1];
        int n = 0;
        boolean inside = false;
        for (int x = 0; x < columns; x++) {
            boolean lit = false;
            for (int y = 0; y < rows; y++) {
                lit |= s.on(x, y);
            }
            n += lit && !inside ? 1 : 0;
            inside = lit;
            letter[x] = n;
        }
        letter[columns] = n;
        return letter;
    }

    /** Rang de chaque LED sur une spirale qui part du centre, entre 0 et 1. */
    private double[][] spiral() {
        double[][] rank = new double[rows][columns];
        int top = 0, left = 0, bottom = rows - 1, right = columns - 1, n = rows * columns;
        while (top <= bottom && left <= right) {
            for (int x = left; x <= right; x++) {
                rank[top][x] = (double) --n / (rows * columns);
            }
            for (int y = top + 1; y <= bottom; y++) {
                rank[y][right] = (double) --n / (rows * columns);
            }
            for (int x = right - 1; x >= left && bottom > top; x--) {
                rank[bottom][x] = (double) --n / (rows * columns);
            }
            for (int y = bottom - 1; y > top && right > left; y--) {
                rank[y][left] = (double) --n / (rows * columns);
            }
            top++;
            left++;
            bottom--;
            right--;
        }
        return rank;
    }

    /** Quelques LED choisies sans ordre apparent, qui s'allument chacune à leur tour. */
    private static boolean star(int x, int y, double t) {
        return disorder(x * 5 + 3, y * 7 + 2) < STARS && (t + disorder(y + 4, x + 9)) % 1 < 0.35;
    }

    /** Vrai si la LED et ses voisines sont éteintes : une étoile n'y touche pas le motif. */
    private static boolean free(Bits s, int x, int y) {
        for (int k = 0; k < 9; k++) {
            if (s.on(x + k % 3 - 1, y + k / 3 - 1)) {
                return false;
            }
        }
        return true;
    }

    private boolean hasRoomForStars(Bits s) {
        for (int i = 0; i < rows * columns; i++) {
            int x = i % columns, y = i / columns;
            if (disorder(x * 5 + 3, y * 7 + 2) < STARS && free(s, x, y)) {
                return true;
            }
        }
        return false;
    }

    /** Un texte est écrit à gauche de la matrice : on le recentre pour que les effets tournent autour de lui. */
    private Bits centred(Bits s) {
        int first = columns, last = 0;
        for (int i = 0; i < rows * columns; i++) {
            if (s.on(i % columns, i / columns)) {
                first = Math.min(first, i % columns);
                last = Math.max(last, i % columns);
            }
        }
        int shift = (columns - (last - first + 1)) / 2 - first;
        return (x, y) -> s.on(x - shift, y);
    }

    /** Place libre de chaque côté du motif, pour le va-et-vient (2 LED au moins, quitte à couper le bord). */
    private int sideRoom(Bits s) {
        int first = columns, last = -1;
        for (int x = 0; x < columns; x++) {
            for (int y = 0; y < rows; y++) {
                if (s.on(x, y)) {
                    first = Math.min(first, x);
                    last = x;
                }
            }
        }
        return Math.max(2, Math.min(first, columns - 1 - last));
    }

    private int wave(int x, double t, int amplitude) {
        return (int) Math.round(amplitude * Math.sin(2 * Math.PI * ((double) x / columns - 2 * t)));
    }

    /** Hauteur de l'ondulation : sans sortir du panneau si la place existe, 1 LED sinon, 3 au plus. */
    private int amplitude(Pattern p) {
        int first = rows, last = 0;
        for (int r = 0; r < p.matrixConfiguration().rows(); r++) {
            for (int c = 0; c < p.matrixConfiguration().columns(); c++) {
                if (p.cellAt(r, c).isOn()) {
                    first = Math.min(first, r);
                    last = r;
                }
            }
        }
        return Math.clamp((rows - (last - first + 1)) / 2, 1, 3);
    }

    /** Avance du cadre : un nombre entier de motifs « 2 allumées, 2 éteintes », pour boucler sans saut. */
    private static int dots(int i, int n) {
        return i * 4 * Math.max(1, Math.round(n / 8f)) / n;
    }

    private static boolean dot(int position) {
        return Math.floorMod(position, 4) < 2;
    }

    /** Position sur le bord du panneau, dans le sens des aiguilles d'une montre ; −1 à l'intérieur. */
    private int border(int x, int y) {
        int w = columns - 1, h = rows - 1;
        return y == 0 ? x : x == w ? w + y : y == h ? w + h + w - x : x == 0 ? 2 * w + h + h - y : -1;
    }

    private int distance(int x, int y) {
        return (int) Math.max(Math.abs(x - (columns - 1) / 2.0), Math.abs(y - (rows - 1) / 2.0));
    }

    /** Valeur fixe entre 0 et 1, sans ordre apparent : les mêmes fichiers à chaque export. */
    private static double disorder(int x, int y) {
        return (x * 37 + y * 101 + x * y * 13) % 97 / 97.0;
    }

    private boolean wide(Pattern p) {
        return p.matrixConfiguration().columns() > columns;
    }

    private static Bits bits(Pattern p, int top, int left) {
        MatrixConfiguration size = p.matrixConfiguration();
        return (x, y) -> size.contains(y - top, x - left) && p.cellAt(y - top, x - left).isOn();
    }

    /** Page [début, fin) centrée sur le panneau. */
    private Bits page(Bits source, int[] range) {
        int width = range[1] - range[0], left = (columns - width) / 2;
        return (x, y) -> x >= left && x < left + width && source.on(x - left + range[0], y);
    }

    /** Coupe le motif en pages d'une largeur de panneau au plus, de préférence sur une colonne vide. */
    private List<int[]> pages(Pattern p) {
        List<int[]> out = new ArrayList<>();
        int width = p.matrixConfiguration().columns(), start = 0;
        while (true) {
            while (start < width && blank(p, start)) {
                start++;
            }
            if (start == width) {
                return out;
            }
            int end = Math.min(width, start + columns);
            if (end < width && !blank(p, end)) {
                int cut = end;
                while (cut > start && !blank(p, cut)) {
                    cut--;
                }
                end = cut > start ? cut : end;   // pas de colonne vide : on coupe net
            }
            int last = end;
            while (blank(p, last - 1)) {
                last--;
            }
            out.add(new int[] {start, last});
            start = end;
        }
    }

    private static boolean blank(Pattern p, int column) {
        for (int r = 0; r < p.matrixConfiguration().rows(); r++) {
            if (p.cellAt(r, column).isOn()) {
                return false;
            }
        }
        return true;
    }

    private static boolean anyLit(Pattern p) {
        for (int c = 0; c < p.matrixConfiguration().columns(); c++) {
            if (!blank(p, c)) {
                return true;
            }
        }
        return false;
    }

    private Pattern image(Pattern source, Bits bits) {
        Pattern p = new Pattern(UUID.randomUUID(), source.name(), source.origin(), new MatrixConfiguration(rows, columns), source.sourceText());
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < columns; x++) {
                if (bits.on(x, y)) {
                    p.setCellState(y, x, CellState.ON);
                }
            }
        }
        return p;
    }
}
