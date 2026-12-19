package com.ledmatrix.presentation;

import com.ledmatrix.domain.Pattern;
import java.util.Arrays;
import java.util.List;
import java.util.TimerTask;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.stage.Screen;
import javafx.stage.Stage;

/**
 * Décor de l'accueil (demande du 16 déc. 2026) : une enseigne de pharmacie en forme de croix, assombrie, qui joue
 * doucement des motifs de l'application. Purement décoratif : ni clic ni focus. Les LED s'allument et s'éteignent
 * en fondu, sans clignotement ; si le système demande de réduire les animations, l'image est fixe (UXD, section 11).
 */
final class PharmacySign extends Region {

    private static final int ARM = 16;              // largeur d'une branche : celle des motifs de la bibliothèque
    private static final int SIDE = 3 * ARM;
    private static final double BRIGHTNESS = 0.62;  // jamais à pleine puissance : les boutons restent au premier plan
    private static final double SNAKE_SECONDS = 10;
    private static final double SNAKE_CLIMB = 5;    // temps que met le serpent à s'enrouler
    private static final double WAVE_SECONDS = 8;
    private static final double PICTURE_SECONDS = 5;
    private static final double SCROLL_SPEED = 13;  // LED par seconde
    private static final double FADE_SECONDS = 1.1;
    private static final long FRAME_MILLIS = 66;   // 15 images par seconde : les fondus sont lents
    private static final int SHADES = 32;

    private final Canvas canvas = new Canvas();
    /** Lueur de l'enseigne dans la nuit, très légère. */
    private final Circle glow = new Circle();
    private final Pattern word;
    private final List<Pattern> pictures;
    private final double scrollSeconds;
    private final Color[] shades = new Color[SHADES + 1];
    private final Image[] leds = new Image[SHADES + 1];
    private double ledSize;
    /** Nuance déjà dessinée de chaque LED : on ne redessine que celles qui changent (décor peu gourmand). */
    private final int[] shown = new int[SIDE * SIDE];
    private final HygieiaCup cup = new HygieiaCup(SIDE);
    private double elapsed;
    private long last;

    /**
     * Horloge à part : un AnimationTimer réveille toute l'interface 60 fois par seconde, même pour ne rien dessiner.
     * Au plus une image en attente, et aucune quand la fenêtre est réduite ou derrière une autre.
     */
    private java.util.Timer clock;
    private final AtomicBoolean pending = new AtomicBoolean();

    private void tick() {
        pending.set(false);
        if (clock == null || getScene() == null || getScene().getWindow() instanceof Stage s && (s.isIconified() || !s.isFocused())) {
            last = 0;
            return;
        }
        long now = System.nanoTime();
        if (last != 0) {
            elapsed += Math.min((now - last) / 1e9, 0.15);   // pas de saut après une pause de la fenêtre
            draw();
        }
        last = now;
    }

    private void start() {
        clock = new java.util.Timer("accueil", true);
        clock.schedule(new TimerTask() {
            @Override
            public void run() {
                if (pending.compareAndSet(false, true)) {
                    Platform.runLater(PharmacySign.this::tick);
                }
            }
        }, FRAME_MILLIS, FRAME_MILLIS);
    }

    private void stop() {
        if (clock != null) {
            clock.cancel();
            clock = null;
        }
    }

    /** @param pictures motifs de 16 × 16 au plus, montrés l'un après l'autre au centre */
    PharmacySign(Pattern word, List<Pattern> pictures) {
        this.word = word;
        this.pictures = List.copyOf(pictures);
        scrollSeconds = (word.matrixConfiguration().columns() + SIDE) / SCROLL_SPEED;
        for (int i = 0; i <= SHADES; i++) {
            shades[i] = Color.web("#17262B").interpolate(Theme.Tint.GREEN.on, BRIGHTNESS * i / SHADES);
        }
        Color green = Theme.Tint.GREEN.on;
        glow.setManaged(false);
        glow.setCache(true);   // sinon ce dégradé, derrière les LED, est recalculé à chaque image
        glow.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, green.deriveColor(0, 1, 1, 0.055)), new Stop(0.5, green.deriveColor(0, 1, 1, 0.022)),
                new Stop(1, green.deriveColor(0, 1, 1, 0))));
        getChildren().addAll(glow, canvas);
        setMouseTransparent(true);
        setMinSize(0, 0);
        boolean still = Platform.getPreferences().isReducedMotion();
        elapsed = still ? SNAKE_CLIMB + 2 : 0;
        sceneProperty().addListener((o, before, scene) -> {   // arrêtée dès que l'on quitte l'accueil
            last = 0;
            stop();
            if (scene != null && !still) {
                start();
            }
        });
    }

    /** Plus grand côté possible dont chaque LED occupe un nombre entier de pixels. */
    static double wholeLeds(double available) {
        return SIDE * Math.max(0, Math.floor(available / SIDE));
    }

    @Override
    protected void layoutChildren() {
        double size = wholeLeds(Math.min(getWidth(), getHeight()));
        if (size > 0) {
            if (size != canvas.getWidth()) {
                canvas.setWidth(size);
                canvas.setHeight(size);
                canvas.getGraphicsContext2D().clearRect(0, 0, size, size);
                Arrays.fill(shown, -1);
            }
            canvas.relocate((getWidth() - size) / 2, (getHeight() - size) / 2);
            glow.setCenterX(getWidth() / 2);
            glow.setCenterY(getHeight() / 2);
            glow.setRadius(size * 0.72);
            draw();
        }
    }

    private void draw() {
        double cell = canvas.getWidth() / SIDE;
        if (cell != ledSize) {
            paintLeds(cell);
        }
        GraphicsContext g = canvas.getGraphicsContext2D();

        // Une boucle : coupe et serpent, mot qui défile, motif 1, onde, puis coupe, mot, motif 2…
        double wordAt = SNAKE_SECONDS, pictureAt = wordAt + scrollSeconds, waveAt = pictureAt + PICTURE_SECONDS;
        double turn = waveAt + WAVE_SECONDS;
        double time = elapsed % turn;
        Pattern picture = pictures.get((int) (elapsed / turn) % pictures.size());
        for (int r = 0; r < SIDE; r++) {
            for (int c = 0; c < SIDE; c++) {
                if (!inCross(r, c)) {
                    continue;
                }
                double level;
                if (time < wordAt) {
                    level = fade(time, SNAKE_SECONDS) * cup.level(r, c, time / SNAKE_CLIMB);
                } else if (time < pictureAt) {
                    level = word(r, c, (time - wordAt) * SCROLL_SPEED - SIDE);
                } else if (time < waveAt) {
                    level = fade(time - pictureAt, PICTURE_SECONDS) * picture(picture, r, c);
                } else {
                    level = fade(time - waveAt, WAVE_SECONDS) * wave(r, c, time - waveAt);
                }
                if (onEdge(r, c)) {
                    level = Math.max(level, 0.34);   // le contour, toujours allumé, dessine la croix
                }
                int shade = (int) Math.round(level * SHADES);
                if (shade == shown[r * SIDE + c]) {
                    continue;
                }
                shown[r * SIDE + c] = shade;
                g.clearRect(c * cell, r * cell, cell, cell);
                g.drawImage(leds[shade], c * cell, r * cell, cell, cell);
            }
        }
    }

    /** Une image par nuance, préparée une fois : la recopier coûte moins que de redessiner un rond. */
    private void paintLeds(double cell) {
        ledSize = cell;
        double size = Math.ceil(cell * Screen.getPrimary().getOutputScaleX());   // nettes sur un écran à haute densité
        SnapshotParameters view = new SnapshotParameters();
        view.setFill(Color.TRANSPARENT);
        view.setViewport(new Rectangle2D(0, 0, size, size));
        for (int i = 0; i <= SHADES; i++) {
            leds[i] = new Circle(size / 2, size / 2, size * 0.39, shades[i]).snapshot(view, null);
        }
    }

    private static boolean inCross(int r, int c) {
        return r >= 0 && c >= 0 && r < SIDE && c < SIDE && (r / ARM == 1 || c / ARM == 1);
    }

    private static boolean onEdge(int r, int c) {
        return !inCross(r - 1, c) || !inCross(r + 1, c) || !inCross(r, c - 1) || !inCross(r, c + 1)
                || !inCross(r - 1, c - 1) || !inCross(r - 1, c + 1) || !inCross(r + 1, c - 1) || !inCross(r + 1, c + 1);
    }

    /** Onde en forme de croix qui part lentement du centre. */
    private static double wave(int r, int c, double time) {
        double dr = Math.abs(r - (SIDE - 1) / 2.0), dc = Math.abs(c - (SIDE - 1) / 2.0);
        double distance = Math.max(dr, dc) + 0.5 * Math.min(dr, dc);
        double s = 0.5 + 0.5 * Math.cos(2 * Math.PI * (distance / 16 - time / 4));
        return s * s;
    }

    private static double picture(Pattern p, int r, int c) {
        return lit(p, r - (SIDE - p.matrixConfiguration().rows()) / 2, c - (SIDE - p.matrixConfiguration().columns()) / 2);
    }

    /** Mot dans la branche horizontale ; entre deux colonnes, la lumière passe en douceur de l'une à l'autre. */
    private double word(int r, int c, double shift) {
        int whole = (int) Math.floor(shift);
        double part = shift - whole;
        int row = r - (SIDE - word.matrixConfiguration().rows()) / 2;
        return (1 - part) * lit(word, row, c + whole) + part * lit(word, row, c + whole + 1);
    }

    private static double fade(double time, double length) {
        double x = Math.clamp(Math.min(time, length - time) / FADE_SECONDS, 0.0, 1.0);
        return x * x * (3 - 2 * x);
    }

    private static double lit(Pattern p, int row, int column) {
        return p.matrixConfiguration().contains(row, column) && p.cellAt(row, column).isOn() ? 1 : 0;
    }
}
