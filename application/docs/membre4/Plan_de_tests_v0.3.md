# Plan de tests v0.3 (membre 4)

17 décembre 2026 · Membre 4 (services applicatifs, persistance, export, QA)

**État : 560 tests automatisés (JUnit), 0 échec, 0 ignoré** sur le poste du membre 4 (`cd java && ./mvnw test`). 74 cas sont définis.
Restent à faire à la main : 8 cas dans l'application (TC-05, 16, 27, 32, 33, 35, 36, 37). Les exports ont été essayés dans Proteus le 17 déc. (TC-69) , puis chargés avec succès dans le circuit de l'équipe par l'utilisatrice.

| Version | Date | Contenu |
| --- | --- | --- |
| 0.3 | 17 déc. 2026 | Animations, composition, séquences, bibliothèque de pharmacie, accueil, montage U4 + U5 actif à la cadence du rapport de l'équipe (TC-54 à TC-74) |
| 0.2, mise à jour | 15 déc. 2026 | Domaine, texte, bibliothèque, interface, robustesse, performances, montages (TC-41 à TC-53) ; 426 tests |
| 0.2 | 14 déc. 2026 | SDD Draft 0.1 : .ledproj, Java, JUnit, contrôles d'intégrité (TC-38 à TC-40) |

## Stratégie

On teste à trois niveaux, au fil du développement et pas à la fin (règle 5 de la répartition).

| Niveau | Tâche | Ce qu'on vérifie | Qui | Quand |
| --- | --- | --- | --- | --- |
| Unitaire | T17 | Chaque fonction de service, seule, avec des données choisies | Membre 4 (ses services), membre 1 (modèle, moteur) | Dès qu'une fonction existe |
| Intégration | T18 | Services + moteur + interface branchés ensemble | Membres 1, 3, 4 | Après T16 |
| Fonctionnel | T20 | Parcours complets de l'UXD (UF-01 à UF-08), critères CA-01 à CA-08 | Tous, coordonnés par le membre 4 | Après T16 |

Règles du plan :

- **Oracle indépendant.** Les octets attendus de CA-03 sont écrits à l'avance (fichier `motifs_reference_d12.json`), jamais recalculés avec le moteur testé.
- **Valeurs aux bornes.** Pour chaque limite, on teste la borne, la borne − 1 et la borne + 1.
- **Codes, pas textes.** Les tests unitaires vérifient un code d'erreur (`DIMENSION_HORS_LIMITES`), les tests fonctionnels vérifient le message affiché (MSG-01).
- **Outil.** `JUnit 6 avec Maven (SDD § 3.3.3), tests rangés dans src/test/unit, integration et acceptance (SDD § 7.2)`
- **Poste de référence** pour les temps (D-14) : à désigner par l'équipe (OPEN-08). Proposition : le portable le plus lent du groupe.
- **Version.** Chaque cas note la version de SRS dont il vient. Si la SRS change, on relit les cas concernés.

Les tests sont dans `java/src/test/`. La colonne « Test (prototype Python) » renvoie au premier prototype, non publié.

## Cas de test

Un cas sans test automatisé se vérifie à la main dans l'application.

| ID | Exigence | Vérification | Résultat attendu | Test (prototype Python) | Statut |
| --- | --- | --- | --- | --- | --- |
| TC-01 | FR-01 à FR-03 | Dimensions 8 × 8, « 16 » × « 32 », bornes 1 × 1 et 64 × 256 | Acceptées, converties en entiers | test\_valeurs\_valides | Passe en Java (JUnit) ; aussi ConfigureMatrixUseCaseTest |
| TC-02 | FR-27, MSG-01 | 0 et 65 lignes, 0 et 257 colonnes, −1 (bornes provisoires D-08) | DIMENSION\_HORS\_LIMITES avec min et max | test\_juste\_hors\_bornes | Passe en Java (JUnit) ; aussi ConfigureMatrixUseCaseTest |
| TC-03 | MSG-02 | Champ vide ou espaces | CHAMP\_VIDE | test\_champ\_vide | Passe en Java (JUnit) |
| TC-04 | MSG-02 | « 8.5 », « abc », « 0x10 », chiffre arabe | PAS\_UN\_ENTIER | test\_pas\_un\_entier | Passe en Java (JUnit) |
| TC-05 | CA-04, OS-01 | Saisie invalide dans l'écran Matrice | Bouton Créer inactif, aucune grille ouverte | — | Manuel : interface disponible (`./mvnw javafx:run`), à exécuter |
| TC-06 | FR-11, FR-12 | « A » sur 8 × 8 | Glyphe en lignes 0 à 6, ligne 7 vide | test\_une\_lettre\_sur\_8x8 | Passe en Java (TextConversionWithFontTest) |
| TC-07 | FR-12, tâche T-3 | « OK » | Une colonne vide entre O et K | test\_ok\_largeur\_et\_espacement | Passe en Java (TextConversionWithFontTest) |
| TC-08 | D-09 | « I » sur 16 lignes | 4 lignes vides au-dessus, 5 en dessous | test\_centrage\_vertical\_16\_lignes | Passe en Java (TextConversionWithFontTest) |
| TC-09 | MSG-04 | Texte vide | TEXTE\_VIDE | test\_texte\_vide | Passe en Java (JUnit) ; aussi ConvertTextToPatternUseCaseTest |
| TC-10 | MSG-13 | Matrice de 6 lignes, puis de 7 | 6 refusée (MATRICE\_TROP\_BASSE), 7 acceptée | test\_matrice\_trop\_basse | Passe en Java (JUnit) : ConvertTextToPatternUseCaseTest |
| TC-11 | D-10, MSG-03 | « AñB » | ñ signalé en position 1, remplacé par un espace (D-10 corrigé) | test\_caractere\_non\_pris\_en\_charge\_\* | Passe en Java (JUnit) : signalement et remplacement par un espace (TextPatternConverterImplTest, TextConversionWithFontTest) |
| TC-12 | SDD TextInput.codePoints | Emoji et retour à la ligne | Signalés comme non pris en charge, un emoji compté comme un seul caractère | test\_emoji\_et\_retour\_ligne\_signales | Passe en Java (JUnit) ; aussi ConvertTextToPatternUseCaseTest |
| TC-13 | D-10 | « é » tapé en deux morceaux (e + accent) | Même motif que « é » | test\_accent\_decompose\_normalise | Passe en Java (JUnit) ; aussi ConvertTextToPatternUseCaseTest |
| TC-14 | D-09 | Taille double sur 16 et 15 lignes | 16 acceptée, 15 refusée | test\_taille\_double | Passe en Java (TasseScreensModelTest) : choix explicite, à partir de 16 lignes, fait dans l'interface ; signature du SDD inchangée |
| TC-15 | R-01 | Texte plus large que la matrice | Tranché le 15 déc. 2026 (le membre 1 ne livrant pas) : bande aux dimensions du texte (UXD D-02) ; au-delà de 256 colonnes, TEXT\_TOO\_WIDE (MSG-14) | test\_texte\_trop\_long | Passe en Java (TextPatternConverterImplTest, TextConversionWithFontTest) |
| TC-16 | FR-14 | Modifier dans la grille un motif issu du texte | Modification possible, binaire mis à jour | — | Manuel : interface disponible (`./mvnw javafx:run`), à exécuter |
| TC-17 | D-09, D-10, SDD GlyphBitmap | Contrôle de la police | 95 ASCII + 36 accents + € et ° ; dimensions conformes ; aucun glyphe en double | test\_police.py | Passe en Java (JUnit) : ResourceGlyphCatalogTest |
| TC-18 | FR-17, FR-19, IMR-04, T-4, CA-09 | Enregistrer puis rouvrir un .ledproj (croix 8 × 8) | Cellules, nom, dimensions, origine et UUID identiques | test\_aller\_retour\_identique | Passe en Java (JUnit) : JsonProjectRepositoryTest |
| TC-19 | SDD 5.2.2.2 A | Nom et sourceText avec accents et € | Relus à l'identique (UTF-8) | test\_texte\_source\_et\_accents | Passe en Java (JUnit) : JsonProjectRepositoryTest |
| TC-20 | FR-20, IMR-05 | Modifier puis réenregistrer | Version modifiée relue ; createdAt inchangé, modifiedAt mis à jour | test\_resauvegarde\_apres\_modification | Passe en Java (JUnit) : JsonProjectRepositoryTest |
| TC-21 | MSG-09 | Ouvrir un fichier absent | FICHIER\_INTROUVABLE | test\_fichier\_absent | Passe en Java (JUnit) : JsonProjectRepositoryTest |
| TC-22 | SDD § 8, MSG-08, CA-09 | .ledproj corrompus : vide, pas JSON, format ≠ led-matrix-project, UUID invalide, date invalide, nom vide, rows ≠ nombre de lignes, ligne de mauvaise longueur, symbole ≠ 0/1, dimensions hors bornes | PROJET\_ILLISIBLE, sans plantage | test\_fichiers\_illisibles | Passe en Java (JUnit) : 25 fichiers corrompus |
| TC-23 | MSG-08 | Fichier binaire d'une autre application | PROJET\_ILLISIBLE | test\_fichier\_binaire\_quelconque | Passe en Java (JUnit) : JsonProjectRepositoryTest |
| TC-24 | SDD § 8, MSG-15, CA-09 | schemaVersion inconnue | VERSION\_NON\_PRISE\_EN\_CHARGE | test\_version\_future | Passe en Java (JUnit) : JsonProjectRepositoryTest |
| TC-25 | MSG-06 | Dossier inexistant, droits refusés | ECRITURE\_IMPOSSIBLE | test\_dossier\_inexistant, test\_droits\_refuses | Passe en Java (JUnit) : .bin et .ledproj |
| TC-26 | MSG-07, CA-05, MSG-18 | Disque plein simulé pendant l'enregistrement | DISQUE\_PLEIN ; ancien fichier intact ; aucun fichier temporaire restant ; panne en cours d'écriture : WRITE\_INTERRUPTED (MSG-18) | test\_disque\_plein\_ne\_detruit\_pas\_l\_ancien\_fichier | Passe en Java (JUnit) : .bin et .ledproj (disque plein simulé) |
| TC-27 | CA-08, MSG-10 | Fermer avec des modifications non enregistrées | Dialogue à trois choix | — | Manuel : interface disponible (`./mvnw javafx:run`), à exécuter |
| TC-28 | CA-03, PR-03, FR-22 | Générer (octets logiques du SDD, étape intermédiaire de l'export depuis le 15 déc.) les 13 motifs de référence (dont 3 × 5 du SDD) avec le vrai moteur | Octets identiques aux valeurs écrites à l'avance | test\_ca03\_fichier\_identique\_octet\_pour\_octet | Passe en Java : 14/14 vecteurs avec LogicalBinaryEncoderImpl (domaine écrit par le membre 4 le 15 déc.) |
| TC-29 | MSG-12 | Exporter un motif tout éteint | Export fait, avertissement MOTIF\_ETEINT | test\_avertissement\_motif\_eteint | Passe en Java (JUnit) : ExportBinaryUseCaseTest (méthode warnings, proposition) |
| TC-30 | PR-02, MSG-19 | Moteur qui renvoie une mauvaise taille | RESULTAT\_MOTEUR\_INCOHERENT, aucun fichier écrit | test\_moteur\_renvoie\_mauvaise\_taille | Passe en Java (JUnit) : GenerateBinaryUseCaseTest |
| TC-31 | MSG-06, MSG-07, CA-05 | Export vers un dossier absent, disque plein | Code d'erreur ; ancien .bin intact | test\_disque\_plein, test\_dossier\_inexistant | Passe en Java (JUnit) : LocalBinaryFileWriterTest |
| TC-32 | FR-24, CA-03 | Comparer l'inspection binaire au fichier exporté | Identiques octet par octet | — | Manuel : interface disponible (`./mvnw javafx:run`), à exécuter |
| TC-33 | MSG-05, FR-26 | Export réussi dans l'application | Confirmation avec nom et taille en octets | — | Manuel : interface disponible (`./mvnw javafx:run`), à exécuter |
| TC-34 | PERF-01, PERF-04, D-14 | Génération et export sur la taille maximale | Seuils à fixer (OPEN-08) ; proposition 0,1 s et 1 s | test\_performance.py | Mesuré le 15 déc. (64 × 256, écran virtuel) : case changée jusqu'à l'image 15 ms (médiane), 40 ms (max) ; enregistrer 6 ms, ouvrir 4 ms, exporter 0,4 ms ; démarrage 0,6 s. Partie hors interface automatisée : PerformanceTest (seuils D-14 proposés) |
| TC-35 | D-14 | Démarrage de l'application | Proposition : moins de 3 s | — | Manuel : interface disponible (`./mvnw javafx:run`), à exécuter |
| TC-36 | UF-01, CA-01, T-1 | Parcours complet : croix 8 × 8 jusqu'au .bin | Fichier correct en moins de 2 min, sans aide | — | Manuel : interface disponible (`./mvnw javafx:run`), à exécuter |
| TC-37 | SDD § 9.2 | Enregistrer ou exporter sur un fichier existant | Confirmation demandée ; rien n'est écrasé si l'utilisateur annule | — | Manuel : interface disponible (`./mvnw javafx:run`), à exécuter |
| TC-38 | SDD § 8, R-11, MSG-19 | BinaryRepresentation avec des bits de remplissage à 1 | Export refusé, aucun fichier écrit | — | Passe en Java (JUnit) : BinaryIntegrityValidatorTest, Export et Generate |
| TC-39 | SDD 5.2.2.2 A | .ledproj avec une propriété facultative inconnue | Fichier ouvert, propriété ignorée | — | Passe en Java (JUnit) : JsonProjectRepositoryTest |
| TC-40 | SDD § 3.3.4 | Cas d'utilisation testés avec des faux ports | Aucun accès disque ; résultats et erreurs conformes | — | Passe en Java (JUnit) : les 9 cas d'utilisation, avec faux moteur, faux dépôt, faux écrivain, faux services du domaine et faux catalogue |
| TC-41 | PR-07, SDD gestion des erreurs | Une action échoue en cours de route (panne simulée pendant « Inverser », « Effacer ») | Motif, historique et indicateur « modifié » remis à l'état d'avant | — | Passe en Java (JUnit) : WorkspaceModelTest > Robustesse (6 cas) |
| TC-42 | PR-07, SDD § 4.3.1 | Erreur imprévue dans l'interface | Message générique sans détail technique ; trace au journal ; un seul dialogue, pas de rafale | — | Passe en Java (JUnit) : ErrorReporterTest (9 cas) ; à revoir à la main |
| TC-43 | PR-07, SDD § 4.3.1 | .ledproj de plus de 1 Mio, ou dossier choisi à la place d'un fichier | Refusé (MSG-08) avant lecture, sans saturer la mémoire | — | Passe en Java (JUnit) : JsonProjectRepositoryTest |
| TC-44 | PR-07, PR-08 | Démarrage avec une ressource interne absente (police) | Message « Démarrage impossible », trace au journal, fermeture propre | — | Vérifié le 15 déc. en lançant l'application sans la police ; LauncherTest vérifie que l'assemblage réel trouve toutes ses ressources |
| TC-45 | SDD § 4.3 Journalisation | Journal de diagnostic | erreurs-0.log dans ~/.pharmasign/, erreurs seulement, 2 × 512 Kio au plus ; aucun journal possible → l'application marche quand même | — | Passe en Java (JUnit) : DiagnosticLogTest |
| TC-46 | D-06, D-14, UXD tableau 21 | Grille 64 × 256 : seules les cases visibles sont dessinées ; zoom 50 % à 400 % (Ctrl+molette, Ctrl+plus/moins/0, aussi Ctrl+= en AZERTY) | Canvas à la taille de la zone visible (362 × 477 px en 1024 × 640, au lieu de 7 964 × 2 012) | — | Passe : GridGeometryTest, ZoomTest ; robot d'interface |
| TC-47 | CA-08, MSG-10 | « Quitter » (Ctrl+Q) avec des modifications non enregistrées | Dialogue à trois choix ; Annuler garde la fenêtre | — | Corrigé le 15 déc. (fermait sans demander) ; vérifié par le robot d'interface |
| TC-48 | UXD § 6.x, maquette 10 | Dialogues après apparition d'un message (export réussi ou en échec, dimensions invalides, LED coupées) | La fenêtre s'agrandit ; aucun bouton ni texte coupé | — | Corrigé le 15 déc. (boutons hors fenêtre après export) ; vérifié par le robot en 1024 × 640 et 1366 × 768 |
| TC-49 | D-06 | Boutons d'étapes 1 à 4 | 1 : dimensions ; 2 : motif ; 3 : ouvre le binaire ; 4 : export | — | Corrigé le 15 déc. (étiquettes inactives) ; vérifié par le robot |
| TC-50 | Montage de l'équipe (décision du 15 déc.) | Exporter un motif fixe et un texte défilant pour le montage 2 × 27C64 | Deux fichiers « nom_U4.bin » et « nom_U5.bin » de 8 192 octets ; octets identiques à ceux de film_pharmacie_16 (image 120) et de pharmacie_de_la_gare (204 images du texte défilant) | — | Passe : TwoEpromPanelAdapterTest, ExportBinaryUseCaseTest, MontageReferenceTest (fichiers de l'équipe, sur ce poste) ; relu par un décodeur Python indépendant |
| TC-51 | Montage de l'équipe | Exporter un motif de plus de 16 lignes, ou de plus de 240 colonnes | Export refusé avec un message (CIRCUIT_TOO_TALL, CIRCUIT_TOO_LONG ; textes proposés, sans numéro UXD), « Exporter » grisé, rien n'est écrit | — | Passe : ExportBinaryUseCaseTest, ErrorMessagesTest, WorkspaceModelTest ; robot (64 × 256) |
| TC-52 | Évolutivité (C13, C14 du SDD ; proposition) | Remplacer le montage par un faux montage 8 × 32 à une seule mémoire | Export, limites, tableau et textes suivent le profil du montage, sans modifier l'export ni l'interface | — | Passe : ExportBinaryUseCaseTest, BinaryRowsTest, HardwareTextsTest, HardwareAdaptedOutputTest ; robot sur écran virtuel avec les deux montages |
| TC-53 | Montage à une EPROM U7 (décision du 15 déc.) | Exporter une image fixe et un texte défilant pour le circuit Proteus « Pharmacie » | Un fichier « nom_U7.bin » de 8 192 octets ; images identiques à celles des fichiers qui marchent sur ce circuit ; un passage du texte étalé sur 128 écrans ; plus de 112 colonnes refusé | — | Passe : SingleEpromPanelAdapterTest, HardwareTextsTest ; 68 images de référence comparées. Essai dans Proteus : à faire |
| TC-54 | Animations (demande du 16 déc., hors SRS) | Les 27 effets, sur un dessin, un texte court et un texte long | Images 16 × 16 qui changent ; le motif n'est jamais modifié | — | Passe : PatternAnimatorTest |
| TC-55 | UXD section 11 | Éclairs de chaque effet, seul et dans une séquence | 3 par seconde au plus | — | Passe : PatternAnimatorTest, SequenceTest (27 effets, boucle de 2 s, la plus sévère) |
| TC-56 | Animations | Exporter un motif animé, puis relire le fichier comme le circuit | Chaque image relue est celle de l'aperçu | — | Passe : AnimationWorkspaceTest (U7), TwoEpromWorkspaceTest (U4 + U5, tous les effets, dessin et texte) |
| TC-57 | Animations | Texte trop long pour un effet | Il défile, avec un message ; limite : 6 pages sur la boucle de 2 s (U7), 25 sur celle de 13 s (U4 + U5) | — | Passe : PatternAnimatorTest |
| TC-58 | Rythme | Même effet sur une boucle courte et sur une boucle longue | Boucle de 2 s : un passage ; boucle de 13 s : l'effet se répète environ toutes les 3 s, il n'est pas étiré | — | Passe : PatternAnimatorTest, TwoEpromWorkspaceTest |
| TC-59 | Composition (demande du 16 déc.) | Image + texte + image avec « Ajouter après » ; modifier, annuler | Éléments à 2 colonnes d'écart, centrés en hauteur ; annulable ; trop large : refusé sans rien perdre | — | Passe : CompositionTest |
| TC-60 | Séquences (demande du 16 déc.) | Plusieurs animations dans un seul export | 3 au plus avec U7, 6 avec U4 + U5 ; ordre respecté ; textes servis d'abord ; fichiers identiques à l'aperçu | — | Passe : SequenceTest, TwoEpromWorkspaceTest |
| TC-61 | FR-04 à FR-06 | Bibliothèque : 19 motifs de pharmacie, 9 enseignes, 30 motifs D-16 | 58 motifs, tous différents ; enseignes de 112 colonnes au plus ; copies neuves | — | Passe : BuiltInPatternCatalogTest |
| TC-62 | Bibliothèque | Charger une enseigne en un clic | Elle défile aussitôt ; un seul « annuler » | — | Passe : AnimationWorkspaceTest |
| TC-63 | Maquettes du 16 déc. | Redimensionner avec ancrage, vue binaire du motif, compteur de texte | LED perdues annoncées ; bits de remplissage distingués | — | Passe : TasseScreensModelTest, LogicalRowsTest |
| TC-64 | Nom PharmaSign | Premier lancement avec un ancien dossier `~/.generateur-led` | Projets récents repris dans `~/.pharmasign` ; ancien dossier intact | — | Passe : JsonRecentProjectsTest |
| TC-65 | Accueil | Enseigne animée : serpent autour de la coupe | Le dessin reste dans la croix, le serpent avance sans reculer | — | Passe : HygieiaCupTest |
| TC-66 | Accueil | Fenêtre de 1366 × 860 et de 1024 × 640 ; 0, 1 et 8 projets, nom très long, fichier introuvable | Rien de coupé ; seule la liste défile | — | Vérifié le 17 déc. par le robot d'interface (captures) |
| TC-67 | Aperçu | Bouton de vitesse 1×, 2×, 4× plus lent ; pause | 67, 37 et 19 images en 1,2 s ; 1 en pause ; le fichier exporté ne change pas | — | Vérifié le 17 déc. par le robot d'interface (mesure) |
| TC-68 | Montage U4 + U5 actif (décision du 17 déc.) | Cadence du profil comparée au rapport de l'équipe (§ 5.3 : 2 516 Hz, division par 8) | 50,87 ms par image, boucle de 13,0 s | — | Passe : HardwareAdaptedOutputTest, TwoEpromWorkspaceTest |
| TC-69 | Montage U4 + U5 | Simuler dans Proteus 8.13 : coupe d'Hygie fixe, petit motif, « Remplir », texte PHARMACIE ; comparer les captures aux fichiers | Aucune LED manquante ; images dans l'ordre ; les 256 images sont lues | — | Passe le 17 déc., sur une copie du circuit du 14 déc. recâblée d'après le rapport (Q10 vers U3:B ; Q14 et Q15 vers A10 et A11 ; 2 516 Hz). 0 LED manquante sur 36 captures ; LED en trop : voir AN-12. Puis essayé avec succès sur le circuit de l'équipe par l'utilisatrice |
| TC-70 | FR-17, FR-19, IMR-04, T-4, CA-09 | Enregistrer puis rouvrir un effet, et trois animations | Effets, ordre et export identiques ; sans effet, le fichier est exactement celui du SDD | — | Passe : TwoEpromWorkspaceTest, JsonProjectRepositoryTest |
| TC-71 | .ledproj | Effet inconnu ; liste d'animations incohérente | Motif ouvert sans effet ; fichier refusé (MSG-08) | — | Passe : JsonProjectRepositoryTest |
| TC-72 | Aperçu fidèle | Sans effet : petit motif, 16 × 16, texte long | L'aperçu et les fichiers montrent la même chose : centré, tel quel, défilant à 8 colonnes par seconde environ | — | Passe : TwoEpromWorkspaceTest |
| TC-73 | Accueil | Charge du processeur, animation en marche (écran virtuel, sans carte graphique) | 19 % d'un cœur, contre 40 % avant ; 1 % à l'arrêt ; en pause si la fenêtre est derrière une autre | — | Mesuré le 17 déc. (la pause n'a pas été mesurée) |
| TC-74 | Icône de l'application | Ouvrir l'application ; fichiers de 16 à 512 px | Croix de pharmacie en LED (icône de Brian Brusly) | — | Passe : AppIconTest ; présence sur la fenêtre vérifiée par le robot |

## Exigences sans cas de test et anomalies relevées

Couverture des groupes qui n'avaient pas de cas au départ :

- FR-04 à FR-06 (bibliothèque) : TC-61 et TC-62 ; 9 ressources corrompues refusées.
- FR-07 à FR-10 (édition de la grille), D-04 (annuler, rétablir), SCR-08 et SCR-09 : WorkspaceModelTest et TasseScreensModelTest.
- FR-15, FR-16 (aperçu) : GridGeometryTest, ZoomTest ; l'affichage lui-même se vérifie à l'écran.
- FR-21, FR-22 (génération binaire) : TC-28 et LogicalBinaryEncoderImplTest.
- FR-18 (nom et emplacement) : dialogue du système, à vérifier à la main.
- CA-02, CA-06, CA-07 (SUS, clavier, contrastes) : **sans résultat**, ils relèvent de T19 (membres 2 et 3).

Fonctions absentes du SRS, du SDD et de l'UXD, à faire valider par l'équipe : animations, composition, séquences, enseignes (TC-54 à TC-62).

Anomalies et questions relevées :

| ID | Constat | Source | À qui | État |
| --- | --- | --- | --- | --- |
| AN-01 | Dans la première version de la police, « Ô » et « ô » avaient le même dessin (idem « Ö » et « ö »). | test\_glyphes\_distincts | Membre 4 | Corrigé |
| AN-02 | D-10 remplace un caractère inconnu par une colonne vide ; MSG-03 parle d'un espace. Les deux donnent des largeurs différentes. | TC-11 | Membre 2 | Fermé : un espace (UXD mise à jour du 14 déc.) |
| AN-03 | Aucun message n'est prévu quand un texte dépasse 256 colonnes (environ 43 caractères). | TC-15 | Membre 2 | Fermé : MSG-14 (UXD mise à jour du 14 déc.), branché sur TEXT\_TOO\_WIDE |
| AN-04 | L'UXD ne dit pas où placer un texte plus court que la matrice : à gauche ou au centre ? Le prototype le cale à gauche. | TC-06 | Membre 2 | Ouvert (le code cale à gauche, D-09) |
| AN-05 | Une majuscule accentuée ne tient pas en 7 lignes : le prototype réduit la lettre à 5 lignes sous l'accent. Ce choix visuel est à valider. | TC-17 | Équipe | Ouvert |
| AN-06 | Le .bin D-12 n'a pas le format de la maquette Proteus de la croix (bit de poids faible à gauche, 4 matrices entrelacées). | Comparaison | Membre 1, équipe | Contourné le 15 déc. : un adaptateur par montage (TC-50 à TC-53) ; écart avec le SDD à faire valider |
| AN-07 | Le .ledproj (SDD § 5.2.2.2 A) contient pattern.sourceText, mais la classe Pattern du diagramme F-1 n'a pas ce champ. Copie provisoire : sourceText facultatif. | TC-19 | Membre 1 (question 7) | Ouvert |
| AN-08 | Le tableau du SDD § 5.2.1 met codePoint dans GlyphBitmap ; le diagramme F-1 le met dans Glyph (qui contient un GlyphBitmap). Le code suit F-1. | TC-17 | Membre 1 | Ouvert (mineur) |
| AN-09 | MSG-09 se termine par « Le retirer de la liste ? », qui ne convient qu'aux projets récents (D-19). Le même code FILE\_NOT\_FOUND sert à l'ouverture par le dialogue : le texte actuel omet la question. | TC-21 | Membre 2 | Ouvert (mineur) |
| AN-10 | La capture du schéma (5 120 Hz, division par 16) ne correspond plus au montage décrit par le rapport de l'équipe (2 516 Hz, division par 8). | TC-68 | Équipe | Corrigé dans l'application ; à contrôler sur le circuit (U3:B, broche 13, sur Q10) |
| AN-11 | Le .ledproj ne gardait ni l'effet ni les autres animations. | TC-70 | Membre 1 (format du SDD) | Corrigé le 17 déc. : propriété facultative « animations », schemaVersion 1 inchangé ; à valider |
| AN-12 | Dans Proteus, une LED allumée éclaire parfois aussi sa voisine de droite. Même défaut avec les fichiers d'origine de l'équipe. | TC-69 | Équipe (circuit) | Ouvert ; ne vient pas de l'application |
| AN-13 | Dans le circuit du 14 déc., A10 et A11 des deux EPROM sont à la masse : 64 images lues sur 256, l'animation est coupée au quart. | TC-69 | Équipe (circuit) | À contrôler : il faut Q14 sur A10 et Q15 sur A11 (rapport, § 4.3) |
