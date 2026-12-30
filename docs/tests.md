# Cahier de tests — Cobblemon Fusion

Règle : un test est **OK** seulement avec une preuve (capture d'écran ou ligne de log). Sinon il est **KO** ou **NON TESTÉ**.
Profil : Fabric 1.21.1, Cobblemon 1.8.4, Project Fusion 2.5.0, Mega Showdown (facultatif), ce mod. Monde normal neuf.

## Série A — Partie
- A1. `/fusion menu` ouvre le menu ; « Lancer la partie » démarre le chrono (l'heure en bas à droite ; barre violette seulement sans le mod) et propose le starter.
- A2. Le starter choisi est une fusion (nom mélangé, modèle mélangé).
- A3. Casser de la pierre ~20 fois : des fusions sortent, toujours la **même** pour la pierre ; `/fusion debug table` en visant la pierre l'annonce.
- A4. Les blocs donnent aussi leur drop normal + parfois un objet bonus.
- A5. Une fusion sauvage se combat et se capture normalement.

## Série B — Rebondissements
- B1. `/fusion debug boss` : fusion géante de deux légendaires, entrée en scène plein écran, puis barre de vie en haut ; les joueurs loin du boss ont une notification.
- B2. Battre le boss → objet de récompense. Capturer le boss → très difficile ; une fois capturé : taille normale, IV 31.
- B3. `/fusion debug duel` (2 joueurs) : enseigne, écran de duel, combat au niveau 30, chrono en pause ; le perdant perd un Pokémon, absorbé par le Pokémon de tête du gagnant (message violet).

## Série C — Fin
- C1. Fin du chrono (ou `/fusion arena`) : décompte, stade recollé au-dessus de 0,0, téléportation face à face, niveau 50.
- C2. 1v1 : combat final automatique. 2v2 (`/fusion equipe <joueur> rouge|bleu`) : combat 2 contre 2.
- C3. Panthéon du gagnant (`/fusion debug pantheon` pour le voir seul). Bilan de fin affiché dans le chat.

## Série F — Tournage des TikToks
- F1. `/fusion tiktok 1` pose un Fuser devant le joueur (ou prend le plus proche), enlève l'herbe devant.
- F2. Touche N : la paire apparaît dans les cuves ; N : l'animation, puis la fusion sort face au joueur ; N : paire suivante. Accroupi + N refait la fusion.
- F3. La quatrième fusion porte le bouton s'abonner et le clic droit main vide marche.

## Série D — Robustesse
- D1. Aucune exception venant de `cobblemonfusion` ou `projectfusion` dans `latest.log`.
- D2. Hors partie, casser des blocs ne fait rien de spécial.
