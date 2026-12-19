// Adaptation matérielle (C14), ajoutée le 15 déc. 2026 par le membre 4 (décision de l'utilisatrice).
package com.ledmatrix.domain;

import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

/**
 * Adaptateur du montage de l'équipe (docs/equipe/equipe_montage, schéma Proteus du 14 déc. 2026) :
 *
 * <ul>
 *   <li>panneau de 16 × 16 LED (quatre modules 8 × 8) ;</li>
 *   <li>U4 (27C64) pilote les colonnes 1 à 8 par U6 (ULN2803), U5 les colonnes 9 à 16 par U7 ;</li>
 *   <li>le compteur (74LS393) donne les adresses A0 à A3 : 16 octets par image ; les bits suivants
 *       font avancer les images ; A12 est à la masse : seuls les 4 096 premiers octets sont lus.</li>
 * </ul>
 *
 * <p>Correspondance, relue sur les fichiers qui fonctionnent sur le montage : dans une image,
 * l'adresse a (0 à 15) décrit la colonne (a mod 8) + 1 de son EPROM, pour les lignes 1 à 8 si
 * a &lt; 8, 9 à 16 sinon ; le bit b de l'octet est la ligne b (+ 8) ; 1 = LED allumée.</p>
 *
 * <p>Il part des octets LOGIQUES du SDD (aucune relecture du motif) :
 * le moteur LogicalBinaryEncoder reste la seule source de vérité sur les cellules allumées.</p>
 *
 * <ul>
 *   <li>Motif de 16 colonnes au plus : image fixe, placée en haut à gauche, recopiée dans les
 *       512 images (le panneau l'affiche en continu).</li>
 *   <li>Motif plus large : défilement précalculé, comme dans pharmacie_de_la_gare. À l'image f,
 *       la colonne x du panneau montre la colonne f − 16 + x du motif : le texte entre par la
 *       droite et avance d'une colonne par image ; un cycle dure colonnes + 16 images (départ et
 *       arrivée sur un panneau vide). Les cycles sont répétés en entier dans les 256 images lues,
 *       le reste est éteint : la boucle du compteur ne coupe jamais un cycle.</li>
 *   <li>Les 4 096 derniers octets recopient les 4 096 premiers : le résultat est le même que A12
 *       soit à la masse (schéma) ou relié au compteur.</li>
 * </ul>
 */
public final class TwoEpromPanelAdapter implements HardwareAdapter {

    private static final int ROWS = 16;
    private static final int COLUMNS = 16;
    /** Octets par image et par EPROM (adresses A0 à A3). */
    private static final int BYTES_PER_IMAGE = 16;
    /** Taille d'une 27C64 : 8 Kio. */
    private static final int EPROM_BYTES = 8192;
    /** Images réellement lues (A12 à la masse : 4 096 octets / 16). */
    private static final int IMAGES_READ = 256;
    /** Largeur maximale d'un motif qui défile : un cycle (colonnes + 16 images) doit tenir dans 256 images. */
    private static final int MAX_COLUMNS = IMAGES_READ - COLUMNS;

    /** Fréquence de l'horloge, en hertz : rapport de l'équipe sur le montage Proteus, § 5.3 (réglage appliqué). */
    private static final double CLOCK_HZ = 2516;
    /** Coups d'horloge par image : 16 positions balayées, 8 fois de suite (U8:A, sortie Q10 ; même rapport, § 4.1 et 5.3). */
    private static final int CLOCKS_PER_IMAGE = BYTES_PER_IMAGE * 8;
    private static final double IMAGE_SECONDS = CLOCKS_PER_IMAGE / CLOCK_HZ;

    private static final HardwareProfile PROFILE = new HardwareProfile(
            "Panneau 16 × 16, EPROM U4 et U5", ROWS, COLUMNS, MAX_COLUMNS,
            List.of(new HardwareMemory("U4", "C1-C8", "EPROM U4"), new HardwareMemory("U5", "C9-C16", "EPROM U5")),
            EPROM_BYTES, IMAGES_READ, IMAGE_SECONDS,
            IntStream.range(0, BYTES_PER_IMAGE).mapToObj(TwoEpromPanelAdapter::ledsAt).toList(),
            "Une colonne du panneau par octet, bit 0 = LED du haut ; 16 octets par image ; "
                    + "1 = allumée ; ni en-tête ni métadonnée. Programmez « _U4 » dans U4 et « _U5 » dans U5.");

    private static String ledsAt(int address) {
        int column = address % 8 + 1;
        return "C" + column + " et C" + (column + 8) + (address < 8 ? ", L1-L8" : ", L9-L16");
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
        int bytesPerRow = logical.bytesPerRow();
        boolean scrolling = columns > COLUMNS;
        int cycle = scrolling ? columns + COLUMNS : 1;
        int repetitions = IMAGES_READ / cycle;
        int imagesUsed = scrolling ? repetitions * cycle : IMAGES_READ;

        byte[] u4 = new byte[EPROM_BYTES];
        byte[] u5 = new byte[EPROM_BYTES];
        for (int image = 0; image < imagesUsed; image++) {
            int shift = scrolling ? image % cycle - COLUMNS : 0;   // colonne du motif vue en x = 0
            for (int x = 0; x < COLUMNS; x++) {
                int column = shift + x;
                if (column < 0 || column >= columns) {
                    continue;
                }
                byte[] eprom = x < 8 ? u4 : u5;
                for (int row = 0; row < rows; row++) {
                    int logicalByte = payload[row * bytesPerRow + column / 8];
                    if ((logicalByte & (0x80 >>> (column % 8))) != 0) {
                        int address = image * BYTES_PER_IMAGE + x % 8 + (row >= 8 ? 8 : 0);
                        eprom[address] |= (byte) (1 << (row % 8));
                    }
                }
            }
        }
        int half = EPROM_BYTES / 2;
        System.arraycopy(u4, 0, u4, half, half);
        System.arraycopy(u5, 0, u5, half, half);
        return new HardwareAdaptedOutput(PROFILE, List.of(u4, u5), cycle, repetitions);
    }
}
