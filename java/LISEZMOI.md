# PharmaSign : code Java

> **Version de travail, non finale** (17 décembre 2026). Les choix marqués « PROPOSITION » dans le code restent à valider par l'équipe.

PharmaSign crée et anime des motifs LED pour enseignes de pharmacie. Application de bureau (Java 25, JavaFX 25, Maven, JUnit 6), organisée en 4 couches selon le SDD Draft 0.1.
Le paquet de base `com.ledmatrix` est une proposition (R-04).

## Lancer

JDK 25 ; Maven et JavaFX sont téléchargés automatiquement par le wrapper :

```
./mvnw javafx:run    (Windows : .\mvnw.cmd javafx:run)   lancer l'application
./mvnw test          (Windows : .\mvnw.cmd test)         lancer les 560 tests
```

## Installer et fabriquer un installateur

Comment installer l'application (Windows, Linux) et fabriquer les installateurs : voir le `README.md` à la racine du dépôt.
Les scripts sont dans `installateur/` : `linux.sh` produit un `.deb`, `windows.ps1` produit un `.exe` (WiX 3) et un `.zip`.
Les deux scripts ont déjà servi : le `.deb` et le `.exe` de la version 0.1.0 contiennent exactement ce code.

## Organisation (SDD § 7.2)

| Paquet | Contenu |
| --- | --- |
| `com.ledmatrix.domain` | Modèle (F-1), convention d'encodage, moteur binaire `LogicalBinaryEncoderImpl`, adaptation au montage (`HardwareAdapter` : `TwoEpromPanelAdapter`, actif, 2 EPROM U4 et U5 ; `SingleEpromPanelAdapter`, 1 EPROM U7), services de matrice et de motif, convertisseur de texte |
| `com.ledmatrix.application` | Les 9 cas d'utilisation (F-2), les ports, la validation et les messages (C12), les projets récents |
| `com.ledmatrix.infrastructure` | `.ledproj` (Jackson 3), `.bin` (écriture sûre), police 5 × 7, bibliothèque de 58 motifs, préférences |
| `com.ledmatrix.presentation` | Interface JavaFX, d'après les maquettes du membre 3 : accueil, espace de travail, texte, bibliothèque, export, aide |
| `com.ledmatrix.Launcher` | Classe de démarrage : assemble les couches et injecte les dépendances |

Tests : `src/test/unit`, `src/test/integration`, `src/test/acceptance` (dont CA-03 : 14 vecteurs de référence, avec `C8 60 B8` et `AA C0` du SDD).

## Export

Le montage visé est choisi dans `Launcher`, par l'adaptateur donné à `ExportBinaryUseCase`.

**Autre montage disponible : une EPROM 27C64 (`SingleEpromPanelAdapter`).** L'export écrit un fichier, `nom_U7.bin` (8 192 octets).
Chaque écran du panneau 16 × 16 occupe 32 octets : 4 modules de 8 × 8 (haut gauche, haut droite, bas gauche, bas droite),
un octet par ligne de module ; le bit 0 est la LED de gauche ; 1 = allumée.
Un motif de 16 colonnes au plus est une image fixe (en haut à gauche) ; un motif plus large défile en un passage étalé
sur les 128 écrans lus (112 colonnes au plus). Un motif de plus de 16 lignes est refusé.

**Montage actif : deux EPROM (`TwoEpromPanelAdapter`, choisi dans `Launcher`).** Il produit `nom_U4.bin` (colonnes 1-8) et
`nom_U5.bin` (colonnes 9-16), avec un octet par colonne et le bit 0 pour la LED du haut (240 colonnes au plus).

Cadence (rapport de l'équipe) : horloge à 2 516 Hz, 50,87 ms par image, 256 images lues, soit une boucle de 13 s.

## Animations et composition

Fonctions ajoutées à la demande, à faire valider par l'équipe : 27 effets appliqués au motif de l'utilisateur, textes et images mis
bout à bout, enseignes de pharmacie prêtes à défiler, et jusqu'à 6 animations dans un même export. Le `.ledproj` garde les
animations dans une propriété facultative (`animations`) ; sans animation, il est identique au format du SDD. Les exports ont été
vérifiés dans Proteus le 17 décembre.
Plan de tests : `docs/membre4/Plan_de_tests_v0.3.md`.

Les tests de `MontageReferenceTest` sont ignorés si les fichiers de référence du montage ne sont pas sur le poste.
