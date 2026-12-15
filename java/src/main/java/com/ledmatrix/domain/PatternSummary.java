// Domaine (C03, C05, C06, C08) conforme au SDD Draft 0.1, figures F-1 et F-2. Écrit par le membre 4
// le 15 déc. 2026, le membre 1 ne livrant pas le domaine (décision de l'utilisatrice).
// Note : l'UXD (§ 16.2) demande d'y ajouter rows et columns ; pas fait ici (F-1 fait foi).
package com.ledmatrix.domain;

/** Résumé d'un motif de la bibliothèque, pour la liste des vignettes (F-1). */
public record PatternSummary(String id, String name, String categoryId) {
}
