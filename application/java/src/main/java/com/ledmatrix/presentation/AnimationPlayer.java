package com.ledmatrix.presentation;

import com.ledmatrix.domain.AnimationComposer;
import com.ledmatrix.domain.Pattern;
import java.util.List;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;

/**
 * Joue une animation dans l'aperçu, avec un bouton Pause / Lire. L'image est choisie comme dans le fichier
 * exporté (AnimationComposer.frameAt). Si le système demande de réduire les animations, elle démarre en pause
 * (UXD, section 11). Un second bouton ralentit l'aperçu, pour examiner une animation (demande du 17 déc. 2026) :
 * au départ, la vitesse est toujours celle du montage, et le fichier exporté ne dépend jamais de ce réglage.
 */
final class AnimationPlayer {

    /** Côté d'une LED de l'aperçu ; plus petit dans une petite fenêtre, pour voir tout le panneau. */
    private int cell = 16;

    private final MatrixCanvas canvas;
    private final Button button = new Button();
    private final Button speed = new Button();
    /** 1 = vitesse du montage ; 2 ou 4 = aperçu deux ou quatre fois plus lent. */
    private int slowdown = 1;
    private List<Pattern> frames = List.of();
    private int screens = 1;
    /** Durée de ce que l'on joue : la boucle entière, ou la part d'une animation parmi plusieurs. */
    private double seconds = 1;
    private boolean playing = !Platform.getPreferences().isReducedMotion();
    private double elapsed;
    private long last;
    private int shown;

    private final AnimationTimer timer = new AnimationTimer() {
        @Override
        public void handle(long now) {
            if (canvas.getScene() == null) {   // retour à l'accueil
                last = 0;
                return;
            }
            if (last != 0) {
                elapsed = (elapsed + (now - last) / 1e9 / slowdown) % seconds;
            }
            last = now;
            draw(false);
        }
    };

    AnimationPlayer(MatrixCanvas canvas) {
        this.canvas = canvas;
        button.getStyleClass().add("outil");
        button.setOnAction(e -> {
            playing = !playing;
            update();
        });
        speed.getStyleClass().add("outil");
        speed.setOnAction(e -> {
            slowdown = slowdown == 4 ? 1 : slowdown * 2;
            update();
        });
        update();
    }

    int cell() {
        return cell;
    }

    void setCell(int size) {
        cell = size;
    }

    Button button() {
        return button;
    }

    /** Vitesse de l'aperçu : réelle, 2 fois plus lente, 4 fois plus lente, puis réelle. */
    Button speedButton() {
        return speed;
    }

    /**
     * @param played écrans du montage pendant lesquels ces images sont montrées
     * @param screenSeconds durée d'un écran sur le circuit
     */
    void play(List<Pattern> newFrames, int played, double screenSeconds) {
        frames = newFrames;
        screens = played;
        seconds = played * screenSeconds;
        elapsed %= seconds;
        update();
        draw(true);
    }

    /** Effet que l'on vient de cliquer : joué depuis le début, même après une pause (sauf si le système réduit les animations). */
    void restart() {
        elapsed = 0;
        playing = !Platform.getPreferences().isReducedMotion();
        update();
        if (!frames.isEmpty()) {
            draw(true);
        }
    }

    /** Plus d'effet : la vue redessine elle-même le motif fixe. */
    void stop() {
        frames = List.of();
        update();
    }

    private void update() {
        boolean active = !frames.isEmpty();
        button.setGraphic(Icons.of(playing ? Icons.PAUSE : Icons.PLAY));
        button.setAccessibleText(playing ? "Pause" : "Lire");
        button.setTooltip(new Tooltip(playing ? "Mettre l'animation en pause" : "Lire l'animation"));
        button.setVisible(active);
        button.setManaged(active);
        boolean slow = slowdown > 1;
        speed.setText(slow ? "Ralenti " + slowdown + "×" : "1×");
        speed.setAccessibleText(slow ? "Aperçu ralenti " + slowdown + " fois" : "Aperçu à la vitesse réelle");
        speed.setTooltip(new Tooltip((slow ? "Aperçu " + slowdown + " fois plus lent que le circuit." : "Vitesse réelle du circuit.")
                + "\nCliquez pour changer. Le fichier exporté ne change pas."));
        speed.getStyleClass().remove("ralenti");
        if (slow) {
            speed.getStyleClass().add("ralenti");
        }
        speed.setVisible(active);
        speed.setManaged(active);
        if (active && playing) {
            timer.start();
        } else {
            timer.stop();
            last = 0;
        }
    }

    private void draw(boolean force) {
        int screen = Math.min(screens - 1, (int) (elapsed / seconds * screens));
        int frame = AnimationComposer.frameAt(screen, frames.size(), screens);
        if (force || frame != shown) {
            shown = frame;
            canvas.drawLeds(MatrixCanvas.Grid.of(frames.get(frame)), cell);
        }
    }
}
