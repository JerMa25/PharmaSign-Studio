// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
package com.ledmatrix.domain;

/**
 * Configuration de la matrice (C03). Les bornes sont reçues par le constructeur, car le domaine
 * ne dépend d'aucune autre couche : la classe de démarrage lui passe MatrixLimits (R-03, provisoire).
 */
public final class MatrixConfigurationServiceImpl implements MatrixConfigurationService {

    private final int maxRows;
    private final int maxColumns;

    public MatrixConfigurationServiceImpl(int maxRows, int maxColumns) {
        if (maxRows < 1 || maxColumns < 1) {
            throw new IllegalArgumentException("bornes invalides : " + maxRows + " × " + maxColumns);
        }
        this.maxRows = maxRows;
        this.maxColumns = maxColumns;
    }

    @Override
    public boolean isSupported(int rows, int columns) {
        return rows >= 1 && rows <= maxRows && columns >= 1 && columns <= maxColumns;
    }

    @Override
    public MatrixConfiguration configure(int rows, int columns) {
        if (!isSupported(rows, columns)) {
            throw new IllegalArgumentException("dimensions non prises en charge : " + rows + " × " + columns);
        }
        return new MatrixConfiguration(rows, columns);
    }
}
