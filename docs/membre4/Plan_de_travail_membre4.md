# Membre 4 : plan de travail (services et QA)

Dec 14, 2026 · Membre 4

Ce plan décrit tout ton travail de membre 4, de la conception de tes services jusqu'au rapport de tests. Il s'appuie sur la SRS v0.1, l'UXD et le SDD Draft 0.1.

## L'équipe et les documents de référence

| Membre | Rôle | Ce que tu attends de lui ou d'elle |
| --- | --- | --- |
| Rolainn (membre 1) | Architecte et développeur du cœur (SDD, domaine, moteur binaire) | Les classes du domaine, le moteur LogicalBinaryEncoder, les réponses aux points ouverts du SDD |
| Saturation (membre 2) | UI/UX (UXD, parcours, messages) | Les textes des messages, la mise à jour de l'UXD selon le SDD |
| Tasse (membre 3) | Maquettes et interfaces JavaFX | L'accord sur la façon dont l'interface appelle tes cas d'utilisation |
| Toi (membre 4) | Services applicatifs, persistance, export, validation, QA | — |

En cas de contradiction, l'ordre d'autorité est le suivant :

1. **SRS** (SRS-LED-MATRIX-001 v0.1) : ce que le produit doit faire.
2. **SDD** (SDD-LED-MATRIX-001 Draft 0.1, Rolainn) : comment il est construit. Il l'emporte sur l'UXD pour tout ce qui est technique (formats, classes, stack).
3. **UXD** (UXD-LED-MATRIX-001, Saturation, mise à jour du 14 déc. 2026) : ce que voit l'utilisateur (écrans, messages MSG-01 à MSG-19, critères CA-01 à CA-11).

Les trois sont des brouillons non approuvés : chaque réponse obtenue d'un membre est notée avec sa date dans ce plan. Deux fichiers ne servent pas pour ce projet : le « MICROFI Design Handoff » (autre application) et le générateur de la croix de pharmacie (autre format de .bin).

## Décisions arrêtées et points ouverts

Le SDD fixe la technique et les formats. Les limites de taille et les règles du texte restent à trancher.

| Sujet | Décision | Source | Statut |
| --- | --- | --- | --- |
| Langage et outils | Java 25, JavaFX 25, Maven, Jackson (JSON), JUnit | SDD § 3.3.3 | Arrêté |
| Architecture | Monolithe en 4 couches (Présentation, Application, Domaine, Infrastructure), ports et adaptateurs, injection par constructeur | SDD § 3.3 | Arrêté |
| Fichier .bin | Ligne par ligne, MSB-first, chaque ligne sur ceil(colonnes / 8) octets, remplissage à 0, sans en-tête. Vecteurs : 3 × 5 → C8 60 B8 ; 1010101011 → AA C0 | SDD § 5.2.2.2 B | Arrêté |
| Fichier de projet | .ledproj, JSON UTF-8, schemaVersion 1, cellules « 0 » et « 1 », UUID, dates, un motif par fichier | SDD § 5.2.2.2 A | Arrêté (un motif par fichier « à confirmer ») |
| Écriture des fichiers | Fichier temporaire puis remplacement ; confirmation avant d'écraser | SDD § 8, § 9.2 | Arrêté |
| Copie de secours automatique | Exclue du MVP | SDD § 5.2.2.2 A | Arrêté |
| Erreurs | ErrorCode, ValidationResult, OperationError dans C12 ; messages compréhensibles | SDD § 3.3.4, § 7.2 | Arrêté ; la liste des codes reste à écrire |
| Bornes des dimensions | 1-64 lignes × 1-256 colonnes proposé (D-08) | UXD | **Ouvert** (SDD CON-01) |
| Texte : alphabet, espacement, police | 5 × 7, une colonne vide, ASCII + accents + € ° proposés (D-09, D-10) | UXD | **Ouvert** (SDD § 5.3) |
| Texte plus large que la matrice | Bande entière proposée (D-02), mais le SDD lie le motif à la taille de la matrice | UXD contre SDD | **Ouvert, prioritaire** |
| Caractère inconnu | Remplacé par un espace et signalé (D-10 corrigé, MSG-03) | UXD mise à jour du 14 déc. | Tranché par Saturation |
| Seuils de performance | 0,1 s, 1 s, 3 s proposés (D-14) | UXD | **Ouvert** (OPEN-08) |
| Annuler/rétablir, projets récents, bibliothèque | Prévus par l'UXD, sans responsable | UXD | **Ouvert** |

## Ton périmètre dans l'architecture

Tu codes la couche Application et trois adaptateurs d'Infrastructure. Tu utilises le Domaine de Rolainn sans jamais le modifier. Cette découpe est ma lecture du SDD (§ 3.2 et § 7.2) : à faire confirmer par Rolainn.

| Couche | Ce que tu écris (noms du SDD) | Composant | Exigences |
| --- | --- | --- | --- |
| Application | ConfigureMatrixUseCase, CreateOrEditPatternUseCase, ConvertTextToPatternUseCase, GenerateBinaryUseCase, SaveProjectUseCase, OpenProjectUseCase, ExportBinaryUseCase, BrowsePatternLibraryUseCase, LoadPatternUseCase | C02 | Toutes les FR du MVP |
| Application, transversal | ErrorCode, OperationError, ValidationResult et les validateurs | C12 | FR-27, FR-28 |
| Infrastructure | JsonProjectRepository (implémente ProjectRepositoryPort) | C10 | FR-17 à FR-20 |
| Infrastructure | LocalBinaryFileWriter (implémente BinaryFileWriterPort) | C11 | FR-25, FR-26 |
| Infrastructure | ResourceGlyphCatalog (implémente GlyphCatalogPort) et le fichier des glyphes | C06 | FR-11, FR-12 |
| Domaine, texte | TextPatternConverterImpl | C06 | FR-11 à FR-14 |

TextPatternConverterImpl est rangé dans le Domaine par le SDD, alors que la répartition te confie la conversion du texte. Il faut donc le faire confirmer.

Ce que tu **reçois** de Rolainn : MatrixConfiguration, Cell, CellState, Pattern, PatternOrigin, Project, BinaryRepresentation, les services PatternService et MatrixConfigurationService, et le moteur LogicalBinaryEncoder.

Ce que tu **donnes** à Tasse : les 9 cas d'utilisation, chacun avec une méthode `execute(...)`, et les erreurs sous forme d'OperationError.

Une règle de dépendance à retenir pour la soutenance : un cas d'utilisation dépend d'un **port** (une interface), jamais d'un adaptateur concret. Par exemple, SaveProjectUseCase connaît ProjectRepositoryPort mais pas JsonProjectRepository. C'est ce qui permet de tester chaque cas d'utilisation avec un faux port, sans toucher au disque.

## Déjà fait, et à adapter

Le travail fait avant le SDD reste utile : la logique et les données se réutilisent, seul le langage change.

| Livrable | Où | Ce qui reste valable | À adapter |
| --- | --- | --- | --- |
| Police 5 × 7 (133 caractères) | `appli-groupe/membre4/donnees/police_5x7.json` | Tous les dessins | Format GlyphBitmap du SDD : codePoint, width, height, pixels |
| 12 motifs de référence et leurs octets | `donnees/motifs_reference_d12.json` | Les 12 jeux d'octets, conformes au SDD | Ajouter le vecteur 3 × 5 du SDD (C8 60 B8) |
| Prototype Python et 48 tests | `prototype/`, `tests/` | Les algorithmes, les cas de test, l'écriture atomique | À porter en Java et JUnit ; .motif devient .ledproj |
| Plan de tests v0.1 | Doc | 37 cas, traçabilité, anomalies AN-01 à AN-06 | Passer en v0.2 : .ledproj, UUID, dates, confirmation d'écrasement ; retirer TC-37 |
| Brouillon de contrat | Doc | La liste des codes d'erreur, les règles communes | Reprendre les noms du SDD (cas d'utilisation, ports) |

## Risques et points à signaler

Les risques R-01 à R-04 bloquent une partie de ton code tant qu'ils ne sont pas tranchés. Les autres sont des règles à tenir.

| ID | Constat | Conséquence | Action, à qui |
| --- | --- | --- | --- |
| R-01 | Le SDD lie chaque motif à la taille de la matrice ; l'UXD (D-02) veut une bande plus large pour un texte long. Mise à jour du 14 déc. : l'UXD précise que le motif prend alors les dimensions de la bande (limite 256 colonnes, MSG-14) et propose un champ facultatif visibleColumns dans le .ledproj. | On ne sait pas si un texte trop long est coupé, refusé ou s'il agrandit la matrice. | Rolainn tranche. En attendant, refuser avec un code TEXTE\_TROP\_LARGE. |
| R-02 | Qui code TextPatternConverterImpl ? Le SDD le met dans le Domaine, la répartition te le donne. | Risque de double travail ou d'oubli. | Rolainn confirme. |
| R-03 | Les bornes des dimensions ne sont pas fixées. | Tests aux bornes et CA-04 provisoires. | Rolainn adopte D-08 ou propose d'autres valeurs. |
| R-04 | Le dépôt Git et le squelette Maven n'existent pas encore. | Ton code ne peut pas être intégré. | Rolainn initialise ; en attendant, tu travailles dans un projet Maven local aux mêmes noms de paquets. |
| R-05 | L'UXD contredisait le SDD (.motif, « # » et « . », copie de secours). | Tasse pourrait maquetter selon l'UXD. | **Fermé** : l'UXD mise à jour du 14 déc. reprend .ledproj et .bin du SDD (D-11, D-12, D-15). |
| R-06 | Caractère inconnu : colonne vide (D-10) ou espace (MSG-03). | Deux largeurs possibles pour le même texte. | **Fermé** : un espace (UXD mise à jour du 14 déc., D-10). |
| R-07 | Annuler/rétablir, projets récents et bibliothèque (BuiltInPatternCatalog) sans responsable. | Ils risquent de te tomber dessus à la fin. | À attribuer en réunion d'équipe. |
| R-08 | Le .bin du SDD n'a pas le format de la maquette Proteus de la croix (bit de poids faible à gauche, 4 matrices entrelacées). | Un .bin exporté ne s'affichera pas tel quel sur la maquette. | Normal pour le MVP (adaptation matérielle = version future). À dire à l'équipe si la maquette doit être alimentée. |
| R-09 | Oracle de test : comparer l'export au moteur de Rolainn ne prouve rien. | Un moteur faux passerait les tests. | Toujours comparer aux octets écrits à l'avance. |
| R-10 | Aucun seuil de performance ni poste de référence (OPEN-08). | Les mesures ne prouvent rien. | Proposer D-14 et le portable le plus lent du groupe. |
| R-11 | Le SDD ne dit pas qui vérifie « bits de remplissage nuls » avant l'export. | Contrôle oublié. | Le faire dans ExportBinaryUseCase, en garde-fou. |

## Messages à envoyer

Envoie celui de Rolainn aujourd'hui, par écrit dans le groupe, pour garder une trace. Tasse et Saturation peuvent attendre demain.

### À Rolainn (aujourd'hui)

```markdown
Salut Rolainn, merci pour le SDD. Pour commencer ma partie (cas d'utilisation, .ledproj, export, C12), j'ai besoin de 7 réponses :
1. TextPatternConverterImpl : c'est moi ou toi qui le code ? (le SDD le met dans le Domaine, la répartition me donne la conversion texte)
2. Texte plus large que la matrice : on le coupe, on le refuse ou on agrandit la matrice ? (le SDD lie le motif à la taille de la matrice, l'UXD voulait une bande)
3. Bornes des dimensions : on prend D-08 (1-64 lignes, 1-256 colonnes) ?
4. Qui crée le dépôt Git et le squelette Maven, et quels noms de paquets (ex. com.ledmatrix.application) ?
5. Je propose la liste des ErrorCode pour C12 (en pièce jointe). Tu valides ?
6. Je mets la vérification « bits de remplissage nuls » dans ExportBinaryUseCase. Ça te va ?
7. Le .ledproj (§ 5.2.2.2 A) contient pattern.sourceText, mais la classe Pattern du diagramme F-1 n'a pas ce champ. Tu l'ajoutes à Pattern, ou tu préfères qu'il soit porté ailleurs ? (en attendant, ma copie provisoire de Pattern a un sourceText facultatif)
En attendant, je code dans un projet Maven local avec les noms de ton SDD.
```

### À Tasse (demain)

```markdown
Salut Tasse, je code les cas d'utilisation que ton interface appellera (ConfigureMatrixUseCase, ConvertTextToPatternUseCase, SaveProjectUseCase, ExportBinaryUseCase…). On peut se caler 30 min sur :
1. Chaque cas d'utilisation a une méthode execute(...) ; en cas d'échec, il te renvoie une OperationError (code + message).
2. Les messages viennent de C12 (fichier de textes français) : tu les affiches tels quels.
3. Le délai de 300 ms avant la conversion du texte est géré de ton côté.
4. La confirmation avant d'écraser un fichier est un dialogue de ton côté ; moi je n'écrase qu'après.
5. ~~Version asynchrone ?~~ Réglé par l'UXD § 13.2 : lecture et écriture dans une tâche de fond, côté interface.
6. L'UXD (§ 6.9, MSG-17) dit que l'application ajoute « .bin » si l'extension manque et vérifie elle-même si le fichier existe déjà : c'est toi qui le fais, juste après le dialogue ?
7. Pour surligner les caractères absents de la police (MSG-03), je te propose ConvertTextToPatternUseCase.warnings(texte), qui renvoie chaque caractère et sa position ; et pour MSG-12, ExportBinaryUseCase.warnings(binaire). Ça te va ?
```

### À Saturation (demain)

```markdown
Salut Saturation, merci pour la mise à jour de l'UXD : elle règle le caractère inconnu (espace), le message du texte trop long (MSG-14) et l'alignement sur le .ledproj. J'ai branché MSG-14, MSG-15, MSG-18 et MSG-19 sur les codes d'erreur, avec les espaces insécables du § 12. Il me reste deux questions : (1) les majuscules accentuées sont réduites à 5 lignes sous l'accent pour tenir en 7 (AN-05) : tu valides ce rendu ? (aperçu : police_5x7_apercu.png) (2) un texte plus court que la matrice est-il calé à gauche ou centré horizontalement (AN-04) ? Et une remarque : MSG-09 se termine par « Le retirer de la liste ? », qui ne convient qu'aux projets récents ; pour un fichier choisi dans le dialogue Ouvrir, j'affiche la phrase sans cette question (AN-09). Enfin, il n'y a pas de message pour un motif introuvable dans la bibliothèque : j'utilise provisoirement MSG-16 (PATTERN_NOT_FOUND) ; tu préfères en écrire un ?
```

### À toute l'équipe (prochaine réunion)

- Attribuer annuler/rétablir, projets récents et bibliothèque (BuiltInPatternCatalog).
- Choisir le poste de référence et les seuils de performance (D-14).
- Dire si l'appli doit produire des .bin pour la maquette Proteus (R-08).

## Ordre de travail

On avance en dix étapes. Les étapes 1 à 5 peuvent commencer aujourd'hui. Les autres attendent une réponse ou un livrable, indiqué entre parenthèses.

1. **Envoyer le message à Rolainn.** Condition : aucune.
2. **Plan de tests v0.2.** Il intègre le SDD : .ledproj, UUID, dates, confirmation d'écrasement, vecteur 3 × 5, et retire TC-37. Condition : aucune.
3. **Projet Maven local de ta partie.** Il reprend les paquets du SDD (application, infrastructure, domain) et des copies provisoires des classes du domaine de Rolainn, écrites exactement d'après le diagramme F-1 et marquées « à remplacer ». Condition : aucune (on recale les noms de paquets à la réponse 4).
4. **C12 : validation et erreurs.** ErrorCode, OperationError, ValidationResult, validateurs des dimensions et du texte, fichier des messages en français, tests JUnit. Condition : aucune (bornes provisoires D-08).
5. **Glyphes.** La police est convertie au format GlyphBitmap, avec ResourceGlyphCatalog et ses tests. Condition : aucune.
6. **Conversion du texte.** TextPatternConverterImpl et ConvertTextToPatternUseCase. Condition : réponses 1 et 2 de Rolainn.
7. **Projet .ledproj.** JsonProjectRepository, SaveProjectUseCase et OpenProjectUseCase, avec les tests d'aller-retour et de fichiers corrompus. Condition : classes Project et Pattern de Rolainn, ou copies provisoires.
8. **Export .bin.** LocalBinaryFileWriter, ExportBinaryUseCase (avec le contrôle du remplissage) et GenerateBinaryUseCase, puis le test CA-03 sur les 13 vecteurs. Condition : LogicalBinaryEncoder de Rolainn (T11) ; avant cela, on teste avec un faux moteur.
9. **Autres cas d'utilisation.** ConfigureMatrix, CreateOrEditPattern, ConvertTextToPattern, BrowsePatternLibrary et LoadPattern. **Fait le 14 déc.** avec de faux services du domaine (interfaces de F-2) ; à rebrancher sur les vrais services de Rolainn. Restent à d'autres : les implémentations (Rolainn), le catalogue réel (R-07).
10. **Intégration et validation.** Branchement avec Tasse (T16), tests d'intégration (T18), coordination des tests fonctionnels (T20), puis rapport de tests avec la liste des anomalies. Condition : interface de Tasse.

### Méthode pour chaque étape de code

1. Je t'explique le concept et son rôle dans l'architecture.
2. On vérifie ce que le SDD impose, et on distingue exigence, décision validée et proposition.
3. On écrit les tests d'abord, puis le code.
4. On lance les tests et on relit ensemble ce qui échoue.
5. Tu dois pouvoir ré-expliquer le module avec tes mots : c'est le critère de fin d'étape.

Les tests unitaires (T17) se font donc au fil de l'eau. Chaque anomalie trouvée est ajoutée au plan de tests avec un identifiant AN-xx.
