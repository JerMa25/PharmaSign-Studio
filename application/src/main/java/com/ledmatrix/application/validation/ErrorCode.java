package com.ledmatrix.application.validation;

/**
 * Codes d'erreur et d'avertissement du composant C12 (SDD § 3.3.4 et § 7.2).
 *
 * <p>Un code dit CE QUI s'est passé, sans phrase : la phrase est fabriquée
 * à part par {@link ErrorMessages}, à partir d'un fichier de textes. C'est
 * ce qui permettra de traduire l'application en anglais (UXD, D-18) sans
 * toucher au code.</p>
 *
 * <p>Liste PROPOSÉE par le membre 4, à valider par Rolainn (le SDD ne
 * l'énumère pas).</p>
 */
public enum ErrorCode {

    // --- Saisie des dimensions (FR-27) ---
    EMPTY_FIELD("MSG-02", Severity.ERROR),
    NOT_AN_INTEGER("MSG-02", Severity.ERROR),
    DIMENSION_OUT_OF_RANGE("MSG-01", Severity.ERROR),

    // --- Texte (FR-11 à FR-14) ---
    TEXT_EMPTY("MSG-04", Severity.ERROR),
    UNSUPPORTED_CHARACTER("MSG-03", Severity.WARNING),   // l'opération continue
    MATRIX_TOO_SHORT("MSG-13", Severity.ERROR),
    TEXT_TOO_WIDE("MSG-14", Severity.ERROR),             // limite de 256 colonnes (UXD D-08) ; R-01 tranché le 15 déc. : bande (D-02)

    // --- Fichiers (FR-17 à FR-20, FR-25, FR-26, FR-28) ---
    FILE_NOT_FOUND("MSG-09", Severity.ERROR),
    PATTERN_NOT_FOUND("MSG-16", Severity.ERROR),         // PROPOSITION : motif absent de la bibliothèque (aucun MSG dédié)
    LIBRARY_UNAVAILABLE("MSG-16", Severity.ERROR),       // bibliothèque intégrée illisible (maquette 14, cas 5 : « Réessayer »)
    PROJECT_UNREADABLE("MSG-08", Severity.ERROR),
    UNSUPPORTED_SCHEMA_VERSION("MSG-15", Severity.ERROR),   // version plus récente (UXD mise à jour du 14 déc.)
    WRITE_FAILED("MSG-06", Severity.ERROR),              // écriture impossible à COMMENCER (dossier absent, droits)
    WRITE_INTERRUPTED("MSG-18", Severity.ERROR),         // écriture commencée puis interrompue ; ancien fichier intact
    DISK_FULL("MSG-07", Severity.ERROR),

    // --- Binaire (FR-21 à FR-25, SDD § 8) ---
    PATTERN_ALL_OFF("MSG-12", Severity.WARNING),         // export possible, mais que des zéros
    INVALID_PATTERN(null, Severity.ERROR),               // anomalie du programme
    INVALID_PROJECT(null, Severity.ERROR),               // projet incohérent à l'enregistrement (anomalie du programme)
    ENGINE_RESULT_INCONSISTENT("MSG-19", Severity.ERROR),   // taille fausse renvoyée par le moteur
    PADDING_BITS_NOT_ZERO("MSG-19", Severity.ERROR),     // contrôle d'intégrité du SDD § 8

    // --- Montage de l'équipe (export U4 / U5, décision du 15 déc. ; PROPOSITION : aucun MSG dans l'UXD, texte à faire valider par Saturation) ---
    CIRCUIT_TOO_TALL(null, Severity.ERROR),              // plus de lignes que le panneau (16 pour le montage de l'équipe)
    CIRCUIT_TOO_LONG(null, Severity.ERROR),              // plus large que le maximum du montage (240 pour celui de l'équipe)
    ANIMATION_TOO_LONG(null, Severity.ERROR),            // cycle d'animation ou de défilement plus long que les images lues
    ANIMATION_FRAME_TOO_WIDE(null, Severity.ERROR);      // image d'animation plus large que le panneau              // plus large que le maximum du montage (240 pour celui de l'équipe)

    /** Gravité : une ERREUR bloque l'opération, un AVERTISSEMENT la laisse continuer. */
    public enum Severity { ERROR, WARNING }

    private final String uxdMessageId;
    private final Severity severity;

    ErrorCode(String uxdMessageId, Severity severity) {
        this.uxdMessageId = uxdMessageId;
        this.severity = severity;
    }

    /** Identifiant du message de l'UXD (ex. "MSG-01"), ou null s'il n'y en a pas. */
    public String uxdMessageId() {
        return uxdMessageId;
    }

    public Severity severity() {
        return severity;
    }

    public boolean isBlocking() {
        return severity == Severity.ERROR;
    }
}
