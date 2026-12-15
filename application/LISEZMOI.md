# Générateur de motifs LED : code Java

> **Version de travail, non finale** (15 décembre 2026). Les choix marqués « PROPOSITION » dans le code restent à valider par l'équipe.

Application de bureau (Java 25, JavaFX 25, Maven, JUnit 6), organisée en 4 couches selon le SDD Draft 0.1.
Le paquet de base `com.ledmatrix` est une proposition (R-04).
Ce dossier `application/` est l'un des trois dossiers du dépôt (`documentation`, `application`, `montage`) ;
`Resultats_export/` et `Sauvegarde_motifs/` contiennent des exemples de fichiers produits par l'application.

## Lancer

JDK 25 ; Maven et JavaFX sont téléchargés automatiquement par le wrapper :

```
./mvnw javafx:run    (Windows : .\mvnw.cmd javafx:run)   lancer l'application
./mvnw test          (Windows : .\mvnw.cmd test)         lancer les 489 tests (2 ignorés sans les fichiers du montage)
```

Toutes les commandes se lancent depuis ce dossier `application/`.

## Organisation (SDD § 7.2)

| Paquet | Contenu |
| - | - |
| `com.ledmatrix.domain` | Modèle (F-1), convention d'encodage, moteur binaire `LogicalBinaryEncoderImpl`, adaptation au montage (`HardwareAdapter` : `SingleEpromPanelAdapter`, actif, 1 EPROM U7 ; `TwoEpromPanelAdapter`, 2 EPROM U4 et U5), composition des animations (`PlaybackComposer`), services de matrice et de motif, convertisseur de texte |
| `com.ledmatrix.application` | Les 9 cas d'utilisation (F-2), les ports, la validation et les messages (C12), les projets récents |
| `com.ledmatrix.infrastructure` | `.ledproj` (Jackson 3, schémas 1 et 2), `.bin` (écriture sûre), police 5 × 7, bibliothèque de 30 motifs, préférences |
| `com.ledmatrix.presentation` | Interface JavaFX, d'après les maquettes du membre 3 : accueil, espace de travail, texte, bibliothèque, animation, export, aide |
| `com.ledmatrix.Launcher` | Classe de démarrage : assemble les couches et injecte les dépendances |

Tests : `src/test/unit`, `src/test/integration`, `src/test/acceptance` (dont CA-03 : 14 vecteurs de référence, avec `C8 60 B8` et `AA C0` du SDD).

## Export

Les montages proposés sont donnés à `ExportBinaryUseCase` par `Launcher` ; le premier est choisi au départ.
Dans l'interface, la liste **Montage** du panneau « Données binaires » permet d'en changer : le tableau des octets,
le menu d'export et les fichiers produits suivent, le motif ne change pas. Le choix est gardé pour la session suivante.

**Montage par défaut : une EPROM 27C64 (`SingleEpromPanelAdapter`).** L'export écrit un fichier, `nom_U7.bin` (8 192 octets).
Chaque écran du panneau 16 × 16 occupe 32 octets : 4 modules de 8 × 8 (haut gauche, haut droite, bas gauche, bas droite),
un octet par ligne de module ; le bit 0 est la LED de gauche ; 1 = allumée.
Un motif de 16 colonnes au plus est une image fixe (en haut à gauche) ; un motif plus large défile en un passage étalé
sur les 128 écrans lus (112 colonnes au plus). Un motif de plus de 16 lignes est refusé.

**Montage de l'équipe : deux EPROM (`TwoEpromPanelAdapter`).** Il produit `nom_U4.bin` (colonnes 1-8) et
`nom_U5.bin` (colonnes 9-16), avec un octet par colonne et le bit 0 pour la LED du haut (240 colonnes au plus).
Il suppose que le circuit lit 256 images, c'est-à-dire A10 et A11 des EPROM reliées à Q14 et Q15 des compteurs
(photos du montage). Sur le schéma Proteus reçu, A10 et A11 sont à la masse : le circuit ne lit que 64 images
(vérifié en simulation), et un texte défilant serait coupé après 64 positions. À confirmer sur le montage réel.

`MontageReferenceTest` compare nos fichiers U4 et U5, octet par octet, à ceux du montage (`pharmacie_de_la_gare`,
`film_pharmacie_16`). Il cherche ces fichiers dans le dossier indiqué par la variable `MONTAGE_REFERENCE`, sinon
dans `../montage` ; sans eux, ses 2 tests sont ignorés. Avec les fichiers de l'équipe, ils passent :

```
MONTAGE_REFERENCE=/chemin/vers/les/bin ./mvnw test
```

## Couleurs et thèmes

Les couleurs sont celles du document UX (section 5) : 20 jetons, chacun avec une valeur claire et une valeur sombre.

- `theme.css` : les jetons (`-couleur-primaire`, `-couleur-fond`…) ; les règles n'emploient que ces noms.
  Les valeurs sombres sont dans le bloc `@media (prefers-color-scheme: dark)`.
- `Palette` : les mêmes valeurs pour ce qui est dessiné sur un Canvas (grille, aperçu LED, vignettes).
  `PaletteTest` vérifie les seuils WCAG 2.2 et que `theme.css` et `Palette` donnent les mêmes valeurs.
- Thème : il suit le réglage clair ou sombre du système, sans réglage dans l'application (UXD A11Y-12).
  Pour essayer un thème sans toucher au système : `LEDMATRIX_THEME=sombre ./mvnw javafx:run` (ou `clair`).
- Teinte des LED de l'aperçu : menu **Affichage › Couleur des LED de l'aperçu**. Vert par défaut, comme
  `MATRIX-8X8-GREEN` du montage ; rouge, orange et bleu comme les autres matrices de Proteus (`LedTint`).
  La teinte ne change aucun octet du projet ni des fichiers exportés.

Le montage choisi et la teinte sont des préférences locales (`java.util.prefs`, nœud `com/ledmatrix/generateur-led` :
sous Linux `~/.java/.userPrefs`, sous Windows le registre de l'utilisateur). Elles ne contiennent aucune donnée personnelle.

## Animations et vitesse

Onglet **Animation** : un motif peut compter plusieurs images (256 au plus). La grille modifie l'image choisie dans la
liste ; « Ajouter une image » copie l'image choisie. Toutes les images ont la taille de la matrice (le panneau).

- Vitesse automatique : les étapes se partagent toutes les images lues par le montage (comportement d'avant).
- Vitesse réglée : chaque étape (image d'animation, ou position d'un texte défilant) est tenue N images du circuit.
  Le cycle est répété autant de fois qu'il tient dans les images lues ; le reste est éteint.
- La durée en secondes n'est affichée que si l'horloge du montage est connue : 102,4 ms par image pour U4 + U5
  (2 500 Hz / 16 / 16, mesuré en simulation Proteus : 64 images en 6,55 s), inconnue pour U7.
  Sur le montage réel, elle suit son horloge.
- « Lire l'aperçu » joue dans l'aperçu LED ce que le panneau montrera.

`PlaybackComposer` adapte chaque étape comme une image fixe avec l'adaptateur du montage, puis recopie les images.
Ses tests vérifient qu'il donne, octet pour octet, le défilement de `TwoEpromPanelAdapter` et les images fixes des
deux montages. Un projet animé ou à vitesse réglée est enregistré en schéma 2 (objet `animation`) ; un projet d'une
image en vitesse automatique reste en schéma 1, lisible par les versions précédentes. Une version précédente refuse
un schéma 2 (MSG-15) au lieu de perdre des images en silence.

## Textes de l'interface et noms (UXD D-18)

- Tous les textes affichés sont dans `src/main/resources/messages/interface.properties`, lus par `Texts` ;
  les messages d'erreur restent dans `messages/erreurs.properties`. Pour l'anglais : ajouter
  `interface_en.properties` et `erreurs_en.properties`, sans toucher au code.
- Paramètres nommés `{nom}` ; pluriels en `.one` (0 ou 1) et `.many`.
- Ponctuation française : espace insécable avant `: ; ! ?` et dans les guillemets « ». `TextsTest` vérifie que chaque
  clé employée existe, que chaque texte sert, et cette ponctuation.
- Code en anglais (classes, méthodes, constantes, clés), interface en français. Les commentaires et les noms des
  méthodes de test restent en français, comme les phrases de `@DisplayName`.

## Icône

`src/main/resources/com/ledmatrix/presentation/icone/` : une croix de pharmacie sur une matrice de 7 × 7 LED, dans le
vert de `MATRIX-8X8-GREEN` (`icone.svg`, et les PNG de 16 à 512 px). L'application la donne à toutes ses fenêtres.
Sous GNOME, la vue d'ensemble l'affiche si un lanceur `.desktop` porte `StartupWMClass=com.ledmatrix.presentation.LedMatrixApp`.
