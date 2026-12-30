# Décisions de Yann (source de vérité)

2026-12-21, fil « Choisir le prochain mod Skyblock Cobblemon » :
- Concept retenu : « chaque bloc cassé = une fusion », course entre joueurs puis combat final (avant le Lucky Skyblock). Référence FR à dépasser : Minoc, « Casser un Bloc = un Pokémon » (oct. 2026). Références US : BeckBroPlays « 2v2 Fusion Pokemon Race », AlsoSirud « Fusion vs Mega Lucky Block Race ».
- **Pas de modélisation 3D** : on s'appuie sur un mod de fusion existant → Fusionmon (n'importe quelle paire, modèle généré).
- Mode **1 contre 1 ou 2 contre 2**, choisi en début de partie.
- **Chaque type de bloc donne toujours la même fusion pendant une partie**, et les blocs donnent **aussi des objets et leurs blocs** (drop normal gardé).
- Rebondissements gardés : **mini-duel à mi-partie** (le gagnant absorbe un Pokémon de l'autre) et **blocs rares « boss fusion géant »** (battu = bon objet ; capturé = cheaté mais très difficile). Pas de sabotages.
- Durée **configurable, 1 h par défaut, jusqu'à 2 h**.
- Arène finale : **le stade du mod gambling** (`arena.nbt`, non redistribuable, reste sur le PC).

2026-12-22, fil « Créer une direction artistique commune aux mods » :
- **Menus** en stand de fête foraine (bois, store, fiches). **En jeu** minimaliste : pas de barre en haut, pas de bois ni de cadre, l'heure et les têtes en bas à droite. La touche H cache tout.
- Grands moments en plein écran : duel façon jeux Pokémon, entrée d'un boss, Panthéon à la fin. Les autres annonces sont sur l'enseigne en bois, le reste en petites notifications.
- Images des Pokémon : pixel art de Pokémon Noir et Blanc, **jamais dans Git** (non redistribuable), lues dans le pack de textures privé `pokemon-pixel-art.zip`. Une fusion n'a pas d'image : on montre le modèle 3D de Fusionmon.

2026-12-30, fil « Refaire Fusion avec Project Fusion » :
- Yann demande de remplacer Fusionmon par **Cobblemon Project Fusion** (apparence plus propre et modifiable en jeu). Licence « tous droits réservés », modpacks autorisés si la fusion n'est pas payante.
- Yann veut filmer dix TikToks de fusions : on doit **voir** les deux Pokémon fusionner, mais sans perdre une minute en commandes et en menus → mode tournage (`/fusion tiktok`, touche N).

Choix par défaut de Claude (réversibles, à valider en jeu) :
- Une fusion sort dans 25 % des casses, un objet bonus dans 35 % ; niveaux 3 à 12 ; 3 % de légendaires dans les tirages ; shiny 1 sur 256.
- Starter fusionné avec une espèce au hasard.
- Mini-duel à 50 % de la partie, au niveau 30 (temporaire, via le format de combat), chrono en pause pendant le duel. Un joueur qui n'a qu'un Pokémon ne le perd pas.
- Boss : 1 bloc sur 400, niveau 70, taille ×3, capture 20 fois plus dure, IV parfaits une fois capturé.
- L'entrée d'un boss n'est montrée qu'à ceux qui sont à moins de 48 blocs de lui ; les autres ont une notification.
- Le mini-duel attend la fin des combats en cours, une minute au plus.
- La touche de combat de Cobblemon (R) est libérée toute seule au lancement : les raccourcis d'autres mods (Iris, JEI…) restés par défaut dessus sont retirés.
- Partie gardée dans `<monde>/cobblemonfusion/partie.json` (toutes les 10 s). Au retour, elle attend en pause que tout le monde soit là ; `/fusion resume` repart sans attendre. `/fusion stop` l'efface.
- Le stade est lu en arrière-plan avec `ArenaFile`, sans tout garder en objets : `NbtIo.readCompressed` faisait planter le jeu à 2,5 Go de mémoire.
- Les grands moments de la partie sont annoncés au mod B-roll s'il est installé (`BrollMarks`, côté client), pour les repères et les plans extérieurs ; ni paquet réseau ni dépendance en plus.
