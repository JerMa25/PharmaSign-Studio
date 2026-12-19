package com.ledmatrix.application.usecase;

import com.ledmatrix.application.port.BinaryFileWriterPort;
import com.ledmatrix.application.validation.BinaryIntegrityValidator;
import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.BinaryRepresentation;
import com.ledmatrix.domain.ClockedHardwareAdapter;
import com.ledmatrix.domain.HardwareAdaptedOutput;
import com.ledmatrix.domain.HardwareAdapter;
import com.ledmatrix.domain.HardwareClock;
import com.ledmatrix.domain.HardwareProfile;
import com.ledmatrix.domain.PlaybackComposer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * OS-06, étapes 5 et 6 (SDD) : écrire les fichiers à programmer dans les EPROM.
 *
 * <p>ÉCART AU SDD décidé par l'utilisatrice le 15 déc. 2026 : au lieu du .bin logique unique
 * (F-2 : execute(binary, destination)), l'export produit un fichier « nom_MÉMOIRE.bin » par mémoire
 * du montage. Le montage est reçu par le constructeur (HardwareAdapter, composant C14 du SDD) :
 * cette classe ne sait pas lequel c'est. La représentation logique du SDD reste l'étape intermédiaire.</p>
 *
 * <p>Plusieurs montages peuvent être proposés (par exemple une EPROM U7, ou deux EPROM U4 et U5) :
 * l'interface en choisit un avec {@link #select(int)}, le premier de la liste par défaut. Le choix
 * ne change que les octets et les fichiers produits, jamais le motif. Classe utilisée depuis le seul
 * fil de l'interface : elle n'est pas faite pour des appels simultanés.</p>
 *
 * <p>Ordre : contrôle d'intégrité du binaire logique (R-11), contrôle des limites du montage
 * (messages pour l'utilisateur), adaptation, puis écriture sûre de chaque fichier. Si une étape échoue
 * avant l'écriture, rien n'est écrit. La confirmation d'écrasement est faite avant, par l'interface.</p>
 */
public final class ExportBinaryUseCase {

    private final BinaryFileWriterPort writer;
    /** Montages tels que livrés (horloge du schéma). */
    private final List<HardwareAdapter> schematics;
    /** Montages en service : ceux d'origine, ou corrigés par l'horloge que l'utilisateur a réglée. */
    private final List<HardwareAdapter> montages;
    private final BinaryIntegrityValidator integrity = new BinaryIntegrityValidator();
    private HardwareAdapter hardware;

    public ExportBinaryUseCase(BinaryFileWriterPort writer, HardwareAdapter hardware) {
        this(writer, List.of(hardware));
    }

    /**
     * @param montages les montages proposés, dans l'ordre d'affichage ; le premier est choisi au départ
     * @throws IllegalArgumentException si la liste est vide ou si deux montages portent le même nom
     */
    public ExportBinaryUseCase(BinaryFileWriterPort writer, List<HardwareAdapter> montages) {
        this.writer = Objects.requireNonNull(writer);
        this.schematics = List.copyOf(montages);
        this.montages = new ArrayList<>(this.schematics);
        if (this.montages.isEmpty()) {
            throw new IllegalArgumentException("il faut au moins un montage");
        }
        if (this.montages.stream().map(m -> m.profile().name()).distinct().count() != this.montages.size()) {
            throw new IllegalArgumentException("deux montages portent le même nom");
        }
        this.hardware = this.montages.getFirst();
    }

    /** Le montage pour lequel on exporte (dimensions, mémoires, libellés pour l'interface). */
    public HardwareProfile profile() {
        return hardware.profile();
    }

    /** Les montages proposés, dans l'ordre donné au constructeur. */
    public List<HardwareProfile> profiles() {
        return montages.stream().map(HardwareAdapter::profile).toList();
    }

    /** Position du montage choisi dans {@link #profiles()}. */
    public int selectedIndex() {
        return montages.indexOf(hardware);
    }

    /**
     * Choisit le montage pour lequel on prépare et exporte.
     *
     * @throws IndexOutOfBoundsException si l'indice ne désigne aucun montage proposé
     */
    public void select(int index) {
        hardware = montages.get(Objects.checkIndex(index, montages.size()));
    }

    /**
     * Règle l'horloge d'un montage (fréquence mesurée sur la carte, autre diviseur…). Les octets
     * produits ne changent pas ; la durée d'une image, la vitesse automatique et les textes suivent.
     *
     * @param clock la nouvelle horloge, ou vide si elle est inconnue
     */
    public void useClock(int index, Optional<HardwareClock> clock) {
        Objects.checkIndex(index, montages.size());
        boolean selected = montages.get(index) == hardware;
        HardwareAdapter clocked = new ClockedHardwareAdapter(schematics.get(index), clock.orElse(null));
        montages.set(index, clocked);
        if (selected) {
            hardware = clocked;
        }
    }

    /** Revient à l'horloge du schéma pour ce montage. */
    public void useSchematicClock(int index) {
        Objects.checkIndex(index, montages.size());
        boolean selected = montages.get(index) == hardware;
        montages.set(index, schematics.get(index));
        if (selected) {
            hardware = schematics.get(index);
        }
    }

    /** Horloge du schéma pour ce montage, si elle est connue (valeurs à proposer par défaut). */
    public Optional<HardwareClock> schematicClock(int index) {
        return schematics.get(Objects.checkIndex(index, schematics.size())).profile().knownClock();
    }

    /**
     * Contrôle puis adapte au montage, sans rien écrire : l'interface s'en sert pour afficher les
     * octets (étape 3) et le résumé de l'export.
     *
     * @throws OperationException CIRCUIT_TOO_TALL, CIRCUIT_TOO_LONG, ou un défaut d'intégrité (MSG-19)
     */
    public HardwareAdaptedOutput prepare(BinaryRepresentation binary) {
        Objects.requireNonNull(binary, "binary");
        BinaryRepresentation checked = integrity.validate(binary).orThrow();
        HardwareProfile panel = hardware.profile();
        if (checked.rows() > panel.panelRows()) {
            throw new OperationException(OperationError.of(ErrorCode.CIRCUIT_TOO_TALL,
                    "rows", checked.rows(), "max", panel.panelRows()));
        }
        if (checked.columns() > panel.maxColumns()) {
            throw new OperationException(OperationError.of(ErrorCode.CIRCUIT_TOO_LONG,
                    "columns", checked.columns(), "max", panel.maxColumns()));
        }
        return hardware.adapt(checked);
    }

    /**
     * Comme {@link #prepare(BinaryRepresentation)}, pour une suite d'images ou une vitesse choisie.
     *
     * <ul>
     *   <li>Une seule image et {@code imagesPerStep} = 0 : comportement du montage, inchangé (image fixe,
     *       ou défilement à sa vitesse propre).</li>
     *   <li>Une seule image plus large que le panneau et {@code imagesPerStep} &gt; 0 : défilement dont
     *       chaque position est tenue {@code imagesPerStep} images.</li>
     *   <li>Plusieurs images : animation, chaque image tenue {@code imagesPerStep} images (0 :
     *       automatique, le cycle remplit les images lues).</li>
     * </ul>
     *
     * @throws OperationException CIRCUIT_TOO_TALL, CIRCUIT_TOO_LONG, ANIMATION_FRAME_TOO_WIDE,
     *         ANIMATION_TOO_LONG, ou un défaut d'intégrité (MSG-19)
     */
    public HardwareAdaptedOutput prepare(List<BinaryRepresentation> frames, int imagesPerStep) {
        if (frames.isEmpty() || imagesPerStep < 0) {
            throw new IllegalArgumentException("au moins une image, et une durée positive ou nulle");
        }
        if (frames.size() == 1 && imagesPerStep == 0) {
            return prepare(frames.getFirst());
        }
        HardwareProfile panel = hardware.profile();
        List<BinaryRepresentation> steps;
        if (frames.size() == 1) {
            BinaryRepresentation band = integrity.validate(frames.getFirst()).orThrow();
            checkHeight(band, panel);
            if (band.columns() > panel.maxColumns()) {
                throw new OperationException(OperationError.of(ErrorCode.CIRCUIT_TOO_LONG,
                        "columns", band.columns(), "max", panel.maxColumns()));
            }
            steps = band.columns() > panel.panelColumns()
                    ? PlaybackComposer.scrollSteps(band, panel.panelColumns()) : List.of(band);
        } else {
            steps = new ArrayList<>(frames.size());
            for (int i = 0; i < frames.size(); i++) {
                BinaryRepresentation frame = integrity.validate(frames.get(i)).orThrow();
                checkHeight(frame, panel);
                if (frame.columns() > panel.panelColumns()) {
                    throw new OperationException(OperationError.of(ErrorCode.ANIMATION_FRAME_TOO_WIDE,
                            "frame", i + 1, "columns", frame.columns(), "max", panel.panelColumns()));
                }
                steps.add(frame);
            }
        }
        int hold = imagesPerStep == 0 ? PlaybackComposer.automaticImagesPerStep(panel, steps.size()) : imagesPerStep;
        long images = (long) steps.size() * hold;
        if (images > panel.imagesRead()) {
            throw new OperationException(OperationError.of(ErrorCode.ANIMATION_TOO_LONG,
                    "images", images, "max", panel.imagesRead()));
        }
        return PlaybackComposer.compose(hardware, steps, hold);
    }

    private static void checkHeight(BinaryRepresentation image, HardwareProfile panel) {
        if (image.rows() > panel.panelRows()) {
            throw new OperationException(OperationError.of(ErrorCode.CIRCUIT_TOO_TALL,
                    "rows", image.rows(), "max", panel.panelRows()));
        }
    }

    /** Écrit les fichiers d'une suite d'images (voir {@link #prepare(List, int)}). */
    public ExportedFiles execute(List<BinaryRepresentation> frames, int imagesPerStep, Path folder, String baseName) {
        List<Path> files = targets(folder, baseName);
        HardwareAdaptedOutput content = prepare(frames, imagesPerStep);
        for (int i = 0; i < files.size(); i++) {
            writer.write(files.get(i), content.memory(i));
        }
        return new ExportedFiles(files, content.profile().bytesPerMemory());
    }

    /** MSG-12 pour une suite d'images : seulement si TOUTES sont éteintes. */
    public List<OperationError> warnings(List<BinaryRepresentation> frames) {
        for (BinaryRepresentation frame : frames) {
            if (warnings(frame).isEmpty()) {
                return List.of();
            }
        }
        return List.of(OperationError.of(ErrorCode.PATTERN_ALL_OFF));
    }

    /** Les fichiers que l'export écrira dans le dossier : « nom_MÉMOIRE.bin », un par mémoire du montage. */
    public List<Path> targets(Path folder, String baseName) {
        Objects.requireNonNull(folder, "folder");
        Objects.requireNonNull(baseName, "baseName");
        if (baseName.isBlank()) {
            throw new IllegalArgumentException("nom de fichier vide");
        }
        String base = baseName.strip();
        return hardware.profile().memories().stream()
                .map(memory -> folder.resolve(base + "_" + memory.name() + ".bin")).toList();
    }

    /**
     * Écrit les fichiers l'un après l'autre. Si l'un échoue, les précédents sont déjà écrits : l'erreur
     * remonte (MSG-06, MSG-07 ou MSG-18 nomme le fichier) et il faut tout réexporter.
     */
    public ExportedFiles execute(BinaryRepresentation binary, Path folder, String baseName) {
        List<Path> files = targets(folder, baseName);
        HardwareAdaptedOutput content = prepare(binary);
        for (int i = 0; i < files.size(); i++) {
            writer.write(files.get(i), content.memory(i));
        }
        return new ExportedFiles(files, content.profile().bytesPerMemory());
    }

    /**
     * PROPOSITION membre 4 (hors F-2, à valider avec Tasse) : avertissements à afficher avant
     * l'export, sans le bloquer. Aujourd'hui : PATTERN_ALL_OFF (MSG-12) si aucune LED n'est allumée.
     */
    public List<OperationError> warnings(BinaryRepresentation binary) {
        Objects.requireNonNull(binary, "binary");
        for (byte b : binary.payload()) {
            if (b != 0) {
                return List.of();
            }
        }
        return List.of(OperationError.of(ErrorCode.PATTERN_ALL_OFF));
    }
}
