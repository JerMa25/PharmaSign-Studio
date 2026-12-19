# Format des fichiers pour le montage de l'équipe (U4 + U5)

Fiche du membre 4, 15 déc. 2026. Source : `docs/equipe/equipe_montage/` (schéma Proteus et 4 fichiers .bin
qui fonctionnent sur le montage). Décision de l'utilisatrice : l'export de l'application **remplace** le .bin
logique du SDD par ces deux fichiers.

## 1. Le montage, en une phrase par composant

| Composant | Rôle |
| --- | --- |
| Horloge + compteurs 74LS393 (U3, U8) | Comptent sans fin : ils produisent les adresses des EPROM |
| 74HC238 (U1, U2) | Décodent A0 à A3 : une seule ligne de balayage L1 à L16 active à la fois |
| EPROM 27C64 U4 et U5 (8 Kio chacune) | Contiennent les images ; U4 pilote les colonnes COL1 à COL8, U5 les colonnes COL9 à COL16 |
| ULN2803 (U6, U7) | Amplifient : un bit à 1 allume la LED (ils inversent eux-mêmes, aucun bit à inverser dans le fichier) |
| Panneau | 16 × 16 LED, fait de quatre modules 8 × 8 |

A12 est relié à la masse : seuls les **4 096 premiers octets** de chaque EPROM sont lus, soit **256 images**.

## 2. Ce que contient un octet

Une image occupe 16 octets consécutifs dans chaque EPROM (adresses A0 à A3). Pour l'adresse `a` d'une image :

| Adresse a | Octet de U4 | Octet de U5 |
| --- | --- | --- |
| 0 à 7 | colonne a + 1, lignes 1 à 8 | colonne a + 9, lignes 1 à 8 |
| 8 à 15 | colonne a − 7, lignes 9 à 16 | colonne a + 1, lignes 9 à 16 |

Dans l'octet, **le bit 0 est la LED du haut** (ligne 1 ou 9), le bit 7 celle du bas (ligne 8 ou 16). 1 = allumée.

Exemple : le motif du SDD « 11001 / 01100 / 10111 » placé en haut à gauche donne, pour U4, `05 03 06 04 05`
(colonne 1 : lignes 1 et 3 allumées → bits 0 et 2 → 0x05).

Comment on l'a su : en relisant les fichiers de l'équipe avec cette règle, on lit le texte « BIENVENUE PHARMACIE
DE LA GARE » et des dessins nets (immeuble, boîte de médicaments, personnage). Avec toute autre règle, l'image est brouillée.

## 3. Image fixe ou défilement

| Motif | Ce que l'application écrit |
| --- | --- |
| 16 colonnes au plus | La même image dans les 512 images ; depuis le 17 déc., un petit motif est centré (l'adaptateur seul le place en haut à gauche) |
| 17 à 240 colonnes (bande de texte) | Défilement : à l'image f, la colonne x du panneau montre la colonne f − 16 + x du motif. Le texte entre par la droite et avance d'une colonne par image ; un passage dure colonnes + 16 images. Les passages sont répétés **en entier** dans les 256 images lues, le reste est éteint : le compteur ne coupe jamais un passage. |
| Plus de 240 colonnes | Refusé (CIRCUIT_TOO_LONG) : un passage ne tiendrait pas dans 256 images |
| Plus de 16 lignes | Refusé (CIRCUIT_TOO_TALL) : le panneau n'a que 16 lignes |

Les 4 096 derniers octets recopient les 4 096 premiers : le résultat est le même si A12 est un jour relié au compteur.

## 4. Où c'est dans le code, et comment c'est vérifié

| Étape | Classe |
| --- | --- |
| Motif → octets logiques (SDD, inchangé) | `domain/LogicalBinaryEncoderImpl` (CA-03, 14 vecteurs) |
| Octets logiques → U4 / U5 | `domain/TwoEpromPanelAdapter` (composant C14 du SDD) |
| Contrôles, messages, écriture des deux fichiers | `application/usecase/ExportBinaryUseCase` |
| Affichage (étape 3) et dialogue (étape 4) | `presentation/BinaryRows`, `MainView`, `ExportDialog` |

Preuves : `TwoEpromPanelAdapterTest` compare nos octets à ceux recopiés des fichiers de l'équipe (image 120 de
film_pharmacie_16, images 5, 10 et 20 de pharmacie_de_la_gare). `MontageReferenceTest` compare les 204 images du texte
défilant aux vrais fichiers, octet par octet. Les fichiers exportés par l'application ont aussi été relus par un
décodeur Python indépendant.

## 5. Écarts au SDD (à faire valider par l'équipe)

- CON-03 : le fichier exporté n'est plus le .bin logique (le .bin logique reste calculé, comme étape intermédiaire).
- CON-05, C14 « Future » : une adaptation matérielle est incluse dès le MVP.
- CON-06, A-06 : le défilement est précalculé par l'application, et non par le circuit.
- F-2 : `ExportBinaryUseCase.execute(binary, dossier, nom)` remplace `execute(binary, destination)`.
- Messages CIRCUIT_TOO_TALL et CIRCUIT_TOO_LONG : textes proposés, sans numéro MSG dans l'UXD (à faire valider par Saturation).

## 6. Pour un futur montage (15 déc., « niveau 1 » : une classe par montage)

Statut : PROPOSITION du membre 4, à valider par Rolainn. Le SDD prévoit C13 (profil) et C14 (adaptation), mais les
classe « Future » ; nous en reprenons les noms.

| Classe (`domain/`) | Rôle |
| --- | --- |
| `HardwareProfile` (C13) | Fiche du montage : taille du panneau, largeur maximale, mémoires, libellés. Des données, aucun calcul |
| `HardwareMemory` | Une mémoire à programmer : nom court (U4), LED pilotées (C1-C8), composant |
| `HardwareAdapter` (C14) | L'interface commune : `profile()` et `adapt(binaire logique)` |
| `HardwareAdaptedOutput` (C14) | Le résultat : un contenu par mémoire |
| `TwoEpromPanelAdapter` | NOTRE montage : la seule classe qui connaît U4, U5 et le rangement des bits |

**Ajouter un montage :**
1. Écrire son test, avec des octets relus sur un fichier qui fonctionne.
2. Écrire une classe qui implémente `HardwareAdapter`.
3. Remplacer `new TwoEpromPanelAdapter()` par cette classe dans `Launcher`.

L'export et l'interface ne changent pas. Preuve (TC-52) : `OtherPanelAdapter`, un faux montage 8 × 32 à une seule
mémoire, réservé aux tests, passe par les mêmes classes.

**Limites :** un seul montage actif à la fois (pas de choix dans l'interface) ; les mémoires d'un montage ont toutes la
même taille ; le texte du défilement suppose « de droite à gauche, une colonne par image » ; une LED est allumée ou
éteinte (ni couleur ni intensité).

## 7. Montage à une EPROM U7 (actif dans l'application depuis le 15 déc.)

Décision de l'utilisatrice : l'application doit marcher sur SON circuit Proteus (projet « Pharmacie »), sans le modifier.
`Launcher` utilise donc `SingleEpromPanelAdapter` ; `TwoEpromPanelAdapter` (équipe, U4 + U5) reste dans le code.

| Point | Montage U7 |
| --- | --- |
| Fichier | un seul, « nom_U7.bin », 8 192 octets |
| Écran | 32 octets : A0-A2 = ligne du module, A3-A4 = module (haut gauche, haut droite, bas gauche, bas droite) |
| Octet | 8 LED d'une ligne, bit 0 = LED de gauche, 1 = allumée |
| Mémoire lue | 4 096 octets (A12 à la masse) = 128 écrans |
| Limites | 16 lignes, 112 colonnes (colonnes + 16 positions dans 128 écrans) |

**Vitesse.** Pas de diviseur : un écran dure 32 coups d'horloge (16 ms à 2 000 Hz, réglage du projet), la mémoire
2,05 s. Le texte fait donc un seul passage étalé sur les 128 écrans. Pour ralentir encore, il faut baisser l'horloge
(1 000 Hz : 4,1 s par passage, mais 31 balayages par seconde, donc un clignotement possible).

**Preuve.** Les 68 images différentes des 12 fichiers qui marchent sur ce circuit (croix, cœur, une LED ; 11 déc.)
ressortent identiques de l'adaptateur. Trois sont recopiées dans `SingleEpromPanelAdapterTest` (TC-53).
Un texte exporté (« ouvert », 8 lignes) a été essayé dans Proteus par l'utilisatrice : il s'affiche bien, sur les deux
modules du haut (les lignes 9 à 16 sont vides).

## Retour au montage U4 + U5 (17 déc. 2026)

L'application exporte de nouveau pour ce montage (`Launcher`). Cadence : rapport de l'équipe
(`Rapport_enseigne_pharmacie_Proteus (2).pdf`, § 4.1 et 5.3).

| | Réglage initial (capture WhatsApp) | Réglage appliqué (retenu dans l'application) |
| --- | --- | --- |
| Horloge | 5 120 Hz | **2 516 Hz** |
| Horloge de U3:B | Q11 de U8:A, division par 16 | **Q10 de U8:A, division par 8** |
| Une image | 50 ms | **50,87 ms** (19,66 images/s) |
| La boucle (256 images) | 12,8 s | **13,0 s** |

Valeurs dans `TwoEpromPanelAdapter` (`CLOCK_HZ`, `CLOCKS_PER_IMAGE`). Les animations se répètent dans la boucle au lieu
d'être étirées (`PatternAnimator.paced`). Le rangement des octets décrit par le rapport (§ 4.3 et 4.4) est celui de
l'adaptateur.

**Essai dans Proteus (17 déc.).** Sur une copie du circuit du 14 déc., recâblée comme dans le rapport, les exports
s'affichent correctement : aucune LED manquante, 256 images lues dans l'ordre. À contrôler sur le circuit de l'équipe :

- A10 sur Q14 et A11 sur Q15, pour U4 et U5. Dans le fichier du 14 déc. elles sont à la masse : seules les 64 premières
  images sont lues, donc une animation est coupée.
- U3:B, broche 13, sur Q10 ; horloge à 2 516 Hz.
- Une LED allumée éclaire parfois sa voisine de droite ; les fichiers d'origine de l'équipe font pareil.
