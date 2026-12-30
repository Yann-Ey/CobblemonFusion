# Pièges connus (à lire avant de coder)

## Hérités du One Block (même stack)
- **Cobblemon 1.8 en dev** : il faut GraalVM en `localRuntime` (sinon le jeu se fige au chargement, `NoClassDefFoundError: org/graalvm/polyglot/HostAccess`).
- **Serveur de dev** : icu4j (bibliothèque client de Minecraft) est retiré par Loom ; GraalVM en a besoin → `devServerExtra` dans build.gradle. Testé par `tools/ci/server-smoke.sh` en CI.
- **Fonctions Kotlin de Cobblemon depuis Java** : compagnon → `PokemonProperties.Companion.parse(...)` ; paramètres par défaut non générés → les passer tous ; observables → `subscribe(Priority.NORMAL, (Consumer<Event>) Classe::methode)` (le cast évite l'ambiguïté avec la surcharge Kotlin).
- **Ne jamais recompiler pendant qu'un jeu de test tourne** (jar verrouillé sous Windows, crash).
- Noms français des Pokémon : vérifier (ex. Lewsor = Elgyem, Neitram = Beheeyem).
- **Mixin client sans refmap = crash dans le vrai jeu** : les mixins client vont dans `src/client/resources/<modid>.client.mixins.json`. `tools/ci/check_jar.py` le vérifie.
- **GameTest** : deux tests qui touchent le même état global doivent avoir des `batch` différents.

## Propres à Fusion
- **Project Fusion est obligatoire** (client et serveur), depuis la 0.3.0 ; avant, c'était Fusionmon. Un Pokémon déjà fusionné par Fusionmon n'est pas reconnu : commencer un monde neuf.
- **Le corps est l'espèce** du Pokémon (forme, niveau, IV, talent) et la tête (« soul ») est dans ses données et ses aspects. Fusionmon faisait l'inverse : pour dessiner une fusion, prendre l'espèce du corps.
- **Une fusion ne se refusionne pas** : repartir de `Fusions.body` ou `Fusions.head` (voir `MidDuel.absorb` : le gagnant garde son corps et prend la tête de la victime).
- **Nom de la fusion rangé dans le surnom** : Project Fusion le fait à certains lancements seulement. `FusionLabel` doit donc afficher le surnom, sinon « ??? » apparaît une fois sur trois environ.
- **Bulle « Tête / Corps »** en haut de l'écran quand on vise une fusion : elle recouvre la barre de boss. Coupée dans les modpacks (`config/cobblemon_project_fusion-client.json`, `parentsPopup: false`).
- **Apparence** : elle se choisit dans le Fusionneur (Fuser) au moment de fusionner. Une fusion déjà faite s'y affiche mais ne s'y modifie pas : il faut la séparer puis la refaire. Les textes de cet écran sont écrits en anglais dans son code, donc non traduisibles par un fichier de langue.

- **Mode tournage** (`film/`) : `FuserMachine` appelle par réflexion des méthodes internes du Fuser (`start`, `reset`, `changed`). À chaque nouvelle version de Project Fusion, relancer `FilmGameTest`, qui échoue si elles ont changé.

## Jar recopié pour le développement (build.gradle, jamais livré)
- **Project Fusion** : deux de ses mixins citent une méthode sans son type de retour. Le vrai jeu l'accepte, mais en développement Fabric Loader plante (`"desc" is null` dans `MixinIntermediaryDevRemapper`). `projectFusionJar` complète ces deux textes. Si une nouvelle version plante pareil, compléter la liste.

## Français partout
`en_us.json` contient volontairement les textes français (choix de Yann) : Minecraft s'en sert pour toutes les langues sans
traduction, le mod reste donc en français même si le jeu est en anglais. Modifier les deux fichiers à la fois. Les noms de fusion
sont composés par Project Fusion avec les noms anglais des espèces : `FusionNameMixin` lui donne les noms français.

## Combats à plusieurs joueurs
`BattleBuilder.pvp2v2` exige la liste des Pokémon de tête (`MidDuel.leads`) : lui passer `null` fait planter le serveur.
Un spectateur ou un joueur sans Pokémon ne doit jamais être tiré au sort (`MidDuel.canFight`). `FullGameTest` joue une partie
entière avec des joueurs simulés, en 1v1 et en 2v2 : à relancer dès qu'on touche au mini-duel ou au combat final.

## Stade
- **Chunks gardés chargés** : sans ticket (`ArenaStructure.HOLD`), chaque bloc posé loin des joueurs recharge son chunk et fige le serveur.
- **Pose chunk par chunk** (`ArenaFile.order`) : couche par couche, la première fait de l'ombre sur tout le terrain et l'image se fige chez les joueurs proches.
- **Toit** : le stade est au-dessus du point de départ du monde. `ArenaZone` redescend sur le terrain un joueur sans lit qui réapparaît.

## Coupures et morts (essais du 25/12)

- Le mod enregistre sa partie toutes les 10 s, Minecraft le monde et les joueurs toutes les 5 min. Le monde est donc enregistré au lancement (`SavedGame.saveWorld`), sinon une coupure au début rend la partie sans le kit.
- Une mort coupe un combat Cobblemon : pas de dégâts pendant la finale (`ALLOW_DAMAGE`), sauf `/kill` et le vide.
- Le stade est sombre par endroits : `ArenaZone.noSpawn` y bloque les apparitions de Minecraft (mixin) et de Cobblemon.
- Un joueur mort à l'appel du combat final réapparaît avant (`GameManager.reviveAll`), sinon le combat démarre par-dessus son écran de mort.
- Les combats de la finale ne rapportent pas d'expérience (`ArenaBattles`), sinon le gagnant passe au niveau 51 avant le combat suivant.

## Enregistrement toutes les 30 s (2026-12-25)
- Minecraft n'enregistre les joueurs que toutes les 5 min, mais les blocs et coffres en continu. `PlayerSaves` enregistre donc les joueurs toutes les 30 s, comme Cobblemon ses équipes.
- Les fichiers sont écrits hors du fil du jeu : sur le PC de Yann, `PlayerList.saveAll()` y prenait 41 ms en général, une fois 1,1 s. Attendre la fin de l'écriture (`writing.join()`) avant que Minecraft n'écrive les mêmes.
- Ne pas appeler `saveEverything` à la place : il réécrit aussi les entités et les chunks.
- En solo, l'inventaire de l'hôte est relu dans `level.dat`, pas dans `playerdata`.
- Restent à 5 min : succès, statistiques, objets posés au sol et autres entités. Mettre le jeu en pause en solo enregistre tout.
