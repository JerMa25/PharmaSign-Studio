# Brouillon de contrat des services du membre 4

Dec 14, 2026 · Membre 4

Ce brouillon propose les échanges entre mes services, le cœur du membre 1 et l'interface du membre 3. C'est une proposition à corriger : le SDD du membre 1 reste l'autorité (T03). Les noms viennent du prototype déjà testé (48 tests).

## Ce dont j'ai besoin du membre 1

Il me faut quatre opérations sur un motif et une fonction de moteur. Je n'ai pas besoin de savoir comment il stocke les LED à l'intérieur.

| Besoin | Proposition | Utilisé par |
| --- | --- | --- |
| Connaître la taille | `motif.lignes`, `motif.colonnes` (entiers) | Validation, sauvegarde, export |
| Lire une LED | `motif.est_allumee(ligne, colonne)` → booléen, numérotation à partir de 0 | Sauvegarde, motif éteint (MSG-12) |
| Créer un motif à partir de lignes | `Motif.depuis_lignes(["..#..", ".###."])`, « # » = allumée | Chargement .motif, conversion de texte |
| Exporter en lignes | `motif.vers_lignes()` → liste de chaînes « # » et « . » | Sauvegarde .motif (D-11) |
| Moteur binaire | `generer_binaire(motif)` → octets ; taille = lignes × arrondi\_sup(colonnes / 8) selon D-12 | Export .bin, vue binaire |

Si la classe du membre 1 offre déjà l'équivalent sous d'autres noms, j'écris un petit adaptateur de mon côté : un seul fichier à changer (`motif_provisoire.py`).

Pour le moteur, j'ai besoin de savoir quelles erreurs il peut lever, et s'il refuse lui-même un motif invalide ou s'il compte sur ma validation.

## Ce que j'offre au membre 3

L'interface appelle six fonctions. Chacune renvoie un résultat en cas de réussite. Sinon, elle lève une `ErreurService` qui porte un code et des détails, jamais une phrase.

| Fonction | Paramètres | Renvoie | Erreurs possibles | Écrans |
| --- | --- | --- | --- | --- |
| `valider_dimensions(lignes, colonnes)` | Valeurs saisies, texte ou entier | `(lignes, colonnes)` en entiers | CHAMP\_VIDE, PAS\_UN\_ENTIER, DIMENSION\_HORS\_LIMITES | SCR-02, SCR-09 |
| `caracteres_non_pris_en_charge(texte, police)` | Texte en cours de saisie | Liste de `(position, caractère)` à surligner | Aucune | SCR-06 |
| `convertir_texte(texte, lignes, colonnes, police, remplacement, echelle)` | Texte, taille de la matrice, `echelle` 1 ou 2 | `(motif, non_pris_en_charge)` | TEXTE\_VIDE, MATRICE\_TROP\_BASSE, TEXTE\_TROP\_LONG, erreurs de dimensions | SCR-06 |
| `sauvegarder(chemin, motif, nom, origine, texte_source)` | Chemin choisi dans le dialogue, motif courant | Rien | ECRITURE\_IMPOSSIBLE, DISQUE\_PLEIN | SCR-01, SCR-11 |
| `charger(chemin)` | Chemin choisi | Données du projet : nom, lignes, colonnes, origine, texte source, cellules | FICHIER\_INTROUVABLE, PROJET\_ILLISIBLE, VERSION\_NON\_PRISE\_EN\_CHARGE | SCR-01 |
| `exporter(motif, chemin, moteur)` | Motif courant, chemin choisi | `{taille, avertissement}`, avertissement `MOTIF_ETEINT` ou rien | ECRITURE\_IMPOSSIBLE, DISQUE\_PLEIN, RESULTAT\_MOTEUR\_INCOHERENT | SCR-10 |

Trois règles communes :

- Une fonction qui échoue ne modifie ni le motif ni le fichier déjà présent sur le disque (CA-05).
- Le délai de 300 ms avant la conversion du texte est géré par l'interface : mes fonctions répondent immédiatement.
- Les écritures passent par un fichier temporaire, puis par un renommage, pour qu'un enregistrement coupé n'abîme jamais l'ancien fichier.

## Codes d'erreur

C'est l'interface qui transforme chaque code en texte de l'UXD. Cela garde la traduction possible (D-18). Deux codes n'ont pas de message, car ils signalent une anomalie du programme et non une erreur de l'utilisateur.

| Code | Détails fournis | Message UXD |
| --- | --- | --- |
| CHAMP\_VIDE | champ | MSG-02 |
| PAS\_UN\_ENTIER | champ | MSG-02 |
| DIMENSION\_HORS\_LIMITES | champ, valeur, min, max | MSG-01 |
| TEXTE\_VIDE | — | MSG-04 |
| MATRICE\_TROP\_BASSE | requis, lignes | MSG-13 |
| TEXTE\_TROP\_LONG | largeur, max | Aucun : à créer par le membre 2 |
| ECRITURE\_IMPOSSIBLE | detail | MSG-06 |
| DISQUE\_PLEIN | detail | MSG-07 |
| FICHIER\_INTROUVABLE | chemin | MSG-09 |
| PROJET\_ILLISIBLE | raison | MSG-08 |
| VERSION\_NON\_PRISE\_EN\_CHARGE | version | MSG-08 |
| MOTIF\_INVALIDE | raison | Aucun : anomalie à corriger |
| RESULTAT\_MOTEUR\_INCOHERENT | obtenu, attendu | Aucun : anomalie à corriger |

Le caractère non pris en charge (MSG-03) et le motif éteint (MSG-12) ne sont pas des erreurs : l'opération réussit et renvoie un avertissement.

## Points à trancher avant de figer le contrat

Sept réponses suffisent pour figer ce contrat.

| Question | À qui | Valeur provisoire dans le prototype |
| --- | --- | --- |
| Les noms et méthodes de la classe Motif conviennent-ils ? | Membre 1 | Liste de chaînes « # » et « . » |
| Nom, entrée, sortie et erreurs du moteur binaire ; organisation D-12 confirmée ? | Membre 1 | Oracle D-12 utilisé comme faux moteur |
| Bornes des dimensions (D-08) | Membre 1 | 1 à 64 lignes, 1 à 256 colonnes |
| Un motif issu d'un texte peut-il être plus large que la matrice (D-02) ? | Membre 1 | Oui, jusqu'à 256 colonnes |
| Format .motif (D-11) confirmé ? | Membre 1 | JSON UTF-8, version 1 |
| Caractère inconnu : colonne vide (D-10) ou espace (MSG-03) ? | Membre 2 | Les deux sont possibles, au choix par un paramètre |
| Le membre 3 accepte-t-il des codes d'erreur plutôt que des phrases ? | Membre 3 | Codes |

Dès que ces réponses arrivent, je mets à jour `parametres.py` et `motif_provisoire.py`, puis je relance les 48 tests.
