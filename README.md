# Luminancy Deco

Version 0.2.1 includes 204 decorative blocks and 600 recipes. All blocks are obtainable through the 336 crafting recipes. The 264 stonecutting recipes are optional shortcuts.

Luminite is plum purple. Alabastite is warm ivory. Each stone has natural and polished surfaces, with plain, gilded and patinated versions of each.

## Requirements

| Component | Version |
| --- | --- |
| Minecraft Java Edition | 1.20.1 |
| Forge | 47.4.10 |
| Java | 17 |
| Luminancy | 0.12.4 or later for this Minecraft and Forge version |

Install Luminancy and Luminancy Deco separately on the client and server. Automatons is optional.

## Crafting

Use a 3×3 crafting table for the two base recipes. Luminancy supplies Lumite Dust and Oxidized Copper Ingots.

| Outer eight slots | Center | Result |
| --- | --- | --- |
| Stone | Lumite Dust | 8 Luminite Blocks |
| Calcite | Lumite Dust | 8 Alabastite Blocks |
| 8 identical pieces without metal | Gold Ingot | 8 gilded pieces of the same type |
| 8 identical pieces without metal | Oxidized Copper Ingot | 8 patinated pieces of the same type |

Polish four matching natural Blocks in a 2×2 square for four polished Blocks. Polish the full Blocks before shaping them. You can apply metal before or after polishing. All 17 forms accept metal. The finish is permanent.

### Shaping

Match the material, polish and metal on every ingredient. These seven patterns fit anywhere in the personal 2×2 grid or the crafting table. Use ordinary stone Slabs for Trim and Square Tiles. Brick Slabs and Small Brick Slabs won't work.

| Ingredients | Pattern | Result |
| --- | --- | --- |
| 2 Blocks | Side by side | 2 Bricks |
| 2 Bricks | Side by side | 2 Small Bricks |
| 2 Blocks | Stacked vertically | 2 Pillars |
| 1 Pillar and 1 Block | Pillar above Block | 2 Pillar Bases |
| 1 Block and 1 Pillar | Block above Pillar | 2 Pillar Capitals |
| 2 Slabs | Side by side | 2 Trim |
| 4 Slabs | Filled 2×2 square | 2 Square Tiles |

Use the crafting table for the following patterns. The result keeps the input's masonry type and finish.

| Material in the crafting table | Pattern | Result |
| --- | --- | --- |
| 3 matching Blocks, Bricks or Small Bricks | One row | 6 slabs |
| 6 matching pieces of the same full form | One, two and three per row, either direction | 4 stairs |
| 6 matching pieces of the same full form | Two full rows | 6 walls |

## Optional stonecutting and placement

Cut a full Block into any of the 16 other forms of the same style. Each cut yields one piece, except for slabs and trim, which yield two. Full Bricks and Small Bricks also cut into their own slabs, stairs and walls.

Stack a Pillar Base, any number of Pillars and a Pillar Capital vertically. Square Tiles are full blocks with four squares per face.

Place Trim on a sturdy vertical face. Click at or above the midpoint for the upper molding, or below it for the lower molding. Removing the support drops the trim. Use a pickaxe to recover the blocks.

## Build

Use the Gradle wrappers in both projects. From this repository in PowerShell, with Luminancy checked out at `../Luminancy`, run

```powershell
..\Luminancy\gradlew.bat -p ..\Luminancy publishToMavenLocal
.\gradlew.bat clean build
.\gradlew.bat runGameTestServer
```

If ForgeGradle reports a certificate validation error on Windows, retry the Gradle command with `"-Djavax.net.ssl.trustStoreType=Windows-ROOT" "-Djavax.net.ssl.trustStore=NONE"` to use the Windows certificate store for that run.

The build uses the Luminancy version from the adjacent checkout when its Minecraft and Forge versions match. Otherwise it uses `luminancy_version` from `gradle.properties`. The selected version must be available in local Maven as `dev.luminancy:luminancy`.

The build validates the JAR in `build/libs/`, including recipe unlocks and crafting paths from the five starting ingredients to all 204 blocks. The GameTest server checks both crafting grids and the stonecutter after a data reload, dependencies, creative entries, placement, wall and stair connections, drops and waterlogging. Tests and their empty structure stay out of the JAR. Use `-PgameTestDirectory=run/withAutomatons` to run with additional development mods installed in that directory.

## Project layout

- Mod ID and resource namespace — `luminancy_deco`
- Java entry point — `src/main/java/dev/luminancy/deco/LuminancyDeco.java`
- Forge metadata — `src/main/resources/META-INF/mods.toml`
- Catalog and shape dimensions — `src/shared/java/dev/luminancy/deco/Architecture.java`
- Model, texture and data generators and JAR audit — `src/generator/java/dev/luminancy/deco/`
- Generated resources — `build/generated/architecture/`. Edit the generator and rerun `generateArchitecture` to change them.
