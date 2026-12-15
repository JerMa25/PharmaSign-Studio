package com.ledmatrix.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.ledmatrix.domain.CellState;
import com.ledmatrix.domain.HardwareAdaptedOutput;
import com.ledmatrix.domain.TwoEpromPanelAdapter;
import com.ledmatrix.domain.LogicalBinaryEncoderImpl;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternOrigin;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * TC-50 : nos fichiers U4 / U5 sont identiques, octet par octet, à ceux qui fonctionnent sur le
 * montage de l'équipe. Les fichiers de référence (pharmacie_de_la_gare et film_pharmacie_16, U4 et
 * U5) sont cherchés comme l'indique {@link #referenceFolder()} : sans eux, ce test est ignoré, et les octets recopiés dans
 * TwoEpromPanelAdapterTest restent vérifiés partout.
 *
 * <p>Le texte de pharmacie_de_la_gare défile d'une colonne par image ; ses 204 premières images
 * sont un défilement pur d'une bande de 188 colonnes. On relit cette bande dans le fichier
 * (colonne de droite du panneau, image après image), on la redonne à notre encodeur, et on compare
 * les 204 images produites aux 204 images du fichier.</p>
 */
class MontageReferenceTest {

    private static final Path FOLDER = referenceFolder();
    private static final int BAND_COLUMNS = 188;

    /**
     * Dossier des fichiers de référence : la variable d'environnement MONTAGE_REFERENCE si elle est
     * posée, sinon le dossier montage/ du dépôt, sinon l'ancien emplacement du poste du membre 4.
     */
    private static Path referenceFolder() {
        String chosen = System.getenv("MONTAGE_REFERENCE");
        if (chosen != null && !chosen.isBlank()) {
            return Path.of(chosen);
        }
        Path legacy = Path.of("..", "docs", "equipe", "equipe_montage");
        return Files.isDirectory(legacy) ? legacy : Path.of("..", "montage");
    }

    @Test
    @DisplayName("TC-50 : texte défilant de pharmacie_de_la_gare reproduit à l'identique (204 images, U4 et U5)")
    void texteDefilant() throws IOException {
        Path u4File = FOLDER.resolve("pharmacie_de_la_gare_U4.bin");
        Path u5File = FOLDER.resolve("pharmacie_de_la_gare_U5.bin");
        assumeTrue(Files.isReadable(u4File) && Files.isReadable(u5File), "fichiers de référence absents de ce poste");
        byte[] u4 = Files.readAllBytes(u4File);
        byte[] u5 = Files.readAllBytes(u5File);

        // Relecture de la bande : la colonne c entre par la droite (colonne 16) à l'image c + 1.
        Pattern band = new Pattern(UUID.randomUUID(), "gare", PatternOrigin.TEXT,
                new MatrixConfiguration(16, BAND_COLUMNS), null);
        for (int c = 0; c < BAND_COLUMNS; c++) {
            for (int row = 0; row < 16; row++) {
                int address = (c + 1) * 16 + 7 + (row >= 8 ? 8 : 0);   // colonne 16 du panneau → U5, colonne 8 du module
                if (((u5[address] >> (row % 8)) & 1) == 1) {
                    band.setCellState(row, c, CellState.ON);
                }
            }
        }

        HardwareAdaptedOutput ours = new TwoEpromPanelAdapter().adapt(new LogicalBinaryEncoderImpl().encode(band));
        assertEquals(BAND_COLUMNS + 16, ours.cycleImages());
        int bytes = ours.cycleImages() * 16;
        HexFormat hex = HexFormat.ofDelimiter(" ").withUpperCase();
        assertEquals(hex.formatHex(Arrays.copyOf(u4, bytes)), hex.formatHex(Arrays.copyOf(ours.memory(0), bytes)), "U4");
        assertEquals(hex.formatHex(Arrays.copyOf(u5, bytes)), hex.formatHex(Arrays.copyOf(ours.memory(1), bytes)), "U5");
    }

    @Test
    @DisplayName("TC-50 : les fichiers de référence ont la taille des nôtres (8 192 octets, une 27C64)")
    void taille() throws IOException {
        for (String name : new String[] {"pharmacie_de_la_gare_U4.bin", "pharmacie_de_la_gare_U5.bin",
                "film_pharmacie_16_U4.bin", "film_pharmacie_16_U5.bin"}) {
            Path file = FOLDER.resolve(name);
            assumeTrue(Files.isReadable(file), "fichiers de référence absents de ce poste");
            assertEquals(8192, Files.size(file), name);
        }
    }
}
