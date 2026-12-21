# Conception — Cobblemon Fusion

Doc complet (validé avec Yann) : https://claude.ai/artifact/UrLcMqgDU9hitJzrytZiV2 — décisions dans `docs/decisions.md`.

## En une phrase
Toi contre ton invité (ou 2 contre 2) dans un monde normal : chaque bloc cassé peut faire sortir une fusion Pokémon (Fusionmon) ou un objet ; après 1 h, mini-duel passé, combat final dans le stade.

## Architecture (`src/main/java/io/github/yanney/cobblemonfusion`)
- `config/FusionConfig` : tout l'équilibrage (`config/cobblemonfusion.json`).
- `game/GameManager` : partie, chrono (barre de boss), graine, kit, starter, fin → arène. `GameSetup` + `client/SetupScreen` : menu de début de partie (repris du mod gambling).
- `game/Teams` : équipes rouge/bleue du 2v2.
- `game/MidDuel` : mini-duel à mi-partie + absorption (fusion du Pokémon perdu dans le Pokémon de tête du gagnant).
- `game/ArenaStructure`, `game/ArenaBattles` : stade recollé en 0,0 et combat final (1v1 roi de la colline, ou 2v2).
- `fusion/FusionFactory` : tirage d'espèces et création des fusions via `FusionService.makeFusion` de Fusionmon.
- `fusion/BlockTable` : ce que donne chaque type de bloc pendant une partie (graine + identifiant du bloc).
- `fusion/BlockDrops` : réaction à un bloc cassé. `fusion/BossFusion` : boss géants. `fusion/StarterFusion` : starter fusionné.
- `command/FusionCommands` : `/fusion …`.

## Prochaines petites tâches (pour Gemini)
- Écran de bilan de fin (au lieu du chat), avec les fusions les plus rares de chacun.
- Son et animation plus marqués à la sortie d'une fusion shiny.
- Traduction FR des noms de fusions si Fusionmon ne la fait pas.
