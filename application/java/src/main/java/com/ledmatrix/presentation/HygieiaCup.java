package com.ledmatrix.presentation;

import java.util.Arrays;

/**
 * Coupe d'Hygie de l'enseigne d'accueil : une coupe sur son pied, et un serpent qui s'y enroule de bas en haut.
 * Le corps du serpent est une courbe lisse qui passe par {@link #PATH} ; chaque LED touchée retient à quel moment
 * du trajet (0 = queue, 1 = tête) elle s'allume.
 */
final class HygieiaCup {

    /** {colonne, ligne} dans une enseigne de 48 × 48, de la queue à la tête. */
    private static final double[][] PATH = {{27.5, 42}, {29.3, 40}, {24, 37}, {18.5, 34.5}, {18.8, 31.5},
            {24, 30}, {31, 28.7}, {37.5, 26}, {39.5, 22}, {36, 18.5}, {31, 16}, {28.8, 12.5}, {27.8, 9}, {25, 6.8}, {20.5, 7}};
    private static final int STEPS = 60;           // points calculés entre deux points du trajet
    private static final double BODY = 1.3;        // demi-épaisseur du corps
    private static final double HEAD = 2.4;
    private static final double CUP_LEVEL = 0.55;  // la coupe, plus sombre que le serpent
    private static final double SOFT = 0.04;       // la tête avance en fondu

    private final int side;
    private final boolean[] cup;
    private final double[] reached;   // NaN : le serpent n'y passe pas
    private final double[] hidden;    // moment où le serpent, en passant devant, cache la coupe (contour sombre)

    HygieiaCup(int side) {
        this.side = side;
        cup = new boolean[side * side];
        reached = new double[side * side];
        hidden = new double[side * side];
        Arrays.fill(reached, Double.NaN);
        Arrays.fill(hidden, Double.NaN);
        double middle = (side - 1) / 2.0;
        for (int r = 0; r < side; r++) {
            for (int c = 0; c < side; c++) {
                double dx = Math.abs(c - middle);
                boolean bowl = r >= 20 && r <= 27 && dx <= 10.5 * Math.sqrt(1 - Math.pow((r - 20) / 8.0, 2));
                boolean stem = r > 27 && r < 43 && dx < 1;
                boolean foot = r == 43 && dx < 4 || r == 44 && dx < 6;
                cup[r * side + c] = bowl || stem || foot;
            }
        }
        int last = (PATH.length - 1) * STEPS;
        for (int i = 0; i <= last; i++) {
            stamp(at(0, i), at(1, i), i > last - 2 * STEPS / 3 ? HEAD : BODY, (double) i / last);
        }
        reached[6 * side + 21] = Double.NaN;   // l'œil
    }

    /** Courbe de Catmull-Rom : elle passe par tous les points, sans angle. */
    private static double at(int axis, int i) {
        int k = Math.min(i / STEPS, PATH.length - 2);
        double t = (double) i / STEPS - k;
        double a = PATH[Math.max(k - 1, 0)][axis], b = PATH[k][axis], c = PATH[k + 1][axis];
        double d = PATH[Math.min(k + 2, PATH.length - 1)][axis];
        return 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
    }

    private void stamp(double x, double y, double radius, double moment) {
        for (int r = (int) (y - 5); r <= y + 5; r++) {
            for (int c = (int) (x - 5); c <= x + 5; c++) {
                if (r < 0 || c < 0 || r >= side || c >= side) {
                    continue;
                }
                double distance = Math.hypot(c - x, r - y);
                int i = r * side + c;
                if (distance <= radius && Double.isNaN(reached[i])) {
                    reached[i] = moment;
                }
                if (distance <= radius + 1 && Double.isNaN(hidden[i])) {
                    hidden[i] = moment;
                }
            }
        }
    }

    /** @param progress avancée du serpent : 0 = rien, 1 (ou plus) = enroulé jusqu'à la tête */
    double level(int r, int c, double progress) {
        int i = r * side + c;
        double head = Math.min(progress, 1) * (1 + SOFT);
        double snake = shown(reached[i], head);
        double base = cup[i] ? CUP_LEVEL * (1 - shown(hidden[i], head)) : 0;
        return Math.max(snake, base);
    }

    private static double shown(double moment, double head) {
        return Double.isNaN(moment) ? 0 : Math.clamp((head - moment) / SOFT, 0.0, 1.0);
    }
}
