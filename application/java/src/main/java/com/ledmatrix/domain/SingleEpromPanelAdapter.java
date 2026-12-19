// PROPOSITION du membre 4 (15 déc. 2026), à valider par Rolainn : le SDD classe C14 « Future ».
package com.ledmatrix.domain;

import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

/**
 * Adaptateur du montage à UNE EPROM du membre 4 (projet Proteus « Pharmacie ») :
 *
 * <ul>
 *   <li>panneau de 16 × 16 LED : modules M0 (haut gauche), M1 (haut droite), M2 (bas gauche), M3 (bas droite) ;</li>
 *   <li>un compteur 74HC4040 (U1) donne les adresses A0 à A11 d'une seule 27C64 (U7) ; A12 est à la masse :
 *       seuls les 4 096 premiers octets sont lus, soit 128 écrans de 32 octets ;</li>
 *   <li>A0 à A2 choisissent la LIGNE du module, A3 et A4 le module (74HC138 U2 à U6) ;</li>
 *   <li>D0 à D7 pilotent les colonnes : bit 0 = colonne de gauche, 1 = LED allumée.</li>
 * </ul>
 *
 * <p>Correspondance relue sur les fichiers qui fonctionnent sur ce montage (croix, cœur, une LED).</p>
 *
 * <p>Vitesse : ce circuit n'a pas de diviseur, il change d'écran à chaque balayage (32 coups d'horloge).
 * Un motif de plus de 16 colonnes fait donc UN SEUL passage, étalé sur les 128 écrans : chaque
 * position est répétée le plus longtemps possible. Un passage compte colonnes + 16 positions (le
 * texte entre par la droite et sort par la gauche).</p>
 */
public final class SingleEpromPanelAdapter implements HardwareAdapter {

    private static final int ROWS = 16;
    private static final int COLUMNS = 16;
    /** Octets par écran : 4 modules de 8 lignes (adresses A0 à A4). */
    private static final int BYTES_PER_SCREEN = 32;
    /** Taille d'une 27C64 : 8 Kio. */
    private static final int EPROM_BYTES = 8192;
    /** Écrans réellement lus (A12 à la masse : 4 096 octets / 32). */
    private static final int SCREENS_READ = 128;
    /** Au-delà, les colonnes + 16 positions ne tiennent plus dans 128 écrans. */
    private static final int MAX_COLUMNS = SCREENS_READ - COLUMNS;

    /** Horloge à 2 000 Hz, 32 coups par écran : la boucle dure 2,05 s. */
    private static final double SCREEN_SECONDS = 32 / 2000.0;

    private static final HardwareProfile PROFILE = new HardwareProfile(
            "Panneau 16 × 16, une EPROM U7", ROWS, COLUMNS, MAX_COLUMNS,
            List.of(new HardwareMemory("U7", "C1-C16", "EPROM U7")),
            EPROM_BYTES, SCREENS_READ, SCREEN_SECONDS,
            IntStream.range(0, BYTES_PER_SCREEN).mapToObj(SingleEpromPanelAdapter::ledsAt).toList(),
            "Une ligne d'un module 8 × 8 par octet, bit 0 = LED de gauche ; 32 octets par image ; "
                    + "1 = allumée ; ni en-tête ni métadonnée. Programmez « _U7 » dans U7.");

    private static String ledsAt(int address) {
        int module = address / 8;
        int row = address % 8 + 1 + (module >= 2 ? 8 : 0);
        return "L" + row + (module % 2 == 0 ? ", C1-C8" : ", C9-C16");
    }

    @Override
    public HardwareProfile profile() {
        return PROFILE;
    }

    @Override
    public HardwareAdaptedOutput adapt(BinaryRepresentation logical) {
        Objects.requireNonNull(logical, "logical");
        int rows = logical.rows();
        int columns = logical.columns();
        if (rows > ROWS) {
            throw new IllegalArgumentException("le montage a " + ROWS + " lignes ; le motif en a " + rows);
        }
        if (columns > MAX_COLUMNS) {
            throw new IllegalArgumentException("au plus " + MAX_COLUMNS + " colonnes ; le motif en a " + columns);
        }
        byte[] payload = logical.payload();
        boolean scrolling = columns > COLUMNS;
        int steps = scrolling ? columns + COLUMNS : 1;

        byte[] u7 = new byte[EPROM_BYTES];
        for (int screen = 0; screen < SCREENS_READ; screen++) {
            // Étalement : la position avance de 0 à steps - 1 pendant les 128 écrans.
            int shift = scrolling ? screen * steps / SCREENS_READ - COLUMNS : 0;   // colonne du motif vue en x = 0
            for (int x = 0; x < COLUMNS; x++) {
                int column = shift + x;
                if (column < 0 || column >= columns) {
                    continue;
                }
                for (int row = 0; row < rows; row++) {
                    int logicalByte = payload[row * logical.bytesPerRow() + column / 8];
                    if ((logicalByte & (0x80 >>> (column % 8))) != 0) {
                        int module = (row >= 8 ? 2 : 0) + (x >= 8 ? 1 : 0);
                        u7[screen * BYTES_PER_SCREEN + module * 8 + row % 8] |= (byte) (1 << (x % 8));
                    }
                }
            }
        }
        int half = EPROM_BYTES / 2;
        System.arraycopy(u7, 0, u7, half, half);
        return scrolling
                ? new HardwareAdaptedOutput(PROFILE, List.of(u7), SCREENS_READ, 1, steps)
                : new HardwareAdaptedOutput(PROFILE, List.of(u7), 1, SCREENS_READ);
    }
}
