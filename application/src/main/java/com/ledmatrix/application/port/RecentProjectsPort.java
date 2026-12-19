package com.ledmatrix.application.port;

import java.util.List;

/**
 * Port des préférences « projets récents » (UXD D-19 et SCR-01, PROPOSITION : absent du SDD ;
 * l'UXD § 16.2 demande ce port). Implémentation : JsonRecentProjects (infrastructure).
 * Une préférence n'est jamais critique : un adaptateur qui échoue renvoie une liste vide.
 */
public interface RecentProjectsPort {

    /** Du plus récent au plus ancien. */
    List<RecentProject> load();

    void store(List<RecentProject> projects);
}
