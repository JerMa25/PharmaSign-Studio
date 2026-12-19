# PharmaSign

PharmaSign est une application de bureau qui sert à créer des motifs pour les enseignes LED de pharmacie.
On dessine un motif, ou on écrit un texte, puis on l'anime. L'application produit ensuite les fichiers `.bin` à programmer dans les mémoires EPROM du circuit.

> **Version 0.1.0 : version de travail, non finale.** Certains choix sont encore à valider par l'équipe.

---

## 1. Installer PharmaSign

Les installateurs se trouvent dans l'onglet **[Releases](https://github.com/JerMa25/PharmaSign-Studio/releases)** du dépôt.
Java et JavaFX sont déjà inclus : **il n'y a rien d'autre à installer**.

### Windows 10 ou 11

1. Téléchargez `PharmaSign-0.1.0.exe` (37 Mo).
2. Double-cliquez dessus.
   - Windows peut afficher « Windows a protégé votre ordinateur », parce que le programme n'a pas de signature numérique. Cliquez sur **Informations complémentaires**, puis sur **Exécuter quand même**.
3. Suivez l'assistant. Vous pouvez choisir le dossier d'installation. L'installation se fait pour votre compte seulement : les droits d'administrateur ne sont pas nécessaires.
4. Lancez PharmaSign depuis le **menu Démarrer** ou par le **raccourci du Bureau**.

**Désinstaller :** Paramètres → Applications → PharmaSign → Désinstaller.

### Linux : Ubuntu 24.04 ou plus récent, Debian 13

1. Téléchargez `pharmasign_0.1.0_amd64.deb` (27 Mo).
2. Dans un terminal, ouvert dans le dossier du fichier, tapez :
   ```sh
   sudo apt install ./pharmasign_0.1.0_amd64.deb
   ```
   N'oubliez pas le `./` : sans lui, `apt` cherche le paquet sur Internet.
3. Lancez PharmaSign depuis la liste des applications, ou par la commande `/opt/pharmasign/bin/PharmaSign`.

**Désinstaller :** `sudo apt remove pharmasign`

Sur une version plus ancienne d'Ubuntu (22.04 par exemple), le `.deb` ne s'installe pas. Lancez alors l'application depuis le code (section 3).

### macOS

Il n'y a pas encore d'installateur. Lancez l'application depuis le code (section 3).

---

## 2. Utiliser PharmaSign

La barre du haut guide le travail en **4 étapes** :

| Étape | Ce qu'on y fait |
| --- | --- |
| **1. Matrice** | Choisir la taille de la grille (16 × 16 par défaut, la taille du panneau). |
| **2. Motif** | Dessiner case par case, charger l'un des 58 modèles de la bibliothèque (croix, emblèmes, enseignes) ou écrire un texte. On peut mettre plusieurs textes et images bout à bout. |
| **3. Vérifier** | Regarder l'aperçu tel qu'il s'affichera sur le panneau, avec les animations choisies (jusqu'à 6 par export), et le tableau binaire. |
| **4. Exporter** | Créer les fichiers à programmer dans les mémoires. |

**Ce que produit l'export** : pour le panneau de 16 × 16 LED de l'équipe (deux EPROM 27C64), on obtient deux fichiers de 8 192 octets :

- `nom_U4.bin` pour l'EPROM U4, colonnes 1 à 8 ;
- `nom_U5.bin` pour l'EPROM U5, colonnes 9 à 16.

Le travail s'enregistre dans un fichier projet `.ledproj`, qu'on peut rouvrir plus tard (menu Fichier).
Le dossier `Sauvegarde_motifs/` contient un exemple de projet, et `Resultats_export/` contient des exemples d'exports.
Le format des fichiers `.bin` est décrit dans `docs/membre4/Format_montage_U4_U5.md`.

---

## 3. Lancer depuis le code (développeurs)

Il faut le **JDK 25**, par exemple [Temurin](https://adoptium.net/temurin/releases/?version=25). Maven et JavaFX sont téléchargés automatiquement.

```sh
cd java
./mvnw javafx:run      # lancer l'application   (Windows : .\mvnw.cmd javafx:run)
./mvnw test            # lancer les 560 tests   (Windows : .\mvnw.cmd test)
```

## 4. Fabriquer les installateurs

Chaque système fabrique son propre installateur avec `jpackage`, qui est fourni avec le JDK 25. Le résultat est placé dans `java/target/installateur/`.

| Système | Commande, depuis `java/` | Il faut en plus |
| --- | --- | --- |
| Linux | `installateur/linux.sh` | `dpkg-deb` et `fakeroot` |
| Windows | `powershell -ExecutionPolicy Bypass -File installateur\windows.ps1` | WiX Toolset 3.14 pour le `.exe` (sans WiX, on obtient seulement un `.zip`) |

Le pas à pas complet pour Windows se trouve dans `docs/membre4/Guide_installateur_Windows.pdf`.
**Il faut refaire les installateurs après chaque modification du code.** Ne changez jamais l'identifiant `--win-upgrade-uuid` du script Windows : c'est lui qui permet d'installer une nouvelle version par-dessus l'ancienne.

---

## Organisation du dépôt

| Dossier | Contenu |
| --- | --- |
| `java/` | Le code : Java 25, JavaFX 25, Maven, JUnit 6, en 4 couches (domaine, application, infrastructure, présentation). Les détails sont dans `java/LISEZMOI.md`. |
| `java/installateur/` | Les scripts qui fabriquent les installateurs Linux et Windows. |
| `docs/membre4/` | Le plan de tests (v0.3), le format des fichiers du montage, les rapports et le guide de l'installateur Windows. |
| `Resultats_export/` | Des exemples de fichiers `.bin` exportés. |
| `Sauvegarde_motifs/` | Un exemple de projet `.ledproj`. |

Vos projets récents et le journal d'erreurs sont enregistrés dans le dossier `.pharmasign` de votre dossier personnel.
# PharmaSign-Studio
