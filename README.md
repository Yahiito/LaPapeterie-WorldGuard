<div align="center">

# 🛡️ La Papeterie - WorldGuard

**Les régions protégées de WorldGuard, réécrites pour Forge et Fabric, et compatibles avec tous les mods : dans une zone, chaque mod installé a ses propres règles. Exemple : les véhicules d'Immersive Vehicles peuvent toujours être détruits, mais ne cassent plus aucun bloc.**

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62B47A)
![Forge](https://img.shields.io/badge/Forge-47.x-E04E14)
![Fabric](https://img.shields.io/badge/Fabric-0.14.21%2B-DBD0B4)
![Java](https://img.shields.io/badge/Java-17-007396)
![Langue](https://img.shields.io/badge/langue-fran%C3%A7ais-1F3E8C)
![WorldEdit](https://img.shields.io/badge/WorldEdit-optionnel-8B3A3A)
![Côté](https://img.shields.io/badge/c%C3%B4t%C3%A9-serveur-555555)

</div>

---

## Sommaire

- [Fonctionnalités](#-fonctionnalités)
- [Installation](#-installation)
- [Prise en main](#-prise-en-main)
- [Règles par mod](#-règles-par-mod)
- [Flags](#-flags)
- [Permissions](#-permissions)
- [Commandes et configuration](#-commandes-et-configuration)
- [Fonctionnement technique](#-fonctionnement-technique)
- [Compiler depuis les sources](#-compiler-depuis-les-sources)
- [La suite La Papeterie](#-la-suite-la-papeterie)
- [Crédits et licence](#-crédits-et-licence)

## ✨ Fonctionnalités

### 🗺️ Régions comme dans WorldGuard
- **Sélection sans aucun mod** : `/rg pos1` puis `/rg pos2` aux deux coins de la zone.
- **Compatible WorldEdit** (optionnel) : s'il est installé, la sélection se fait comme avec le plugin : `//wand`, `//pos1`, `//pos2`, `//expand vert`... Les régions peuvent être des **cuboïdes** ou des **polygones** (`//sel poly`).
- `/rg select` recharge une région dans votre sélection (WorldEdit ou `/rg pos1` / `/rg pos2`) (pour la modifier, la copier, la redéfinir...).
- `/rg define spawn` crée la région ; vous en êtes **propriétaire**. Sans réglage, **seuls les membres peuvent construire** dedans.
- **Propriétaires et membres** : des joueurs, ou des **rôles** de [La Papeterie - EssentialsX](https://github.com/Yahiito/LaPapeterie-EssentialsX) (`r:moderateur`).
- **Priorités** pour les régions imbriquées (un magasin dans une ville...), et une **région globale** `__global__` par dimension.
- **Flags** WorldGuard : `build`, `pvp`, `tnt`, `creeper-explosion`, `mob-spawning`, `fire-spread`, `entry`, `exit`, `greeting`, `farewell`, `chest-access`, `blocked-cmds`... (voir [la liste](#-flags)).
- **Groupes** sur chaque flag, comme WorldGuard : `/rg flag spawn build -g nonmembers deny`.

### 🧩 Compatible avec tous les mods
- Chaque mod installé reçoit des **règles à son nom** : `<modid>:break`, `<modid>:place`, `<modid>:interact`, `<modid>:use`, `<modid>:attack`, `<modid>:entity-interact`, `<modid>:spawn`, `<modid>:grief`, `<modid>:damage`. `*:<action>` vise **tous les mods** d'un coup.
- **Aucun code spécifique à un mod** : le mod retrouve tout seul quel mod casse ou pose un bloc, même quand ce mod ne passe par aucun événement du loader (véhicules, machines, foreuses, explosions...). Voir le [fonctionnement technique](#-fonctionnement-technique).
- `/rg mods` liste les mods installés, et l'autocomplétion de `/rg flag` propose leurs règles.

### 🛠️ Gestion et administration
- `/rg redefine` redimensionne une région, `/rg remove` la supprime (`__global__` : remise à zéro).
- `/rg list` et `/rg info` : liste des régions, détails d'une région ou de celles où vous êtes.
- `/rg tp` téléporte au centre d'une région.
- **Mode contournement** `/rg bypass` pour les administrateurs (actif dès la connexion en option).
- **Permissions** par commande, gérées par les rôles d'EssentialsX ou, sans lui, par le statut d'opérateur (voir [Permissions](#-permissions)).
- **Entrée / sortie** des joueurs vérifiée à intervalle réglable (`greeting`, `farewell`, `entry`, `exit`).
- Régions sauvegardées par dimension dans `regions.json`, rechargeables avec `/rg reload`.

### 🖥️ 100 % serveur
Aucun bloc, objet ni paquet réseau ajouté : les joueurs n'ont rien à installer.

## 📦 Installation

**Forge**
1. Installer **Minecraft Forge 1.20.1** (47.x).
2. Placer `lapapeterie_worldguard-1.1.0.jar` dans le dossier `mods/` **du serveur** (fonctionne aussi en solo).

**Fabric**
1. Installer **Fabric Loader 0.14.21+** pour Minecraft 1.20.1 et **[Fabric API](https://modrinth.com/mod/fabric-api)** (obligatoire).
2. Placer `lapapeterie_worldguard-fabric-1.1.0.jar` dans le dossier `mods/` **du serveur** (fonctionne aussi en solo).

**Dans les deux cas**, optionnel :
- [WorldEdit](https://modrinth.com/plugin/worldedit) 7.2.15+ pour sélectionner les zones avec ses outils (`//wand`, polygones...) ;
- [La Papeterie - EssentialsX](https://github.com/Yahiito/LaPapeterie-EssentialsX) pour gérer les permissions par rôles.

## 🎮 Prise en main

Sans WorldEdit :

```text
/rg pos1                         → coin 1, à vos pieds
/rg pos2                         → coin 2 (coin opposé), à vos pieds
/rg define ville                 → crée la région « ville »
```

Avec WorldEdit, puis comme ci-dessus :

```text
//wand                           → la baguette WorldEdit (hache en bois)
clic gauche sur un bloc          → point 1
clic droit sur un autre bloc     → point 2
//expand vert                    → (optionnel) toute la hauteur du monde
                                   (ou //sel poly puis des clics droits pour un polygone)
/rg define ville                 → crée la région « ville »
/rg addmember ville Bready r:maire
/rg flag ville pvp deny
/rg flag ville greeting &aBienvenue en ville !
/rg info ville
```

> ⚠️ Par défaut, **les opérateurs ne contournent pas les protections**, pour qu'on voie la région fonctionner. Pour construire partout, devenir propriétaire ou membre de la région, ou taper `/rg bypass` (réglable dans la configuration).

## 🚗 Règles par mod

Une règle se pose comme un flag : `/rg flag <région> <modid>:<action> allow|deny`.

| Action | Ce qu'elle contrôle | Par défaut |
|---|---|---|
| `break` | Casser les blocs de ce mod | membres seulement |
| `place` | Poser les blocs de ce mod | membres seulement |
| `interact` | Clic droit sur les blocs de ce mod | membres seulement |
| `use` | Utiliser les objets de ce mod (clic droit) | autorisé |
| `attack` | Frapper / casser les entités de ce mod (véhicules...) | autorisé |
| `entity-interact` | Clic droit ou monter sur les entités de ce mod | autorisé |
| `spawn` | Apparition des entités de ce mod (y compris posées par un joueur) | autorisé |
| `grief` | **Blocs modifiés par le mod lui-même** : entités, machines, véhicules, explosions, fluides | autorisé |
| `damage` | Les entités de ce mod prennent des dégâts d'explosion | autorisé |

### Exemple : Immersive Vehicles (`mts`)

```text
/rg flag ville mts:grief deny
```
Dans la ville, un véhicule qui percute des feuilles ou des vitres, ou qui **explose**, **ne casse plus aucun bloc**, mais il est **quand même détruit**. Les joueurs peuvent toujours conduire, monter dedans et réparer.

D'autres exemples :

```text
/rg flag ville mts:attack -g nonmembers deny   → seuls les habitants peuvent casser les véhicules garés
/rg flag ville mts:spawn -g nonmembers deny    → seuls les habitants peuvent poser des véhicules
/rg flag spawn *:grief deny                    → aucun mod ne modifie de blocs au spawn (machines, foreuses...)
/rg flag mine create:break allow               → tout le monde peut casser les blocs de Create dans la mine
/rg flag spawn deny-spawn mts:*,minecraft:zombie
```

L'ordre de recherche est `<modid>:<action>`, puis `*:<action>`, puis les flags classiques (`block-break`, `build`...). Une règle de mod précise l'emporte donc toujours.

## 🚩 Flags

`/rg flag <région> <flag> [-g <groupe>] [valeur]` : sans valeur, le flag est retiré.
Groupes : `all` (défaut), `members`, `owners`, `nonmembers`, `nonowners`.

| Flag | Type | Rôle |
|---|---|---|
| `build` | allow/deny | Construire en général. Non défini = membres seulement. |
| `block-break` / `block-place` | allow/deny | Casser / poser des blocs. |
| `interact` | allow/deny | Clic droit sur les blocs. |
| `use` | allow/deny | Portes, boutons, leviers, blocs sans inventaire. |
| `chest-access` | allow/deny | Tous les blocs avec inventaire (vanilla et mods). |
| `lighter` | allow/deny | Allumer du feu. |
| `damage-animals` | allow/deny | Frapper les animaux. |
| `vehicle-destroy` | allow/deny | Casser bateaux et wagonnets. |
| `ride` | allow/deny | Monter sur une monture ou un véhicule vanilla. |
| `pvp` | allow/deny | Combat entre joueurs. |
| `mob-damage` | allow/deny | Les monstres blessent les joueurs. |
| `fall-damage` | allow/deny | Dégâts de chute. |
| `invincible` | allow/deny | `allow` = aucun dégât. |
| `mob-spawning` | allow/deny | Apparition naturelle des créatures et cages. |
| `tnt` / `creeper-explosion` / `other-explosion` | allow/deny | Les explosions cassent les blocs. |
| `mob-grief` / `enderman-grief` | allow/deny | Créatures qui modifient les blocs. Sous Fabric : seulement les explosions et les blocs posés ou cassés par un mod. |
| `fire-spread` / `lava-fire` | allow/deny | Propagation du feu. |
| `lava-flow` / `water-flow` | allow/deny | Écoulement des fluides. |
| `leaf-decay` | allow/deny | Disparition des feuilles. |
| `item-drop` / `item-pickup` | allow/deny | Jeter / ramasser des objets. |
| `exp-drops` | allow/deny | Expérience lâchée. |
| `sleep` | allow/deny | Dormir. |
| `enderpearl` / `chorus-fruit-teleport` | allow/deny | Téléportation par perle / chorus. |
| `potion-splash` | allow/deny | Potions jetables. |
| `send-chat` | allow/deny | Parler dans le chat. |
| `entry` / `exit` | allow/deny | Entrer / sortir de la région (un joueur en véhicule est descendu à la frontière). |
| `greeting` / `farewell` | texte | Message à l'entrée / à la sortie (codes couleur `&`). |
| `blocked-cmds` / `allowed-cmds` | liste | Commandes interdites / seules autorisées (`/home,/tpa`). |
| `deny-spawn` | liste | Entités interdites (`minecraft:zombie`, `mts:*`). |

**Comment un flag est décidé** (comme WorldGuard) : on prend les régions de plus haute priorité qui définissent le flag pour votre groupe ; parmi elles, `deny` l'emporte sur `allow`. Si aucune ne le définit, on descend en priorité, puis la région globale `__global__`.

## 🔑 Permissions

Avec **La Papeterie - EssentialsX**, ce sont ses rôles qui décident (`worldguard.*` pour tout donner). Sans lui, les **opérateurs (niveau 2+)** ont tout et les autres joueurs rien.

| Permission | Pour |
|---|---|
| `worldguard.region.define` / `.redefine` / `.remove` | Créer / redimensionner / supprimer |
| `worldguard.region.list` / `.info` / `.select` / `.teleport` | Consulter, sélectionner, se téléporter |
| `worldguard.region.flag` | Poser des flags |
| `worldguard.region.members` | Gérer membres et propriétaires |
| `worldguard.region.priority` · `worldguard.region.reload` | Priorité, rechargement |
| `worldguard.bypass` | Pouvoir utiliser `/rg bypass` |
| `worldguard.region.<action>.own` | La même action, **uniquement sur ses propres régions** (ex. : `worldguard.region.flag.own`, `worldguard.region.members.own`) |

Les commandes sans permission sont invisibles pour le joueur. Avec WorldEdit, les commandes `//` de sélection dépendent des permissions de WorldEdit (`worldedit.wand`, `worldedit.selection.*` : opérateurs par défaut).

## 💬 Commandes et configuration

### Commandes

Alias : `/rg`, `/region`, `/regions`.

| Commande | Description |
|---|---|
| `/rg pos1` · `/rg pos2` | Sélection sans WorldEdit : un coin à vos pieds. |
| `//wand`, `//pos1`, `//sel poly`... | Sélection avec **WorldEdit** (si installé). |
| `/rg define <id>` | Crée une région à partir de la sélection (WorldEdit : cuboïde ou polygone). |
| `/rg redefine <id>` | Redimensionne une région avec la sélection. |
| `/rg remove <id>` | Supprime une région (`__global__` : remise à zéro). |
| `/rg select <id>` | Charge la région dans votre sélection. |
| `/rg list [page]` · `/rg info [id]` | Liste / détails (sans id : les régions où vous êtes). |
| `/rg flag <id> <flag> [-g groupe] [valeur]` | Pose ou retire un flag. |
| `/rg flags` · `/rg mods` | Tous les flags / les mods utilisables dans les règles. |
| `/rg addmember` · `removemember` · `addowner` · `removeowner` `<id> <joueurs ou r:role>` | Gère les membres et propriétaires. |
| `/rg priority <id> <n>` | Priorité (régions imbriquées). |
| `/rg tp <id>` | Téléportation au centre de la région. |
| `/rg bypass` | Active / désactive le contournement des protections. |
| `/rg reload` | Recharge `regions.json`. |

### Configuration

`config/lapapeterie_worldguard/config.toml` (Forge) ou `config/lapapeterie_worldguard/config.json` (Fabric), mêmes options :

| Option | Défaut | Description |
|---|---|---|
| `bypass_par_defaut` | `false` | Les joueurs avec `worldguard.bypass` contournent les protections dès la connexion. |
| `operateurs_toutes_permissions` | `true` | Sans EssentialsX : les opérateurs ont toutes les permissions. |
| `intervalle_deplacement` | `4` | Ticks entre deux vérifications d'entrée / sortie. |
| `attribution_mods` | `true` | Règles `<mod>:grief` pour les blocs modifiés sans joueur. |

Les régions sont dans `<monde>/lapapeterie_worldguard/regions.json` (par dimension). Après une modification à la main : `/rg reload`.

## 🔧 Fonctionnement technique

- **Mod serveur uniquement** : aucun objet, bloc ni paquet réseau ; les clients vanilla ou moddés se connectent sans l'installer.
- **WorldEdit (optionnel)** : sans lui, la sélection vient de `/rg pos1` et `/rg pos2`, et aucune classe WorldEdit n'est chargée. Avec lui, la sélection (cuboïde, polygone) est lue dans la session WorldEdit du joueur, et `/rg select` y renvoie une région. Les modifications faites avec WorldEdit (`//set`...) ne sont pas bloquées par les régions, comme avec le plugin : c'est l'outil des administrateurs.
- **Un seul code pour Forge et Fabric** : régions, commandes, flags, mixins communs et décisions de protection sont dans `common/`. Chaque loader branche seulement ses événements dessus.
- **Événements Forge** (ou **Fabric API**) pour tout ce qui en a : casser, poser, clic droit, attaques, explosions, apparitions, montures, objets, chat, commandes... Sous Fabric, ce qui n'a pas d'événement passe par des mixins (explosions, apparitions, montures, objets jetés ou ramassés, perles, chorus, commandes, piétinement, expérience).
- **Mixins** pour ce qui n'en a pas :
  - `Level.setBlock` et `Level.destroyBlock` sont vérifiés **avant** chaque modification côté serveur. `destroyBlock` est bloqué avant que les objets tombent, donc pas de duplication.
  - **Attribution au mod** : on remonte la pile d'appels jusqu'à la première classe qui appartient à un mod. Sous Forge, chaque mod est un module Java : module → fichier du mod → modid. Sous Fabric : fichier d'où vient la classe → mod qui le déclare. Un véhicule d'Immersive Vehicles qui casse un bloc appelle Minecraft depuis ses propres classes, donc le mod sait que c'est `mts`. À défaut, on prend l'entité en train de « tiquer ».
  - Pendant qu'un joueur clique ou mine, les modifications, même faites par le code d'un mod (marteau 3×3, seau, outil...), sont attribuées **à ce joueur** et suivent ses droits de construction.
  - Un simple changement d'état (porte ouverte, four allumé, culture qui pousse) n'est pas une modification.
  - Feu (`FireBlock.tick`), feuilles (`LeavesBlock.randomTick`) et fluides (`FlowingFluid.canSpreadTo`, y compris les fluides des mods via `<mod>:grief`).
- **Performances** : rien n'est calculé dans une dimension sans région. Les régions sont indexées par tronçon (chunk), et la pile d'appels n'est lue que si le bloc modifié est dans une région protégée.
- Inspiré de [WorldGuard](https://github.com/EngineHub/WorldGuard) (plugin Bukkit) ; code entièrement réécrit pour Forge et Fabric. Voir les [crédits](#-crédits-et-licence).

## 🛠️ Compiler depuis les sources

Prérequis : un JDK 17 ou plus récent (Gradle télécharge automatiquement un JDK 17 si besoin).

```bash
./gradlew build             # Forge  → build/libs/lapapeterie_worldguard-1.1.0.jar
./gradlew -p fabric build   # Fabric → fabric/build/libs/lapapeterie_worldguard-fabric-1.1.0.jar
./gradlew runServer   # lancer un serveur de test
```

## 🧩 La suite La Papeterie

La Papeterie est une suite de mods développée par **Bready**, en collaboration avec **Yahiito**. Les projets restent indépendants : leurs dépendances sont indiquées dans chaque dépôt.

| Mod | Auteur | Description |
|---|---|---|
| [La Papeterie - ArchitectureCraft](https://github.com/Bready214/LaPapeterie-ArchitectureCraft) | Bready | Portage 1.20.1 d'ArchitectureCraft : toits, colonnes, arches, fenêtres, escaliers… |
| [La Papeterie - Casino](https://github.com/Bready214/LaPapeterie-Casino) | Bready | Jetons de casino et caisse de change pour MineVegas Casino. |
| [La Papeterie - CinemaTV](https://github.com/Bready214/LaPapeterie-CinemaTV) | Bready | Écrans de cinéma et télévisions avec un OS intégré et un navigateur web. |
| [La Papeterie - ColonyLife](https://github.com/Bready214/LaPapeterie-ColonyLife) | Bready | Citoyens MineColonies vivants : discussions par IA, mémoire, affinité. |
| [La Papeterie - EarthHudFix](https://github.com/Bready214/LaPapeterie-EarthHudFix) | Bready | Masque les lignes de debug d'Earth Platform quand l'écran F3 est fermé. |
| [La Papeterie - Économie](https://github.com/Yahiito/LaPapeterie-Economie) | Yahiito | Euros, comptes bancaires, cartes bancaires avec code, distributeurs. |
| [La Papeterie - Electricity](https://github.com/Bready214/LaPapeterie-Electricity) | Bready | Électricité réaliste : volts, ampères, câbles, générateurs, batteries et machines. |
| [La Papeterie - EssentialsX](https://github.com/Yahiito/LaPapeterie-EssentialsX) | Yahiito | Commandes essentielles (téléportation, admin, chat, modération) avec rôles et permissions. |
| [La Papeterie - FlenixRoads](https://github.com/Bready214/LaPapeterie-FlenixRoads) | Bready | Portage 1.20.1 de FlenixRoads : routes à hauteur variable, peintures au sol, trottoirs. |
| [La Papeterie - MalisisDoors](https://github.com/Bready214/LaPapeterie-MalisisDoors) | Bready | Portage 1.20.1 de MalisisDoors : portes animées et coulissantes, rideaux, digicode… |
| [La Papeterie - MinePhone](https://github.com/Bready214/LaPapeterie-MinePhone) | Bready | Téléphones fonctionnels : carte SIM, appels, messages, photos, store d'applications, MineChats. |
| [La Papeterie - MTR](https://github.com/Yahiito/LaPapeterie-MTR) | Yahiito | Addon Minecraft Transit Railway : rails tout droit et rapides, styles de voie, rames, écrans et annonces de gare. |
| [La Papeterie - NoCraft](https://github.com/Yahiito/LaPapeterie-NoCraft) | Yahiito | Désactivation des recettes de craft en jeu, par recette ou par mod. |
| [La Papeterie - PersoManager](https://github.com/Bready214/LaPapeterie-PersoManager) | Bready | Création et personnalisation du personnage (taille, carrure, tête, couleur, nom RP). |
| [La Papeterie - Qualité](https://github.com/Yahiito/LaPapeterie-Qualite) | Yahiito | Un seul écran pour choisir la qualité des textures de chaque mod, de 16x16 à 512x512. |
| [La Papeterie - Temps](https://github.com/Yahiito/LaPapeterie-Temps) | Yahiito | Durée des journées réglable, soleil qui se couche plus tard l'été, calendrier du monde commun aux mods. |
| [La Papeterie - Véhicules](https://github.com/Yahiito/LaPapeterie-Vehicules) | Yahiito | Addon Immersive Vehicles : stations-service, radars, avis de contravention, cartes grises. |
| [La Papeterie - WorldGuard](https://github.com/Yahiito/LaPapeterie-WorldGuard) | Yahiito | Régions protégées avec flags, membres et règles pour chaque mod installé. |

## 📄 Crédits et licence

Ce mod est une adaptation pour Forge et Fabric du célèbre plugin **[WorldGuard](https://enginehub.org/worldguard)** (Bukkit / Spigot / Paper).
Le principe des régions, des flags, des groupes et des priorités, ainsi que les noms des commandes, viennent de leur travail :

- **[EngineHub](https://enginehub.org) et les [contributeurs de WorldGuard](https://github.com/EngineHub/WorldGuard/graphs/contributors)** (licence GPL-3.0) ;
- ainsi que **[WorldEdit](https://enginehub.org/worldedit)**, utilisé (s'il est installé) pour les sélections.

Merci à eux ! 💛

*La Papeterie - WorldGuard n'est ni affilié à EngineHub ni soutenu par EngineHub. Le code a été entièrement réécrit pour Forge et Fabric, sans réutiliser celui du plugin. Pour un problème avec ce mod, ouvrez une issue [ici](https://github.com/Yahiito/LaPapeterie-WorldGuard/issues), pas chez EngineHub.*

### Licence

© Yahiito — Tous droits réservés (code de ce mod). WorldGuard appartient à ses auteurs respectifs.
