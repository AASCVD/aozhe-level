# Aozhe Level / 奥者等级（自然等级）

A Minecraft **26.3 Fabric** RPG, elemental magic, nature adventure and guild mod.  
Author: **Zero-Day** · License: **MIT**

> 当前版本：`0.4.36`（本地开发版，尚未同步到平台或 GitHub）

## Features

- **Level & attributes** — Level/EXP curve, free attribute points (health, strength, move speed, mana, spell damage), mob levels scaling with distance from world origin, mining/kill/PvP experience.
- **Wands & spells** — 22 wands and 25 spells with quality tiers, skill books, spell slots, Altar, Focus Table (wand upgrade) and Arcanum Table (spell upgrade). Includes Extreme Ice Wand, Falling Ice, Holy Cannon, Holy Blessing, Nature Burst and Arcane Flight.
- **Fine · Arcane Flight** — No chant, no upfront mana cost, no cooldown. Toggle flight on cast; flying drains 20 mana/s, +20/s after 5 minutes, +20/s after 10 minutes and an extra 2% of maximum mana per second after 15 minutes. Landing or not flying drains nothing; casting again turns it off; flight ends automatically when mana is insufficient or on death. Cannot be upgraded; automatically learned at Aozhe level 15 and never carried by monsters.
- **Arcane Wand Repairer** — A placeable arcane station block with a built-in light level. Right-click the placed block to open its repair UI, insert a wand and Aether Stones (秘石); each Aether Stone restores 50 durability, and one click automatically uses exactly the stones needed for as much repair as the inserted stack allows. Full-durability wands consume nothing; closing the UI returns both station slots to the player. Crafted shapelessly from Iron Ingot + Aether Stone ×2 + Fracture Stone.
- **Element system** — 15 built-in elements (Nature, Ice, Fire, Water, Shadow, Light, Poison, Corruption, Death, Hell, Heaven, Lightning, Metal, Earth, Wind) with resistances and a complete opposition chart: counters deal x1.5, countered elements deal x0.75, neutral x1.0. The in-game Aozhe Guide includes a live element chart page.
- **Nature Spirit** — Neutral 3D emerald orb mob (60 HP; Nature +90%, Ice -30%, Fire/Hell -80%). Retaliates with a homing green orb on a 2s cooldown. Rarely spawns in non-cold Overworld biomes and has a spawn egg. Drops Nature Core, Nature Staff, Green Radiance armor pieces and Nature Sword.
- **Nature gear & spells** — Nature Core (required to upgrade Nature spells), Nature Staff (all qualities: Nature's Blessing, +20% base Nature power, Fire/Hell spell damage -50%, pre-installed Nature Burst), Nature Sword (870 durability, 6 Nature damage per hit, 0.05% chance to heal 10% max HP), Green Radiance four-piece armor set (4 armor total; 940/1200/955/850 durability; boosts Nature's Blessing by 5/6/2/2 points; full set gives Nature's Power +10%).
- **Guilds** — 40x40 territory with shield and core, anti-cheat entry blocking, member buffs, block protection, member management, Guild Heart expansion. All members can open the **Core Template** (Leave Guild / Get `<Guild Name>` Guild Medal); the guild leader receives a medal on creation. The `<Guild Name>` Guild Medal (guild members only) opens a UI to teleport beside the guild core for 120 mana and to send / accept / deny guild-member teleport requests (cross-dimension supported).
- **Loot & guide** — Enhanced mobs, custom drops, vanilla chest loot, and the in-game Aozhe Guide book (auto-granted to new players; craftable from Book + Aether Stone).
- **Chinese & English** localization.
- **Open API** — Register custom spells, skills, elements, element counters and resistances, trap providers, custom spell icons, and hook third-party spell damage into guild shields. See [API.md](API.md).

## Requirements

| Component | Version |
|---|---|
| Minecraft: Java Edition | 26.3 |
| Fabric Loader | >= 0.20.1 |
| Fabric API | required |
| Java | 25 |

## Installation

1. Install Fabric Loader for Minecraft 26.3 (Java 25).
2. Place Fabric API and the Aozhe Level jar into the instance `mods/` folder.
3. Launch the game. Client and server are both supported.

Release jars contain the fully processed mod; do not unpack or modify them.

## Building from source

Prerequisites: JDK 25 (`JAVA_HOME` pointing to it). The Gradle wrapper is included; network access is needed only for the first Gradle/Loom dependency download.

Windows:

```bat
set JAVA_HOME=C:\path\to\jdk-25
build.cmd build
```

Linux / macOS:

```bash
export JAVA_HOME=/path/to/jdk-25
./gradlew build
```

Output: `build/libs/aozhe-0.4.36.jar`.

Development server/client:

```bat
build.cmd runServer
build.cmd runClient
```

Runtime configuration is generated under `run/config/aozhe/`.

## Project layout

| Path | Purpose |
|---|---|
| `src/main/java/com/zeroday/aozhe/` | Mod source; `api/` is the public developer API |
| `src/main/resources/` | `fabric.mod.json`, mixins, lang, textures, models, recipes, loot tables, worldgen |
| `API.md` | Public API guide for mod developers |
| `LICENSE` | MIT license |

## Developer API

Start from `com.zeroday.aozhe.api.AozheApi`, `AozheSpell`, `AozheElement`, `GuildApi` and the client icon API in `api.client.AozheClientApi`. Full signatures, examples and guild shield guarantees are documented in [API.md](API.md).

## License

MIT — see [LICENSE](LICENSE).
