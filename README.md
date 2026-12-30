<p align="center">
  <img src="docs/logo.png" width="256" alt="Logo de Cobblemon Fusion">
</p>

# Cobblemon Fusion

Mod Fabric 1.21.1 pour une vidéo : **chaque bloc cassé peut faire sortir une fusion Pokémon** (ou un objet). Course en 1 contre 1 ou 2 contre 2, mini-duel à mi-partie, boss fusion géants, combat final dans le stade.

Requis : Cobblemon 1.8.4, [Project Fusion](https://www.curseforge.com/minecraft/mc-mods/cobblemon-project-fusion) 2.5.0, Fabric API. Facultatif : Mega Showdown.

- `/fusion menu` : réglages et lancement · `/fusion equipe <joueur> rouge|bleu` · `/fusion arena`
- En jeu : l'heure, les têtes et les fusions de chacun en bas à droite (touche **H** pour tout cacher), carte « tête + corps = fusion » en 3D à chaque fusion, **Fusiodex** des blocs découverts (touche **J**), effets spéciaux pour les shiny et les légendaires
- Tests rapides : `/fusion debug table|fusion|boss|duel|pantheon|seed <graine>`
- Images des Pokémon en pixel art : pack de textures privé `pokemon-pixel-art.zip`, à activer chez chaque joueur (non redistribuable, donc pas dans ce dépôt). Sans lui, les modèles 3D de Cobblemon sont affichés.

Docs : `docs/conception.md`, `docs/decisions.md`, `docs/tests.md`, `AGENTS.md`.

## Add-on « Bouton S'abonner » (`bouton-abonner/`)

Petit jar à part, qui ne demande que Cobblemon et Project Fusion (à partir de la 0.2.0) : deux Pokémon-boutons à fusionner pour l'appel à l'action d'une vidéo.

- `/pokegive abonnetoi lvl=50` (rouge, « S'ABONNER ») ou `/pokegive suismoi lvl=50` (rose, « SUIVRE »), puis fusion dans le Fusionneur (Fuser) comme n'importe quel Pokémon.
- Bouton en **corps** : le bouton prend les oreilles, les pattes et la queue du Pokémon. Bouton en **tête** : il remplace la tête, et le corps vire au rouge.
- Clic droit à main vide : il s'enfonce et passe à « ABONNÉ » / « SUIVI ». Nouveau clic : remis à zéro.
- Il n'apparaît jamais seul dans la nature ni dans les tirages au hasard (`implemented: false`).
- Modèle et textures sont fabriqués par `bouton-abonner/tools/bouton.py`.

## Logo

Pikachu et Ectoplasma soudés par un éclair, photographiés dans le jeu avec le Studio photo de [BrollStudio](https://github.com/Yann-Ey/BrollStudio). Leurs modèles viennent de [Cobblemon](https://modrinth.com/mod/cobblemon), sous licence [CC BY-NC 3.0](https://creativecommons.org/licenses/by-nc/3.0/deed.fr) : pas d'usage commercial du logo.
