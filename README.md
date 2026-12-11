# Skyblock Island Setup

Addon pour Skyblock Builder. Choisis le JAR qui correspond à la version et au loader de ton jeu, puis dépose-le dans le dossier `mods` du client et, en multijoueur, dans celui du serveur. Installe aussi la version indiquée de Skyblock Builder et la version de LibX adaptée à ton jeu.

| Minecraft | Loader | Java | Skyblock Builder | Claim FTB |
| --- | --- | --- | --- | --- |
| 1.16.4 | Forge 35 | 8 | 1.16.4-1.6.15 | — |
| 1.16.5 | Forge 36.2 | 8 | 1.16.4-1.6.15 | Oui |
| 1.17.1 | Forge 37 | 16 | [1.17.1-2.0.34](https://modrinth.com/mod/skyblock-builder/version/7Uc1DFMl) | — |
| 1.18.1 | Forge 39 | 17 | 1.18.1-3.2.9 | Oui |
| 1.18.2 | Forge 40 | 17 | 1.18.2-3.3.33 | Oui |
| 1.19 | Forge 41 | 17 | 1.19-4.0.19 | Oui |
| 1.19.1 | Forge 42 | 17 | 1.19.1-4.1.2 | — |
| 1.19.2 | Forge 43 | 17 | 1.19.2-4.2.24 | Oui |
| 1.20.1 | Forge 47 | 17 | 1.20.1-5.1.34 | Oui |
| 1.20.1 | NeoForge 47.1 | 17 | 1.20.1-5.1.26 | Oui |
| 1.21.1 | NeoForge 21.1 | 21 | 1.21.1-21.1.39 | Oui |
| 26.1.2 | NeoForge 26.1.2 | 25 | 26.1.2-26.1.5 | Oui |

Sur 1.16.4, Forge 35 fonctionne avec Java 8u312. Pour 1.17.1, installe manuellement la version de Skyblock Builder liée dans le tableau et LibX 1.17.1-2.1.25. Sur NeoForge 1.20.1, utilise FTB Library 2001.2.11 si tu actives le claim.

1. Tape `/skyblock create` pour ouvrir l’écran de création.
2. Sélectionne un biome ou **Naturel** pour garder les biomes générés par Skyblock Builder.
3. Renseigne un nom, utilise le dé pour obtenir une proposition modifiable ou laisse le champ vide pour en générer un.
4. Sur les versions compatibles avec le claim, installe FTB Teams et FTB Chunks pour cocher **Claim FTB (81 chunks)**. L’addon crée une équipe FTB au nom exact de l’île et lui attribue la zone de départ selon les permissions et le quota FTB. La case est désactivée si tu fais déjà partie d’une équipe FTB ou s’il te reste moins de 81 claims. Le serveur vérifie à nouveau le quota à la validation, avant de créer l’île. Il demande 81 claims libres car l’emplacement exact est encore inconnu à ce stade.
5. Clique sur **Créer l’île**.

Le biome choisi s’applique sur toute la hauteur des 81 chunks autour du chunk d’origine de l’île. Un message confirme la fin de la préparation. Si les chunks ne se chargent pas en 1 200 ticks (environ une minute à 20 TPS), le serveur annule le changement de biome et passe à la demande suivante. Un administrateur peut réessayer avec `/skyblock admin biome`. Les parcelles trop rapprochées pour accueillir la zone conservent leur biome naturel. La commande directe `/skyblock create <nom>` reste disponible pour la création classique.

Le menu de création respecte les permissions de Skyblock Builder. Pour les anciennes éditions où `createOwnTeam` est désactivé par défaut, active cette option dans la configuration de Skyblock Builder si les joueurs doivent créer leurs îles.

## Personnaliser les biomes et les icônes

Lance un monde une fois pour générer `skyblock_island_setup-server.toml`. Sur Forge, le fichier est dans le dossier `serverconfig` du monde. Sur NeoForge récent, il peut se trouver dans `config`. Modifie le fichier côté serveur en multijoueur, puis redémarre le monde ou le serveur. Le loader transmet la configuration aux clients à la connexion.

```toml
starterBiomes = ["minecraft:plains", "minecraft:badlands", "monmod:ma_foret"]
adminBiomes = []
biomeAppearance = [
    "natural | minecraft:compass | Terrain naturel | Garde le biome d’origine de l’île.",
    "minecraft:badlands | minecraft:red_sand | Terres rouges | Un plateau sec aux tons rouges.",
    "monmod:ma_foret | monmod:ma_pousse | Forêt enchantée | Une forêt avec les arbres de ton mod."
]
```

- `starterBiomes` fixe les biomes du menu de création dans l’ordre indiqué. Avec `[]`, seul **Naturel** est proposé.
- `adminBiomes` limite les choix du menu admin si tu renseignes des biomes. La valeur `[]` propose tous les biomes enregistrés dans le monde.
- `biomeAppearance` personnalise l’icône, le nom et la description dans les deux menus. Tu peux utiliser l’identifiant d’un objet vanilla ou moddé. Un champ vide conserve la valeur par défaut. Pour un texte traduit par ton pack de ressources, utilise `@ma_cle.de.traduction` comme nom ou description. Dans le menu de création, survole une description tronquée pour lire la suite.

Remplace les exemples `monmod:…` par les identifiants du pack. Les biomes absents du registre sont ignorés. Une icône introuvable utilise l’icône par défaut du biome. Les anciennes listes `starterBiomes` restent compatibles.

## Modifier le biome d’une île existante

En jeu, `/skyblock admin biome` ouvre le menu pour les opérateurs de niveau 2 ou supérieur. Recherche l’île par son nom ou par un joueur de son équipe, sélectionne un biome autorisé par `adminBiomes` et clique sur **Appliquer le biome**.

Le changement touche les 81 chunks autour du chunk d’origine de l’île, à toute hauteur. Il s’applique aussi aux îles dont les joueurs sont hors ligne. Le serveur confirme l’application dans le chat.

## Compiler

Installe un JDK 21 ou 25 pour lancer le Gradle Wrapper. Depuis la racine du dépôt, lance `gradlew.bat releaseJars` sur Windows ou `./gradlew releaseJars` ailleurs. Gradle résout les JDK nécessaires aux cibles et place les JAR à distribuer dans `build/release`. Le nom de chaque JAR indique sa version de Minecraft et son loader.

Compile une seule cible avec `gradlew.bat :forge-1.20.1:build` en remplaçant `forge-1.20.1` par le nom d’un dossier dans `versions`. Pour Forge 1.16.4 et 1.16.5, utilise `legacy-forge\gradlew.bat -p legacy-forge :forge-1.16.5:build` sous Windows ou `./legacy-forge/gradlew -p legacy-forge :forge-1.16.5:build` ailleurs. Chaque dossier déclare ses dépendances et sa version de Java dans `target.properties`. Les textes et les métadonnées des mods sont communs. Forge et NeoForge 1.20.1 partagent les mêmes sources, tout comme les deux cibles Forge 1.16.x pour la création et les biomes.

Si le téléchargement automatique d’un JDK échoue, indique les installations locales avec `-Porg.gradle.java.installations.paths=<chemins-séparés-par-des-virgules>`. La commande `releaseJars` transmet ces chemins au build Forge 1.16.x.

Lance `gradlew.bat :neoforge-1.21.1:runClient` pour ouvrir le client de développement avec Skyblock Builder et LibX. Ajoute `-PwithFtb` pour inclure FTB Teams et FTB Chunks. Chaque cible de développement a son dossier de jeu sous `versions`, sauf NeoForge 1.21.1 qui utilise le dossier `run` à la racine pour conserver les sauvegardes de développement existantes. Sur NeoForge moderne, `-PdevWorld=Skyblock-Dev` ouvre directement une sauvegarde de test existante.
