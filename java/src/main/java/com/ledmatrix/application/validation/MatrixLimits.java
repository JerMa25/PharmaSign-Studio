package com.ledmatrix.application.validation;

/**
 * Bornes des dimensions d'une matrice, centralisées ici (SDD CON-01 :
 * « la validation doit centraliser ces limites »).
 *
 * <p>Les valeurs par défaut viennent de la PROPOSITION D-08 de l'UXD. Le SDD
 * ne les a pas encore fixées (risque R-03) : le jour où l'équipe tranche, on
 * ne change que {@link #PROVISIONAL}.</p>
 */
public record MatrixLimits(int minRows, int maxRows, int minColumns, int maxColumns) {

    public static final MatrixLimits PROVISIONAL = new MatrixLimits(1, 64, 1, 256);

    public MatrixLimits {
        if (minRows < 1 || minColumns < 1 || maxRows < minRows || maxColumns < minColumns) {
            throw new IllegalArgumentException("bornes incohérentes");
        }
    }
}
