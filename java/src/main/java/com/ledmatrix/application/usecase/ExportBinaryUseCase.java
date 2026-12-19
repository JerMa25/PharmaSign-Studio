package com.ledmatrix.application.usecase;

import com.ledmatrix.application.port.BinaryFileWriterPort;
import com.ledmatrix.application.validation.BinaryIntegrityValidator;
import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.AnimationComposer;
import com.ledmatrix.domain.BinaryRepresentation;
import com.ledmatrix.domain.HardwareAdaptedOutput;
import com.ledmatrix.domain.HardwareAdapter;
import com.ledmatrix.domain.HardwareProfile;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * OS-06, étapes 5 et 6 (SDD) : écrire les fichiers à programmer dans les EPROM.
 *
 * <p>ÉCART AU SDD décidé par l'utilisatrice le 15 déc. 2026 : au lieu du .bin logique unique
 * (F-2 : execute(binary, destination)), l'export produit un fichier « nom_MÉMOIRE.bin » par mémoire
 * du montage. Le montage est reçu par le constructeur (HardwareAdapter, composant C14 du SDD) :
 * cette classe ne sait pas lequel c'est. La représentation logique du SDD reste l'étape intermédiaire.</p>
 *
 * <p>Ordre : contrôle d'intégrité du binaire logique (R-11), contrôle des limites du montage
 * (messages pour l'utilisateur), adaptation, puis écriture sûre de chaque fichier. Si une étape échoue
 * avant l'écriture, rien n'est écrit. La confirmation d'écrasement est faite avant, par l'interface.</p>
 */
public final class ExportBinaryUseCase {

    private final BinaryFileWriterPort writer;
    private final HardwareAdapter hardware;
    private final BinaryIntegrityValidator integrity = new BinaryIntegrityValidator();

    public ExportBinaryUseCase(BinaryFileWriterPort writer, HardwareAdapter hardware) {
        this.writer = Objects.requireNonNull(writer);
        this.hardware = Objects.requireNonNull(hardware);
    }

    /** Le montage pour lequel on exporte (dimensions, mémoires, libellés pour l'interface). */
    public HardwareProfile profile() {
        return hardware.profile();
    }

    /**
     * Contrôle puis adapte au montage, sans rien écrire : l'interface s'en sert pour afficher les
     * octets (étape 3) et le résumé de l'export.
     *
     * @throws OperationException CIRCUIT_TOO_TALL, CIRCUIT_TOO_LONG, ou un défaut d'intégrité (MSG-19)
     */
    public HardwareAdaptedOutput prepare(BinaryRepresentation binary) {
        return hardware.adapt(check(binary, hardware.profile().maxColumns()));
    }

    /**
     * Même contrôle et même adaptation pour une animation (proposition du 16 déc. 2026) : chaque image doit
     * tenir sur le panneau.
     */
    public HardwareAdaptedOutput prepareAnimation(List<BinaryRepresentation> frames) {
        int width = hardware.profile().panelColumns();
        return new AnimationComposer(hardware).compose(frames.stream().map(f -> check(f, width)).toList());
    }

    private BinaryRepresentation check(BinaryRepresentation binary, int maxColumns) {
        Objects.requireNonNull(binary, "binary");
        BinaryRepresentation checked = integrity.validate(binary).orThrow();
        HardwareProfile panel = hardware.profile();
        if (checked.rows() > panel.panelRows()) {
            throw new OperationException(OperationError.of(ErrorCode.CIRCUIT_TOO_TALL,
                    "rows", checked.rows(), "max", panel.panelRows()));
        }
        if (checked.columns() > maxColumns) {
            throw new OperationException(OperationError.of(ErrorCode.CIRCUIT_TOO_LONG,
                    "columns", checked.columns(), "max", maxColumns));
        }
        return checked;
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
        return write(prepare(binary), folder, baseName);
    }

    /** Écrit une animation dans les mêmes fichiers qu'un motif (proposition du 16 déc. 2026). */
    public ExportedFiles executeAnimation(List<BinaryRepresentation> frames, Path folder, String baseName) {
        return write(prepareAnimation(frames), folder, baseName);
    }

    private ExportedFiles write(HardwareAdaptedOutput content, Path folder, String baseName) {
        List<Path> files = targets(folder, baseName);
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
