# Maquettes de Tasse du 16 décembre 2026 : ce qui est appliqué

Sources : `docs/equipe/tasse/prototype_final/` et les 12 maquettes « Thème sombre ». Tests : 437, tous verts.

| Écran | Appliqué | Classe |
| --- | --- | --- |
| Tous | Thème sombre | `theme.css`, `Theme` |
| SCR-01 Accueil | Vignette, nom et taille des projets récents ; chemin et date en infobulle | `HomeView` |
| SCR-02 Nouvelle matrice | Formats, « Personnalisée », erreur sous chaque champ | `NewMatrixDialog`, `DimensionFields` |
| SCR-03, 04 | Barre d'outils, étapes soulignées, onglets en boutons, grille centrée | `MainView`, `GridView` |
| SCR-05 Bibliothèque | Catégories en boutons, vignettes avec taille, aperçu LED | `LibraryPanel` |
| SCR-06 Texte | Compteur « 2 / 42 », taille double à partir de 16 lignes (TC-14) | `TextPanel`, `WorkspaceModel` |
| SCR-07 | Survol relié entre la grille et le tableau, bits de remplissage entre parenthèses | `LogicalRows`, `MainView` |
| SCR-08 | Un bouton par choix, aperçu du résultat | `AdaptDialog` |
| SCR-09 | Ancrage haut gauche ou centre, LED perdues annoncées | `ResizeDialog` |
| SCR-10, 11, 12 | Export, modifications non enregistrées, aide (F6, Ctrl+Suppr) | `ExportDialog`, `Dialogs`, `HelpDialog` |
| Prototype | Teinte des LED de l'aperçu (D-20) | `Theme.Tint` |

## Écarts volontaires

| Maquette | Ce qui est fait | Pourquoi |
| --- | --- | --- |
| Export de « croix-8×8.bin », 8 octets | `nom_U7.bin`, 8 192 octets | Décision du 15 déc. : fichier pour le montage |
| Tableau binaire du motif seul | Motif, ou « Montage (U7) » | Garder la vue des octets réellement exportés |
| « Le défilement est assuré par le circuit externe » | Dit si le fichier exporté défile ou reste fixe | Le défilement est précalculé dans le fichier |
| Prototype : clair ou sombre selon le système | Sombre uniquement | Décision de l'utilisatrice, 16 déc. ; écart avec A11Y-12 (UXD) à signaler à Saturation |
| Catégories sans nombre | Nombre de motifs affiché | UXD § 6.5 |
| Pas de numéros en bordure | Masqués, réactivables dans Affichage | UXD § 6.2 (affichés, désactivables) : à confirmer |
| LED vertes #18F400 | Valeur du prototype | L'UXD du 14 déc. dit #4ADE80 : D-20 et le tableau 10 sont à mettre à jour par Saturation |
| Étapes « ✓ Matrice (fait) » | « ✓ 1 Matrice › 2 Motif › … », infobulle par étape, état complet pour lecteur d'écran | Décision de l'utilisatrice, 16 déc. : plus clair ; écart avec l'UXD § 6.1 (texte « fait » visible) à signaler |

## Pharmacie et animations (16 déc., demandes de l'utilisatrice)

- « Animer ce motif » : 27 effets en 4 familles (Défiler, Apparaître, Bouger, Lumière), sous la bibliothèque et le texte. Cliquer un effet le choisit et le joue dans l'aperçu (Pause / Lire) ; le survol ne change rien ; l'export écrit l'animation dans « nom_U7.bin ».
- Onglet « Dessiner » supprimé (décision de l'utilisatrice) : outils Basculer / Allumer / Éteindre / Effacer tout / Inverser au-dessus de la grille, comme dans Paint. Écart avec l'UXD et les maquettes (3 onglets).
- Motif qui tient sur le panneau : centré. Texte plus large : il défile avec l'effet (défiler, va-et-vient, vague, cadre) ou il est coupé entre les lettres, page par page (6 pages au plus, sinon il défile).
- Bibliothèque : « Pharmacie » (13 motifs 16 × 16) et « Pharmacie animée » (19 points de départ modifiables) d'abord, puis les 30 motifs de D-16.
- Chargement en un clic : centré, ou la matrice prend la taille d'un motif plus grand. SCR-08 reste accessible par « Placer autrement… ».
- Barre d'outils : icônes avec leur nom, sans cadre ; texte « Rien à annuler » retiré.
- Principe : le montage lit 128 écrans en boucle (2 s) ; AnimationComposer les partage entre les images. Circuit et adaptateurs inchangés.
- **Écarts à faire valider** : CON-06 (SDD) et section 11 de l'UXD mettent l'animation hors du MVP ; D-16 prévoyait 30 motifs ; SCR-08 n'est plus ouvert d'office.
- **Limite** : l'effet n'est pas gardé dans le .ledproj (format fixé par le SDD). Pas encore essayé dans Proteus.

## Écran allégé (16 déc., demande de l'utilisatrice)

- Plus d'onglets à gauche : champ « Écrire un texte… » en haut, catégories en liste déroulante, images sans texte (nom dans l'infobulle).
- Une seule barre en haut : icônes (nom et raccourci dans l'infobulle, et dans les menus) et étapes 1 à 4. Zoom dans la barre d'état.
- À droite : aperçu, teintes en pastilles, animations juste dessous ; un effet ou un modèle se joue au clic, pas au survol (demande de l'utilisatrice).
- Tableau binaire caché par défaut : il s'ouvre par l'étape « 3 Vérifier ».
- Retirés : titre « Grille n × n » (déjà en bas), bouton « Convertir » (conversion à la frappe ou Entrée), explication de la bande, MSG-12 permanent (gardé dans le dialogue d'export).
- **Écarts à faire valider** : UXD et maquettes (3 onglets, textes sous les vignettes, binaire toujours visible).
- Aperçu de hauteur fixe : les boutons d'effets ne se déplacent plus quand une animation démarre.

## Composition et nom PharmaSign (16 déc., demandes de l'utilisatrice)

- Choix « Remplacer / Ajouter après » en haut à gauche, valable pour le texte et les images. « Ajouter après » colle l'élément 2 colonnes après la dernière LED allumée, centré en hauteur ; Entrée valide le texte et le suivant se met après. Le résultat est un motif ordinaire : retouche, animation, enregistrement, export.
- Code : `WorkspaceModel.addText`, `addLibraryPattern`, `add(AnimatedStart)` ; tests : `CompositionTest`. Format .ledproj inchangé : la composition est enregistrée comme un motif GRAPHICAL, sans ses morceaux.
- Limites : 112 colonnes à l'export (montage U7), 256 au total.
- Nom « PharmaSign » : fenêtres, accueil, aide, pom.xml, LISEZMOI, dossier `~/.pharmasign` (liste des projets récents reprise de l'ancien dossier). Inchangés : paquet `com.ledmatrix` (R-04) et marqueur `led-matrix-project` du .ledproj (SDD).
- **À faire valider** : composition absente du SRS, du SDD et de l'UXD ; nom à reporter dans les documents des autres membres.

## Plusieurs animations dans un seul .bin (16 déc., demande de l'utilisatrice)

- Bande sous la grille (`SceneStrip`) : « + Animation », une vignette par animation, ✕ pour supprimer, « Tout voir » pour jouer la boucle à la vitesse du montage.
- `ScreenSharing` partage les écrans lus : 42 au moins par animation, donc 3 au plus pour 128 écrans (6 pour 256). Le nombre vient du profil du montage : rien à changer dans l'interface avec un autre adaptateur. Les textes qui défilent sont servis d'abord ; une grille vide ne prend pas de temps.
- Circuit et adaptateurs inchangés. Vérifié : chaque écran de l'EPROM relu = aperçu (`SequenceTest`) ; 3 éclairs par seconde au plus, pour les 27 effets.
- Limites : boucle de 2,05 s avec U7, donc texte long signalé comme trop rapide. Le .ledproj (SDD) ne garde que le motif affiché : un message le dit avant d'enregistrer. La durée de 2,048 s est encore écrite dans `AnimationPlayer`, car le profil du montage ne la donne pas : à revoir avec le prochain circuit.
- **À faire valider** : fonction absente du SRS, du SDD et de l'UXD. Pas encore essayé dans Proteus.

## Décor de l'accueil (demande de l'utilisatrice, 16 déc.)

Enseigne de pharmacie en croix, assombrie, à droite des boutons (`PharmacySign`). Elle joue en fondu : une onde, un motif de la bibliothèque, « PHARMACIE » qui défile. Absente des maquettes de Tasse ; décorative seulement. Image fixe si le système demande de réduire les animations. Un premier essai (mur de LED en fond d'écran) a été abandonné.

## Emblèmes et enseignes de pharmacie (demande de l'utilisatrice, 17 déc.)

- Catégorie « Pharmacie » : + coupe d'Hygie, bâton d'Esculape, caducée, comprimé, stéthoscope, plante médicinale (19 motifs 16 × 16).
- Nouvelle catégorie « Enseignes qui défilent » : 9 enseignes (PHARMACIE, DE GARDE, OUVERT 24H/24…), de 112 colonnes au plus (limite du montage U7). Un clic les charge avec l'effet « Vers la gauche ».
- « Pharmacie animée » : + 4 modèles avec le serpent et le caducée.
- Accueil : titre agrandi, enseigne agrandie, serpent qui s'enroule autour de la coupe (`HygieiaCup`).
- Dessins : proposition du membre 4, hors UXD D-16, à valider par l'équipe. 518 tests.
- Accueil recomposé (même jour) : colonne de texte et enseigne centrées ensemble, accroche raccourcie, boutons agrandis, projets récents sans cadre ; seule la liste défile.
- Aperçu : bouton de vitesse « 1× / Ralenti 2× / Ralenti 4× » (demande du 17 déc.) ; vitesse réelle au départ, aucun effet sur le fichier exporté.

## Montage U4 + U5 actif (17 déc., demande de l'utilisatrice)

- L'export écrit de nouveau « nom_U4.bin » et « nom_U5.bin ». Les mentions de U7 plus haut décrivent l'état du 16 déc.
- Cadence tirée du rapport de l'équipe : 50,87 ms par image, boucle de 13 s (voir `Format_montage_U4_U5.md`). La durée vient maintenant du profil du montage (`HardwareProfile.imageSeconds`).
- Conséquences : textes jusqu'à 240 colonnes, 6 animations au plus, 25 pages au lieu de 6 pour les effets sur un texte long ; un effet se répète environ toutes les 3 s.

## Corrections du 17 déc. (demande de l'utilisatrice)

- **Enregistrement** : le .ledproj garde l'effet et toutes les animations (`AnimatedPattern`, propriété facultative « animations »). Les mentions contraires plus haut sont dépassées. schemaVersion reste 1 : un logiciel conforme au SDD ignore la propriété. À valider par l'équipe.
- **Aperçu fidèle** : il montre toujours le panneau. Sans effet, un texte long défile (environ 8 colonnes par seconde, au lieu de 20) et un petit motif est centré, dans l'aperçu comme dans l'export.
- « Nouvelle matrice » propose d'abord la taille du panneau (16 × 16).
- Accueil : charge du processeur divisée par deux (19 % d'un cœur au lieu de 40 %, sans carte graphique), même aspect.
- Essai dans Proteus : voir TC-69, AN-12 et AN-13 du plan de tests.
