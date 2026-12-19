package com.ledmatrix.presentation;

import com.ledmatrix.domain.HardwareAdaptedOutput;
import com.ledmatrix.domain.HardwareMemory;
import com.ledmatrix.domain.HardwareProfile;
import java.util.stream.Collectors;

/** Textes de l'étape 3 et du dialogue d'export, construits à partir du profil du montage (sans JavaFX, testés). */
final class HardwareTexts {

    private HardwareTexts() {
    }

    /** « U4, U5 ». */
    static String names(HardwareProfile p) {
        return p.memories().stream().map(HardwareMemory::name).collect(Collectors.joining(", "));
    }

    /**
     * Nom du montage dans la langue de l'interface : clé montage.U4-U5.name (mémoires du montage), ou le
     * nom donné par le domaine si le fichier de textes n'en a pas. Le nom du domaine reste l'identifiant
     * enregistré dans les préférences.
     */
    static String label(HardwareProfile p) {
        String key = "montage." + id(p) + ".name";
        return Texts.contains(key) ? Texts.get(key) : p.name();
    }

    /** Convention des octets du montage (clé montage.U4-U5.convention), même repli que {@link #label}. */
    static String convention(HardwareProfile p) {
        String key = "montage." + id(p) + ".convention";
        return Texts.contains(key) ? Texts.get(key) : p.convention();
    }

    private static String id(HardwareProfile p) {
        return p.memories().stream().map(HardwareMemory::name).collect(Collectors.joining("-"));
    }

    /** « _U4.bin + _U5.bin ». */
    static String suffixes(HardwareProfile p) {
        return p.memories().stream().map(m -> "_" + m.name() + ".bin").collect(Collectors.joining(" + "));
    }

    /** « U4 + U5 : 2 × 8 192 octets ». */
    static String size(HardwareProfile p) {
        int n = p.memories().size();
        String names = p.memories().stream().map(HardwareMemory::name).collect(Collectors.joining(" + "));
        return Texts.count("hardware.size", n, "names", names, "bytes", thousands(p.bytesPerMemory()));
    }

    /** « Les 2 fichiers à programmer : EPROM U4, EPROM U5. » */
    static String header(HardwareProfile p) {
        return Texts.count("hardware.header", p.memories().size(),
                "components", p.memories().stream().map(HardwareMemory::component).collect(Collectors.joining(", ")));
    }

    /** Taille du motif et du panneau. */
    static String sizes(int rows, int columns, HardwareProfile p) {
        return Texts.get("hardware.sizes", "rows", rows, "columns", columns,
                "panelRows", p.panelRows(), "panelColumns", p.panelColumns());
    }

    /** Résumé : taille du motif, place sur le panneau, et défilement éventuel. */
    static String describe(int rows, int columns, HardwareAdaptedOutput output) {
        HardwareProfile p = output.profile();
        String size = sizes(rows, columns, p);
        if (output.scrolling() && output.steps() < output.cycleImages()) {
            int least = output.cycleImages() / output.steps();
            boolean even = output.cycleImages() % output.steps() == 0;
            return size + "\n" + Texts.get(even ? "hardware.scroll.held" : "hardware.scroll.heldRange",
                    "steps", output.steps(), "least", least, "most", least + 1, "cycle", output.cycleImages());
        }
        if (output.scrolling()) {
            return size + "\n" + Texts.get("hardware.scroll.columnPerImage", "cycle", output.cycleImages(),
                    "repetitions", output.repetitions(), "read", p.imagesRead());
        }
        boolean full = rows == p.panelRows() && columns == p.panelColumns();
        return size + "\n" + Texts.get(full ? "hardware.fixed" : "hardware.fixedTopLeft");
    }

    /**
     * Vitesse d'une animation ou d'un défilement réglé : « 4 étapes, chacune tenue 3 images : un cycle
     * dure 12 images, répété 21 fois dans les 256 images lues, puis 4 images éteintes. » Avec la durée
     * en secondes si l'horloge du montage est connue.
     */
    static String speed(HardwareAdaptedOutput output) {
        HardwareProfile p = output.profile();
        int steps = output.steps(), hold = output.cycleImages() / Math.max(1, steps);
        int rest = p.imagesRead() - output.repetitions() * output.cycleImages();
        StringBuilder text = new StringBuilder(Texts.count("hardware.speed.steps", steps,
                "hold", Texts.count("unit.images", hold), "cycle", output.cycleImages(),
                "repetitions", output.repetitions(), "read", p.imagesRead()));
        if (rest > 0) {
            text.append(Texts.get("hardware.speed.rest", "images", Texts.count("unit.imagesOff", rest)));
        }
        text.append(". ");
        p.imageDuration().ifPresentOrElse(d -> text.append(Texts.get("hardware.speed.seconds",
                        "step", seconds(d.multipliedBy(hold)), "cycle", seconds(d.multipliedBy(output.cycleImages())))),
                () -> text.append(Texts.get("hardware.speed.noClock")));
        return text.toString();
    }

    /** Durée moyenne d'une étape, si l'horloge du montage est connue. */
    static java.util.Optional<java.time.Duration> stepDuration(HardwareAdaptedOutput output) {
        return output.profile().imageDuration()
                .map(d -> d.multipliedBy(output.cycleImages()).dividedBy(Math.max(1, output.steps())));
    }

    /** Vitesse en une ligne : « 0,41 s par étape · 0,82 s par cycle », ou en images si l'horloge est inconnue. */
    static String speedShort(HardwareAdaptedOutput output) {
        return output.profile().imageDuration()
                .map(d -> Texts.get("hardware.short.known", "step", duration(stepDuration(output).orElseThrow()),
                        "cycle", duration(d.multipliedBy(output.cycleImages()))))
                .orElse(Texts.get("hardware.short.unknown", "steps", output.steps(), "cycle", output.cycleImages()));
    }

    /** Résumé d'export d'une animation : tailles, nombre d'images et vitesse. */
    static String describeAnimation(int rows, int columns, int frames, HardwareAdaptedOutput output) {
        return sizes(rows, columns, output.profile()) + "\n"
                + (frames > 1 ? Texts.get("hardware.animation", "frames", frames) : Texts.get("hardware.tunedScroll"))
                + " " + speed(output);
    }

    /** 0,4096 s → « 0,41 s ». */
    static String seconds(java.time.Duration d) {
        return String.format(java.util.Locale.FRANCE, "%.2f\u00A0s", d.toNanos() / 1e9);
    }

    /** 8192 → « 8 192 » (espace fine insécable). */
    static String thousands(int n) {
        return thousands((long) n);
    }

    static String thousands(long n) {
        return String.format(java.util.Locale.ROOT, "%,d", n).replace(',', '\u202F');
    }

    /** Durée lisible : « 102,4 ms » sous la seconde, « 1,02 s » au-delà. */
    static String duration(java.time.Duration d) {
        double ms = d.toNanos() / 1e6;
        if (ms < 1000) {
            return String.format(java.util.Locale.FRANCE, "%.1f", ms).replaceAll(",0$", "") + "\u00A0ms";
        }
        return seconds(d);
    }
}
