# Skyblock Island Setup

## Summary

Choose a starter biome and island name, auto-claim with FTB, and edit existing islands’ biomes in-game.

## Project settings

| Field | Selection |
| --- | --- |
| Game | Minecraft |
| Class | Mods |
| Primary category | Addons > Skyblock |
| Additional categories | Utility & QoL, Server Utility |
| License | All Rights Reserved |
| Distribution | CurseForge (third-party API distribution disabled) |
| File display name | Skyblock Island Setup 0.5.0 with the loader and game version |
| Release type | Release for NeoForge 1.21.1 and Beta for the new ports |
| Mod loaders | Forge and NeoForge |
| Environment | Client and Server |
| Required dependencies | Skyblock Builder, LibX |
| Optional dependencies | FTB Teams, FTB Chunks |

## Description

**Skyblock Island Setup** adds an island creation screen and an in-game biome editor for [Skyblock Builder](https://www.curseforge.com/minecraft/mc-mods/skyblock-builder) by MelanX.

### Create your island

- Run `/skyblock create` to open the setup screen.
- Pick a starter biome or select **Natural** to keep the generated biomes. The selected biome covers the full height of the **9 × 9 chunks** around the island’s starter chunk.
- Enter a name, click the die for an editable suggestion, or leave the name blank for a random one.
- On the builds with FTB integration, install [FTB Teams](https://www.curseforge.com/minecraft/mc-mods/ftb-teams-forge) and [FTB Chunks](https://www.curseforge.com/minecraft/mc-mods/ftb-chunks-forge) to create a matching FTB team and claim its 81 starter chunks. The option uses the server’s FTB permissions and claim quota.

### Change an existing island’s biome

Operators at level 2 or above can run `/skyblock admin biome`. Search by island or member name, choose a biome registered on the server, and apply it to the starter area. Connected players receive the update live, and operators can also edit islands whose members are offline.

### Installation

Install the file for your game and loader on both the client and server, plus the listed version of Skyblock Builder and the matching [LibX](https://www.curseforge.com/minecraft/mc-mods/libx).

| Minecraft | Loader | Java | Skyblock Builder | FTB auto-claim |
| --- | --- | --- | --- | --- |
| 1.16.4 | Forge | 8u312 | 1.16.4-1.6.15 | Unavailable |
| 1.16.5 | Forge | 8 | 1.16.4-1.6.15 | Optional |
| 1.17.1 | Forge | 16 | [1.17.1-2.0.34](https://modrinth.com/mod/skyblock-builder/version/7Uc1DFMl) | Unavailable |
| 1.18.1 | Forge | 17 | 1.18.1-3.2.9 | Optional |
| 1.18.2 | Forge | 17 | 1.18.2-3.3.33 | Optional |
| 1.19 | Forge | 17 | 1.19-4.0.19 | Optional |
| 1.19.1 | Forge | 17 | 1.19.1-4.1.2 | Unavailable |
| 1.19.2 | Forge | 17 | 1.19.2-4.2.24 | Optional |
| 1.20.1 | Forge | 17 | 1.20.1-5.1.34 | Optional |
| 1.20.1 | NeoForge | 17 | 1.20.1-5.1.26 | Optional |
| 1.21.1 | NeoForge | 21 | 1.21.1-21.1.39 | Optional |
| 26.1.2 | NeoForge | 25 | 26.1.2-26.1.5 | Optional |

For Forge 1.17.1, install Skyblock Builder from the link in the table and use LibX 1.17.1-2.1.25. For NeoForge 1.20.1, install FTB Library 2001.2.11 if you use FTB auto-claim.

On older editions of Skyblock Builder, enable the option allowing players to create their own team if it is disabled by default.

Pack authors can customize the starter options using `starterBiomes` in the add-on’s server configuration. Build instructions for every target are available in the [GitHub repository](https://github.com/julianout/skyblock-island-setup).

## Changelog

- Ported the setup and admin screens to Forge and NeoForge builds of Skyblock Builder from Minecraft 1.16.4 through 26.1.2.
- Added separate JARs for each supported game and loader combination and one Gradle command to build all of them.
- Preserved the English and French interfaces and the 9 × 9 starter area on the older versions.
