package com.ledmatrix.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Effets d'animation appliqués à un motif quelconque, sur un panneau 16 × 16. */
class PatternAnimatorTest {

    private static final MatrixConfiguration PANEL = new MatrixConfiguration(16, 16);
    private final PatternAnimator animator = new PatternAnimator(16, 16);

    private interface Lit {
        boolean at(int r, int c);
    }

    private static Pattern pattern(int rows, int columns, Lit lit) {
        Pattern p = new Pattern(UUID.randomUUID(), "essai", PatternOrigin.GRAPHICAL, new MatrixConfiguration(rows, columns), null);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < columns; c++) {
                if (lit.at(r, c)) {
                    p.setCellState(r, c, CellState.ON);
                }
            }
        }
        return p;
    }

    /** « Lettres » pleines de 5 colonnes séparées par une colonne vide. */
    private static Pattern text(int letters) {
        return pattern(8, 6 * letters - 1, (r, c) -> r < 7 && c % 6 < 5);
    }

    private static int lit(Pattern p) {
        int n = 0;
        for (int i = 0; i < 256; i++) {
            n += p.cellAt(i / 16, i % 16).isOn() ? 1 : 0;
        }
        return n;
    }

    @ParameterizedTest
    @EnumSource(value = AnimationEffect.class, mode = EnumSource.Mode.EXCLUDE, names = "NONE")
    @DisplayName("Chaque effet : images 16 × 16, au plus 128, qui changent, pour un dessin, un texte court et un texte long")
    void chaqueEffet(AnimationEffect effect) {
        for (Pattern p : List.of(pattern(8, 8, (r, c) -> r == c), pattern(16, 16, (r, c) -> r >= 5 && r < 11 || c >= 5 && c < 11),
                text(2), text(7), text(18), pattern(16, 112, (r, c) -> (r + c) % 20 != 0))) {
            List<Pattern> frames = animator.frames(p, effect);
            assertTrue(frames.size() > 1 && frames.size() <= 128, effect + " : " + frames.size());
            assertTrue(frames.stream().allMatch(f -> f.matrixConfiguration().equals(PANEL)));
            assertTrue(frames.stream().anyMatch(f -> lit(f) > 0));
            assertTrue(frames.stream().map(PatternAnimatorTest::cells).distinct().count() > 1, effect.name());
            assertTrue(flashes(frames) <= 6, effect + " : " + flashes(frames) + " en 2 s");   // UXD : 3 par seconde
        }
    }

    private static String cells(Pattern p) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 256; i++) {
            s.append(p.cellAt(i / 16, i % 16).isOn() ? '1' : '0');
        }
        return s.toString();
    }

    /** Nombre de fois où plus du quart du panneau s'allume d'un coup pendant une boucle. */
    private static int flashes(List<Pattern> frames) {
        int flashes = 0;
        for (int i = 0; i < frames.size(); i++) {
            String a = cells(frames.get(i)), b = cells(frames.get((i + 1) % frames.size()));
            int on = 0;
            for (int k = 0; k < 256; k++) {
                on += a.charAt(k) == '0' && b.charAt(k) == '1' ? 1 : 0;
            }
            flashes += on > 64 ? 1 : 0;
        }
        return flashes;
    }

    @Test
    @DisplayName("Un petit motif est centré et apparaît en entier ; le motif d'origine ne change pas")
    void centre() {
        Pattern p = pattern(8, 8, (r, c) -> true);
        Pattern first = animator.frames(p, AnimationEffect.BLINK).getFirst();
        assertEquals(64, lit(first));
        assertTrue(first.cellAt(4, 4).isOn() && first.cellAt(11, 11).isOn());
        assertFalse(first.cellAt(3, 3).isOn());
        assertTrue(p.cellAt(0, 0).isOn());
    }

    @Test
    @DisplayName("Un texte court est recentré ; les étoiles entourent le motif sans le toucher")
    void texteCentreEtEtoiles() {
        Pattern ok = new Pattern(UUID.randomUUID(), "I", PatternOrigin.TEXT, PANEL, "I");
        for (int r = 4; r < 11; r++) {
            ok.setCellState(r, 0, CellState.ON);
            ok.setCellState(r, 1, CellState.ON);
        }
        Pattern first = animator.frames(ok, AnimationEffect.BLINK).getFirst();
        assertTrue(first.cellAt(4, 7).isOn() && first.cellAt(4, 8).isOn());
        assertEquals(14, lit(first));
        for (Pattern f : animator.frames(ok, AnimationEffect.STARS)) {
            for (int r = 4; r < 11; r++) {
                assertTrue(f.cellAt(r, 7).isOn() && f.cellAt(r, 8).isOn());
                assertFalse(f.cellAt(r, 6).isOn() || f.cellAt(r, 9).isOn());
            }
        }
    }

    @Test
    @DisplayName("Texte long : coupé entre les lettres, jamais dedans ; au-delà de 6 pages, il défile")
    void pages() {
        // 7 lettres de 5 colonnes : pages de 2 lettres (11 colonnes), puis 1 ; LED visibles : 70, 70, 70, 35
        List<Integer> counts = animator.frames(text(7), AnimationEffect.BLINK).stream().map(PatternAnimatorTest::lit)
                .filter(n -> n > 0).distinct().toList();
        assertEquals(List.of(70, 35), counts);
        assertFalse(animator.fallsBackToScrolling(text(12), AnimationEffect.BLINK));
        assertTrue(animator.fallsBackToScrolling(text(13), AnimationEffect.BLINK));
        assertFalse(animator.fallsBackToScrolling(text(18), AnimationEffect.WAVE));
        assertEquals(6 * 18 - 1 + 16, animator.frames(text(18), AnimationEffect.BLINK).size());
    }

    @Test
    @DisplayName("Défilement : panneau vide au départ, sens opposés ; aucun effet ou motif éteint : pas d'image")
    void defilementEtVide() {
        Pattern p = text(3);
        List<Pattern> left = animator.frames(p, AnimationEffect.SCROLL_LEFT), right = animator.frames(p, AnimationEffect.SCROLL_RIGHT);
        assertEquals(0, lit(left.getFirst()));
        assertTrue(left.get(1).cellAt(4, 15).isOn());
        assertTrue(right.get(1).cellAt(4, 0).isOn());
        assertTrue(animator.frames(p, AnimationEffect.NONE).isEmpty());
        assertTrue(animator.frames(pattern(8, 8, (r, c) -> false), AnimationEffect.GROW).isEmpty());
    }

    @Test
    @DisplayName("Rythme : boucle de 2 s (U7), images inchangées ; boucle de 13 s (U4 + U5), l'effet se répète environ toutes les 3 s")
    void rythmeSelonLeMontage() {
        Pattern drawing = pattern(16, 16, (r, c) -> r >= 5 && r < 11);
        List<Pattern> frames = animator.frames(drawing, AnimationEffect.BLINK);
        assertEquals(frames, animator.paced(frames, drawing, AnimationEffect.BLINK, 6, 128, 0.016));
        List<Pattern> paced = animator.paced(frames, drawing, AnimationEffect.BLINK, 25, 256, 0.05087);
        assertEquals(256, paced.size());
        for (int i = 0; i < 256; i++) {
            assertEquals(cells(paced.get(i)), cells(paced.get((i + 64) % 256)), "4 répétitions de 64 images");
        }
    }

    @Test
    @DisplayName("Pages d'un texte : 6 sur la boucle de 2 s, 25 sur celle de 13 s ; toujours au moins une")
    void pagesSelonLeMontage() {
        assertEquals(6, PatternAnimator.maxPages(128, 0.016));
        assertEquals(25, PatternAnimator.maxPages(256, 0.05087));
        assertEquals(1, PatternAnimator.maxPages(3, 0.016));
        Pattern longText = text(18);   // « PHARMACIE DE GARDE »
        assertTrue(animator.fallsBackToScrolling(longText, AnimationEffect.GROW, 6));
        assertFalse(animator.fallsBackToScrolling(longText, AnimationEffect.GROW, 25));
    }
}
