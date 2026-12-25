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
- **Fusionmon est obligatoire** (client et serveur). Il annonce Cobblemon 1.7.3 à 1.8.2 ; nous tournons en 1.8.4 : sa compatibilité est vérifiée par le serveur de test de la CI et doit l'être en jeu (modèles des fusions).
- **Une fusion ne se refusionne pas** : `FusionService.makeFusion` attend deux Pokémon normaux. Pour fusionner une fusion, repartir de sa tête (`FusionData.readHead`) : voir `MidDuel.absorb`.
- **Fusions jamais vues = silhouettes** côté Fusionmon (Fusion Album) dans ses écrans de fusion : comportement normal, pas un bug du mod.
- **Pas de réseau vers CurseMaven depuis la session cloud de Claude** : compiler en local avec `-PfusionStub` ; la vraie compilation et les tests passent par la CI.

## Fusionmon compilé avec un Loom plus récent
Le jar de Fusionmon 0.2.3-beta déclare `Fabric-Loom-Version: 1.18.4` dans son manifeste. Notre Loom 1.11.8 refuse alors de le
charger (« Mod was built with a newer version of Loom »), et Loom 1.18 exige Java 25 pour Gradle. `build.gradle` recopie donc
le jar dans `build/fusionmon/` en retirant seulement cet attribut. Si on change de version de Fusionmon, la copie est refaite.

## Français partout
`en_us.json` contient volontairement les textes français (choix de Yann) : Minecraft s'en sert pour toutes les langues sans
traduction, le mod reste donc en français même si le jeu est en anglais. Modifier les deux fichiers à la fois. Les noms de fusion
sont composés par Fusionmon avec les noms anglais des espèces : `FusionCalculatorMixin` lui donne les noms français.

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
