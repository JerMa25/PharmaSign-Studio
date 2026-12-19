# Rapport des compléments du 15 décembre 2026 (membre 4)

Décision de l'utilisatrice, le 15 déc. 2026 : on n'attend plus le domaine de Rolainn (membre 1). Tasse (membre 3) n'enverra rien de plus que ses 14 maquettes et son prototype (`docs/equipe/tasse/`). Le membre 4 a donc écrit le domaine et complété l'interface.

Règle suivie : quand une maquette contredit un document, on suit le document. L'ordre d'autorité est SRS, puis SDD, puis UXD, puis maquettes.

État : **426 tests JUnit, tous verts** (`cd java && ./mvnw test`). L'application se lance avec `./mvnw javafx:run`.

## 1. Domaine (travail prévu pour le membre 1), `java/src/main/java/com/ledmatrix/domain/`

| Classe | Ce qu'elle fait | Source |
| --- | --- | --- |
| `MatrixConfiguration`, `Cell`, `CellState`, `Pattern`, `PatternOrigin`, `Project` | Modèle de la matrice, du motif et du projet | SDD F-1 (`sourceText` ajouté, AN-07) |
| `BinaryEncodingSpecification` + `RowOrder`, `ColumnOrder`, `BitOrder`, `RowAlignment` | Convention d'encodage du MVP, `isValidFor`, `bytesPerRow` | SDD F-1 « Domaine Binaire », § 5.2.2 B |
| `BinaryRepresentation` | Octets produits, liés à la convention (`encoding()`) | SDD F-1 |
| `LogicalBinaryEncoderImpl` | Moteur binaire (C08). Passe les 14 vecteurs de référence (TC-28) | SDD § 5.1, F-2 |
| `MatrixConfigurationServiceImpl` | Contrôle des dimensions (C03). Bornes reçues par le constructeur | SDD F-2 |
| `PatternServiceImpl` | Créer, modifier, effacer un motif (C05) | SDD F-2 |
| `TextPatternConverterImpl` | Texte vers motif (C06) | SDD § 5.3 ; règles de l'UXD (ci-dessous) |
| `TextInput`, `Glyph`, `GlyphBitmap`, `GlyphCatalogPort`, `PatternCategory`, `PatternSummary` | Objets du texte et de la bibliothèque | SDD F-1, F-2 |

**Décisions prises sur le texte** (le SDD les laisse « à confirmer ») :
- **R-01, tranché.** Un texte plus large que la matrice devient une **bande** de la largeur du texte (UXD D-02). Au-delà de 256 colonnes (42 caractères), le texte est refusé avec MSG-14.
- **Police** 5 × 7, une colonne vide entre deux caractères, texte centré verticalement, aligné à gauche (D-09).
- **Caractère absent** de la police : remplacé par une espace, et MSG-03 s'affiche (D-10).
- **Taille double** (D-09) : **non faite**, parce que la signature du SDD `convert(input, configuration)` n'a pas de paramètre de taille (TC-14).

## 2. Application et infrastructure (membre 4)

| Où | Quoi | Source |
| --- | --- | --- |
| `infrastructure/BuiltInPatternCatalog` | Bibliothèque intégrée, lue et vérifiée au premier appel (« vérification dimensionnelle avant chargement »). Si elle est illisible : `LIBRARY_UNAVAILABLE` (MSG-16), avec « Réessayer » | SDD C04, F-2 |
| `resources/library/patterns.json` | **30 motifs 8 × 8 en 6 catégories.** Les 4 motifs de Tasse sont repris à l'identique ; les chiffres viennent de la police ; les 16 autres dessins sont une proposition du membre 4 | UXD D-16 |
| `prototype-python/outils/generer_bibliotheque.py` | Script qui génère le fichier ci-dessus | Membre 4 |
| `application/port/RecentProjectsPort`, `RecentProject`, `usecase/RecentProjectsUseCase`, `infrastructure/JsonRecentProjects` | Projets récents : 10 au plus, enregistrés dans `~/.generateur-led/` | UXD D-19 (**proposition hors SDD**) |
| `ErrorCode.LIBRARY_UNAVAILABLE` | Nouveau code, avec le texte de MSG-16 | Maquette 14, cas 5 |
| `com.ledmatrix.Launcher` | Classe de démarrage : crée tous les composants et les injecte | SDD (injection par constructeur) |
| `pom.xml` | JavaFX 25.0.5 et `javafx-maven-plugin` | SDD § 3.3.3 |

## 3. Interface (travail prévu pour le membre 3), `java/src/main/java/com/ledmatrix/presentation/`

| Classe | Maquette de Tasse | Ce qui est repris | Ce qui a été ajouté |
| --- | --- | --- | --- |
| `WorkspaceModel` (logique sans JavaFX, testée) | Toutes | Outils, glissé, annuler limité à 50, inverser, effacer | Rétablir, matrice et motif distincts (bande), texte, bibliothèque, SCR-08, redimensionner, enregistrer et ouvrir, projets récents ; tout passe par les cas d'utilisation |
| `MatrixCanvas` | 3, 7 | `draw()` du prototype | Numéros L1… et colonnes, « 1 » dans la case, ligne surlignée, cadre orange de la matrice sur une bande, vignettes |
| `MainView` | 3, 4, 7 | Disposition en 3 panneaux | Menus, raccourcis, barre d'étapes, tableau Ligne / Bits / Hexadécimal, barre d'état |
| `HomeView` | 1, 13 | — | Accueil, projets récents, liste vide, « Retirer de la liste » (MSG-09) |
| `NewMatrixDialog` | 2, 9, 13 | — | Formats D-03, taille personnalisée, MSG-01 et MSG-02 en direct, « Créer » désactivé si la saisie est invalide |
| `TextPanel` | 6, 14 | — | Conversion à la frappe (300 ms), compteur, MSG-03, MSG-04, MSG-13, MSG-14, explication de la bande |
| `LibraryPanel` | 5, 14 | 4 motifs | Catégories « Nom (n) », vignettes, badge de taille, aperçu, catégorie vide, bibliothèque indisponible |
| `AdaptDialog` | 8 | — | Centrer, haut gauche, changer la matrice ; LED coupées annoncées |
| `ExportDialog` | 10 | Export du prototype | Suffixe `.bin` fixe, dossier, rappel de la convention (D-12), MSG-12, MSG-17, succès (MSG-05), « Ouvrir le dossier » ; écriture sûre via `ExportBinaryUseCase` |
| `HelpDialog` | 12 | — | Les 3 étapes et le tableau des raccourcis |
| `Dialogs` | 11 | — | Modifications non enregistrées (MSG-10) ; erreurs toujours affichées via `ErrorMessages` |
| `theme.css` | — | Feuille de Tasse, à l'identique | Classes pour les encadrés, badges, vignettes et l'accueil |

## 3 bis. Robustesse (SRS PR-07 ; SDD « dernier état valide conservé », § 4.3.1, § 4.3 Journalisation)

| Où | Quoi |
| --- | --- |
| `WorkspaceModel.modify(...)` | Chaque modification est une transaction : si elle échoue en cours de route, le motif est remis tel quel ; l'historique et « modifié » ne changent qu'en cas de succès. Une panne de la liste des récents n'empêche plus d'enregistrer ou d'ouvrir. |
| `presentation/ErrorReporter` | Rattrapeur global : erreur prévue → son MSG-xx ; erreur imprévue → message générique (GENERIC) sans détail technique, trace au journal ; un seul dialogue à la fois ; même erreur en rafale (< 5 s) non réaffichée. |
| `LedMatrixApp` | Branche ErrorReporter sur le fil de l'interface ; échec au lancement → « Démarrage impossible » (STARTUP_FAILED, proposition du membre 4) puis fermeture propre ; feuille de style absente → interface sans style, pas d'arrêt. |
| `infrastructure/DiagnosticLog` | Journal `~/.generateur-led/erreurs-0.log` (java.util.logging, inclus dans le JDK), avertissements et erreurs seulement, 2 × 512 Kio au plus. |
| `ErrorMessages` | Phrases de secours dans le code si le fichier de textes manque : afficher une erreur ne peut plus en provoquer une autre. |
| `JsonProjectRepository` | Un .ledproj de plus de 1 Mio est refusé avant lecture (MSG-08). |

## 3 ter. Performances, boutons et tailles d'écran (vérifiés par un robot d'interface sur écran virtuel)

| Défaut constaté | Correction | Où |
| --- | --- | --- |
| 64 × 256 : grille de 7 964 × 2 012 px redessinée entièrement à chaque case (jusqu'à 128 ms ; glissé saccadé). Contraire à l'UXD tableau 21. | Grille à la taille de la zone visible, seules les cases visibles sont dessinées ; numéros fixes en bordure ; un seul rafraîchissement par image ; tableau binaire mis à jour ligne par ligne | `GridView`, `GridGeometry`, `BinaryRows`, `MainView` |
| Zoom 8 à 64 px, sans Ctrl+molette ni Ctrl+0 ; Ctrl+plus inopérant en AZERTY | Zoom de 50 % à 400 % (UXD § 6.2), Ctrl+molette, Ctrl+plus / « = » / pavé numérique, Ctrl+moins, Ctrl+0 | `Zoom`, `MainView` |
| Étapes 1 à 4 : étiquettes qui ressemblent à des boutons, sans effet | Vrais boutons : dimensions, dessin, vérification binaire, export ; étape 4 cochée après un export | `MainView` |
| « Quitter » fermait sans proposer d'enregistrer | Passe par MSG-10 | `MainView` |
| « Retour à l'accueil » : la question d'enregistrement posée deux fois | Le document est fermé au retour | `WorkspaceModel.closeDocument` |
| Export réussi : boutons hors de la fenêtre, message coupé ; messages d'erreur coupés dans les dialogues | La fenêtre s'agrandit quand un message apparaît ; textes sur plusieurs lignes | `Dialogs.wrap`, `Dialogs.fit` |
| « Ouvrir le dossier » : HostServices de JavaFX (cherche un navigateur sous Linux) | Gestionnaire de fichiers du système (explorer, open, xdg-open) ; à défaut, le chemin est affiché | `FolderOpener`, `LedMatrixApp` |
| 1024 × 640 : titre de grille coupé, tableau binaire tronqué, « Charger dans la grille » pouvant sortir de l'écran | Panneaux réduits sous 1440 px (UXD tableau 11), onglets qui défilent, tableau à défilement horizontal | `MainView`, `LibraryPanel`, `theme.css` |

Mesures (64 × 256, écran virtuel) : case changée jusqu'à l'image 15 ms en médiane, 40 ms au pire (avant : 29 et 128 ms) ;
enregistrer 6 ms, ouvrir 4 ms, exporter 0,4 ms ; démarrage 0,6 s. Seuils proposés par l'UXD D-14 : 0,1 s, 1 s, 3 s.

## 3 quater. Export pour le montage de l'équipe (décision de l'utilisatrice, 15 déc.)

Le montage retenu (docs/equipe/equipe_montage) lit deux EPROM 27C64 : U4 pour les colonnes 1 à 8 d'un panneau
16 × 16, U5 pour les colonnes 9 à 16. Le .bin logique du SDD (une ligne de la matrice par octet, MSB-first) ne
correspond pas à ce câblage. L'utilisatrice a choisi de **remplacer** le .bin exporté par les deux fichiers du
montage, avec un **défilement précalculé** pour les motifs plus larges que 16 colonnes, comme dans les fichiers de l'équipe.

| Où | Quoi | Pourquoi |
| --- | --- | --- |
| `domain/HardwareAdapter`, `HardwareProfile`, `HardwareMemory`, `HardwareAdaptedOutput`, `TwoEpromPanelAdapter` (remplacent `CircuitBinary*` : un montage = une classe, voir Format_montage_U4_U5.md § 6 ; montage actif : `SingleEpromPanelAdapter`, une EPROM U7, § 7) | Adaptation des octets logiques au montage : une colonne du panneau par octet, bit 0 = LED du haut, 16 octets par image ; image fixe recopiée, ou défilement d'une colonne par image ; cycles entiers dans les 256 images lues (A12 à la masse), 2e moitié recopiée | Composant C14 du SDD (« Future »), avancé dans le MVP ; il part des octets du moteur logique, qui reste la référence (CA-03) |
| `application/usecase/ExportBinaryUseCase`, `ExportedFiles` | `prepare` (contrôles + adaptation), `targets`, `execute(binary, dossier, nom)` → « nom_U4.bin » et « nom_U5.bin » | Remplace la signature F-2 `execute(binary, destination)` |
| `ErrorCode` + `erreurs.properties` | CIRCUIT_TOO_TALL (plus de 16 lignes), CIRCUIT_TOO_LONG (plus de 240 colonnes) | Textes proposés, sans numéro UXD : à faire valider par Saturation |
| `presentation/ExportDialog`, `MainView`, `BinaryRows` | Un nom → deux fichiers ; résumé (fixe ou défilement) ; refus expliqué ; tableau « Adresse / U4 / U5 / LED » avec choix de l'image | L'étape 3 montre les octets réellement exportés |
| Tests | TwoEpromPanelAdapterTest (octets recopiés des fichiers de l'équipe), MontageReferenceTest (204 images comparées aux vrais fichiers), ExportBinaryUseCaseTest réécrit | Preuve que nos fichiers sont ceux qui fonctionnent sur le montage |

Écarts au SDD à faire valider par l'équipe : CON-03 (le fichier n'est plus le .bin logique), CON-05 (adaptation
matérielle dans le MVP), CON-06 / A-06 (défilement précalculé par l'application), signature F-2 de ExportBinaryUseCase.
Détail du format : docs/membre4/Format_montage_U4_U5.md.

## 4. Écarts avec les maquettes de Tasse (le document l'emporte)

| Maquette | Ce qu'elle montre | Ce qui est fait | Pourquoi |
| --- | --- | --- | --- |
| 6 | Police « Compacte 5 × 3 » | 5 × 7 | UXD D-09 |
| 14, cas 6 | « € » refusé, erreur bloquante | € accepté ; caractère inconnu remplacé par une espace + MSG-03 | D-10 ; R-06 fermé |
| 14, cas 7 | « BONJOUR = 28 colonnes, élargissez » | 41 colonnes, bande | D-09, D-02 |
| 5 | 4 motifs « Signalisation (6) » | 30 motifs en 6 catégories | D-16 |
| 13, cas 3 | « Saisissez une valeur entre 1 et 64 lignes. » | Texte de MSG-01 | UXD § 12 |
| 14, cas 4 | « Mes motifs enregistrés » | Non fait | Ni dans la SRS, ni dans le SDD, ni dans l'UXD |

## 5. Ce qui reste

- **Tests manuels** de l'interface : TC-05, 16, 27, 32, 33, 35, 36, 37 (étape 10, tests fonctionnels).
- **Taille double** du texte (TC-14) : il faudrait changer la signature du SDD.
- **Préférences** D-19 au-delà des projets récents (dernier dossier, outil, zoom).
- **Performances** TC-34 (seuils OPEN-08 non fixés).
- **Paquets d'installation** `jpackage` (D-13).
- **Dépôt Git** : aucun commit ni push n'a été fait.
