# Skyblock Island Setup

Addon pour Minecraft 1.21.1, NeoForge 21.1.268 et Skyblock Builder 21.1.39. Dépose le JAR dans le dossier `mods` du client et, en multijoueur, dans celui du serveur. Skyblock Builder et LibX restent nécessaires.

1. Tape `/skyblock create` pour ouvrir l’écran de création.
2. Sélectionne un biome ou **Naturel** pour garder les biomes générés par Skyblock Builder.
3. Renseigne un nom, utilise le dé pour obtenir une proposition modifiable ou laisse le champ vide pour en générer un.
4. Si FTB Teams et FTB Chunks sont installés, tu peux cocher **Claim FTB (81 chunks)**. L’addon crée une équipe FTB au nom exact de l’île et lui attribue la zone de départ selon les permissions et le quota FTB. Si tu fais déjà partie d’une équipe FTB, la case est désactivée.
5. Clique sur **Créer l’île**.

Le biome choisi s’applique sur toute la hauteur des 81 chunks autour du chunk d’origine de l’île. Un message confirme la fin de la préparation. Les parcelles trop rapprochées pour accueillir la zone conservent leur biome naturel. La commande directe `/skyblock create <nom>` reste disponible pour la création classique.

Sur NeoForge 21.1.268, la liste `starterBiomes` dans `config/skyblock_island_setup-server.toml` permet de choisir les biomes proposés. Tu peux y mettre des identifiants de biomes ajoutés par d’autres mods, si le monde les charge.

## Modifier le biome d’une île existante

En jeu, `/skyblock admin biome` ouvre le menu pour les opérateurs de niveau 2 ou supérieur. Recherche l’île par son nom ou par un joueur de son équipe, sélectionne un biome du registre du monde et clique sur **Appliquer le biome**.

Le changement touche les 81 chunks autour du chunk d’origine de l’île, à toute hauteur. Il s’applique aussi aux îles dont les joueurs sont hors ligne. Le serveur confirme l’application dans le chat.

## Compiler

Utilise Java 21 et lance `gradlew.bat build` sur Windows ou `./gradlew build` ailleurs. Le JAR se trouve dans `build/libs`.

Lance `gradlew.bat runClient` pour ouvrir le client de développement avec Skyblock Builder, LibX et Sky GUIs. La propriété `-PdevWorld=Skyblock-Dev` ouvre directement la sauvegarde de test si elle se trouve dans `run/client/saves`.

Lance `gradlew.bat runClient -PwithFtb` pour tester le claim automatique avec les versions FTB de Spatial Ascension. Cette configuration utilise `run/ftb-client`.
