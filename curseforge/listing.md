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
| File display name | Skyblock Island Setup 0.4.0 |
| Release type | Release |
| Game version | 1.21.1 |
| Mod loader | NeoForge |
| Java | 21 |
| Environment | Client and Server |
| Required dependencies | Skyblock Builder, LibX |
| Optional dependencies | FTB Teams, FTB Chunks |

## Description

**Skyblock Island Setup** adds an island creation screen and an in-game biome editor for [Skyblock Builder](https://www.curseforge.com/minecraft/mc-mods/skyblock-builder) by MelanX.

### Create your island

- Run `/skyblock create` to open the setup screen.
- Pick a starter biome or select **Natural** to keep the generated biomes. The selected biome covers the full height of the **9 × 9 chunks** around the island’s starter chunk.
- Enter a name, click the die for an editable suggestion, or leave the name blank for a random one.
- With both [FTB Teams](https://www.curseforge.com/minecraft/mc-mods/ftb-teams-forge) and [FTB Chunks](https://www.curseforge.com/minecraft/mc-mods/ftb-chunks-forge) installed, you can optionally create an FTB team named after the island and claim its 81 starter chunks. The option uses the server’s FTB permissions and claim quota.

### Change an existing island’s biome

Operators at level 2 or above can run `/skyblock admin biome`. Search by island or member name, choose a biome registered on the server, and apply it to the starter area. Connected players receive the update live, and operators can also edit islands whose members are offline.

### Installation

Use **Minecraft 1.21.1**, **NeoForge 21.1.268 or newer in the 21.1 series**, **Java 21**, and **Skyblock Builder 21.1.39** with [LibX](https://www.curseforge.com/minecraft/mc-mods/libx). Install the matching add-on version on the client and on your multiplayer server.

Pack authors can customize the starter options with `starterBiomes` in `config/skyblock_island_setup-server.toml`.

## Changelog

- Added a graphical island setup with biome selection, an optional name, and a random-name button.
- Added optional FTB team creation and claims for the 81 starter chunks.
- Added `/skyblock admin biome` for live biome changes on existing islands.
- Added English and French interface translations.
