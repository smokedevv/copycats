# Port Log: Loom Version Experiments

## Context
- Create Fabric fork built with Fabric Loom 1.17.21
- Flywheel Fabric 1.0.6-44 built with Loom 1.7.412
- Ponder Fabric 1.0.69 built with Loom 1.10.5
- Highest Loom version among deps: 1.17.21
- Copycats currently uses Architectury Loom 1.10.455 (equivalent to Fabric Loom ~1.10)

## Experiment 1: Architectury Loom 1.17.493 + Architectury Plugin 3.5.170 + Gradle 8.14
- What changed: build.gradle architectury-loom plugin version, architectury-plugin version
- Result: FAILED
- Error: `'org.gradle.api.artifacts.Configuration org.gradle.api.artifacts.Configuration.extendsFrom(org.gradle.api.provider.Provider[])'` - Gradle API incompatibility, Loom 1.17.x requires newer Gradle

## Experiment 2: Architectury Loom 1.14.476 + Architectury Plugin 3.5.170 + Gradle 8.14
- What changed: build.gradle architectury-loom plugin version to 1.14.476
- Result: FAILED
- Error: `Failed to setup Minecraft, java.lang.NullPointerException: Cannot get MojangMappedMinecraftProvider before it has been setup` - Configuration issue with common module

## Experiment 3: Architectury Loom 1.11.458 + Architectury Plugin 3.5.170 + Gradle 8.14
- What changed: build.gradle architectury-loom plugin version to 1.11.458
- Result: FAILED
- Error: `'boolean net.fabricmc.loom.LoomGradleExtension.disableObfuscation()'` - API incompatibility in common module

---

# Port Log: NeoForge → Fabric 1.21.1

## Phase 3 — Compilation / model layer

### A. Sodium crash: copycat model rewritten on public APIs

- Symptom: a world with copycats crashed under Sodium with a `ClassCastException` in
  `MutableQuadViewImpl.copyFrom` (Indigo class) — the input quad was not a `QuadViewImpl` under
  Sodium (it was `AbstractBlockRenderContext$1`).
- Root cause: `IntermediateMutableQuadView` / `IndiumMutableQuadView` depended on **internal**
  Indigo classes, and the Sodium path replaced them with a different implementation.
- Fix: the model layer was rewritten on the **Create Fabric fork**'s public model API
  (`com.simibubi.create.foundation.model.*`: `BakedModelWrapperWithData`, `ModelDataContext`,
  `ModelData`, `VirtualRenderHelper`) and on the **public FRAPI** only
  (`FabricBlockView`, `RenderAttachedBlockView`, `RendererAccess`).
  Any custom implementation is a **separate class** that does not extend `MutableQuadViewImpl`.
- Removed: `compat/fabric/IndiumMutableQuadView.java`,
  `mixin/compat/indium/GeometryHelperMixin.java`, `mixin/foundation/copycat/GeometryHelperMixin.java`,
  `model/fabric/IntermediateMutableQuadView.java`, `model/fabric/WorldWithRenderData.java`,
  `model/assembly/fabric/CopycatRenderContextFabric.java`.
- Indium is **not needed**: Sodium 0.6 ships its own FRAPI implementation, and the fork's model
  bridge reads the render data through `FabricBlockView#getBlockEntityRenderData`.
- Gates (empty output required):
  - `grep -rn "net\.fabricmc\.fabric\.impl" --include=*.java common fabric neoforge` → empty
  - `grep -rn "net\.caffeinemc\..*impl" --include=*.java common fabric neoforge` → empty
  - `grep -rniE "catnip.fabric|catnip-fabric" --include=*.java --include=*.gradle …` → empty

### B. Transparent blocks: render-data writer / reader

- Writer: `CopycatBlockEntityMixin` and `MultiStateCopycatBlockEntityMixin` **override**
  `getModelData()` (`BlockEntityExtension`) and publish
  `CopycatModelFabric.MATERIAL_PROPERTY` (single state) respectively
  `CopycatModelFabric.MATERIALS_PROPERTY` (multistate) — the **same static constants** the reader uses
  (`ModelProperty` compares by identity).
- Reader: `CopycatModelFabric` extends the fork's `BakedModelWrapperWithData`; its
  `gatherModelData` writes the materials map and `getQuads` reads it back. The value coming from
  `getBlockEntityRenderData(pos)` is the fork's `com.simibubi.create.foundation.model.data.ModelData`
  (never a `Pair`/`Map`), which `FabricModelBridge.modelDataAt` accepts.
- No Copycats mixin overrides `getRenderData()` — `getRenderData()` stays the vanilla
  `RenderDataBlockEntity` implementation.
- Diagnostics were added temporarily (one line per block: the class of the value from
  `getBlockEntityRenderData`, `data.get(MATERIAL_KEY)`, and whether the material equals
  `COPYCAT_BASE`) and **removed before the commit**, as required.

### Reported symptoms and their fixes

| Symptom | Cause | Fix |
|---|---|---|
| Crash with doors (`copycats:copycat_folding_door`) | `KineticCopycatRendererImpl.renderBuffer` returned Flywheel's `Model` while the common `@ExpectPlatform` seam declares `SuperByteBuffer`. The JVM resolves the platform impl by **name + descriptor including the return type** → `NoSuchMethodError` in the BER path (`CopycatSlidingDoorRenderer.java:54`). | The Fabric impl now returns `SuperByteBuffer`; `BakedModelWithDataBuilder.build()` bakes into catnip's `ShadedBlockSbbBuilder` through the fork's `ModelBlockRendererExtension.tesselateBlock(...)`. |
| Cogwheel / big cogwheel / shaft without textures | The Flywheel path (`instancedModel`) baked with an **empty `ModelDataContext`**, so `CopycatModelFabric.getQuads` saw `materials = {}` and `isVirtual = false` and skipped every entry → 0 quads. | The gathered model data is published through `ModelDataContext.with(data, null, …)` for the duration of the Flywheel bake. |

### Verification (in-client, world `diag`, Fabric 1.21.1 + Create fork 6.0.11-fabric.17)

Isolation run — **with Sodium** and **without Sodium (Indigo)**; the mod list of the second run
contains `fabric-renderer-indigo 1.7.1` and **no** `sodium`.

| Block | Path | Quads | Sprite / material | Renderer |
|---|---|---|---|---|
| copycat_block (31,70,155/156) | terrain | 4 | `create:block/andesite_casing` | both |
| copycat_folding_door (32,70/71,162) | BER | 20 | `create:block/copycat_base` | both |
| copycat_cogwheel (42,70,168) | Flywheel | 112 | `minecraft:block/sand` | both |
| copycat_cogwheel (35,70,154) | Flywheel | 112 + 16 (shaft) | `create:block/copycat_base` | both |
| copycat_fluid_pipe ×7 | terrain | 24–91 | `create:block/andesite_casing` | both |

- `rawRenderData` is `com.simibubi.create.foundation.model.data.ModelData` on every block.
- **0** `NoSuchMethodError`, `NoClassDefFoundError`, `ClassCastException`, `Exception rendering`
  in either run; no new crash report.

## Phase 4 — Resources / data generation

### A. Recipes: `porting_lib:conditional` → Fabric resource conditions

- Symptom: **no recipes at all** in the recipe book on Fabric.
- Two independent causes:
  1. The recipes were written with the Porting Lib `porting_lib:conditional` type, and Porting Lib
     is **not** a runtime dependency (it is not in the loaded-mod list), so the loader could not read
     them. The datagen run also still passed `-Dporting_lib.datagen.existing_resources=…` /
     `-Dporting_lib.datagen.existing-mod=create`.
  2. The generated tree used the **pre-1.21 plural** data folder names (`recipes/`, `loot_tables/`,
     `advancements/`, `tags/blocks/`, `tags/items/`). Minecraft 1.21.1 uses the **singular** names
     (`recipe/`, `loot_table/`, `advancement/`, `tags/block/`, `tags/item/`), so those files were
     silently ignored by the game — no recipes, no loot tables, no advancements were loaded.
- Fix — the condition is **kept**, not dropped, and implemented as a **registered** Fabric resource
  condition:
  - `FeatureEnabledCondition` implements `ResourceCondition`; its type is registered through
    `ResourceConditions.register(FeatureEnabledCondition.TYPE)` — called at the mod initialization
    (`fabric CopycatsImpl` → `CCCraftingConditions.register()`), so the **loader** evaluates it and
    not only the data generation.
  - The conditions are written into the **`fabric:load_conditions`** array of the recipe **and** of
    its advancement — the counterpart of NeoForge's `neoforge:conditions`.
  - `ConditionalRecipeOutput` (new) encodes the recipe itself and writes both files: the vanilla
    recipe provider writes the recipe straight from the recipe codec and leaves no room for
    additional keys. The writes are registered as pending writes of the provider, so the data
    generation waits for them.
- The feature toggle is therefore still honoured: a recipe of a disabled feature disappears.

### B. Static resources on Fabric

- The Create Fabric fork ships a reduced Registrate whose `addDataGenerator` is a **no-op**, so the
  blockstates, models, lang entries, loot tables and tags are **not generated** on Fabric. They were
  moved to `fabric/src/main/resources` and are shipped as static files; the data folders were renamed
  to the 1.21.1 layout on the way.
- Only the **recipes** are still generated on Fabric, because they carry the resource conditions.
- `CCDatagen` / `CCTagGen` moved to the **NeoForge** module: they need the full Registrate, and
  `CCTagGen` additionally needs `RegistrateTagsProvider$IntrinsicImpl`, which only exists upstream.
- The loot tables and the tags were checked for the same problem as the recipes — they had the same
  plural folder names and were fixed together with them.

### C. Registrate entries: no method references

- The upstream Registrate's `RegistryEntry` extends `net.neoforged.neoforge.registries.DeferredHolder`
  and inherits `get()` from it, while the reduced Registrate of the Create Fabric fork declares
  `get()` on `RegistryEntry` itself. A method reference like `AllBlocks.COPYCAT_PANEL::get` lowers to
  an `invokedynamic` whose implementation method is owned by `DeferredHolder` — a class that does not
  exist on the Fabric runtime classpath → `NoClassDefFoundError`.
- Fixed by calling the entry inside a lambda (`() -> AllBlocks.COPYCAT_PANEL.get()`), which lowers to
  a plain `invokevirtual` on the receiver's static type and resolves on both loaders.
  Affected: `CCStandardRecipes` (8 references) and `MigrationManager` (1 reference).
- The zinc ingredient was fixed as well: the enum offered `c:ingots/zinc` for NeoForge and
  `c:zinc_ingots` for Fabric, but only the former exists — **neither** NeoForge Create 6.0.8 **nor**
  Fabric Create 6.0.11 ships a `c:zinc_ingots` tag. One tag is used on both sides now, so the
  stonecutting recipes no longer end up with an empty ingredient.

### D. Copycat fence ↔ copycat wall: vanilla behaviour

- The upstream (NeoForge) copycats have **no** connection between a copycat fence and a copycat wall
  either. In 1.21.1 `FenceBlock.connectsTo` accepts fences and fence gates only, and the **private**
  `WallBlock.connectsTo` accepts walls, iron bars and fence gates only. The port keeps exactly that
  behaviour, so the copycat blocks differ from the vanilla ones in nothing but their texture.
- An earlier attempt widened the connection (a `connectsTo` override plus a `WallBlockMixin`) and was
  removed again — it made the port behave differently from the upstream mod without a reason.

### E. Black-purple particles when a copycat block is broken

- Symptom: breaking a copycat block showed the missing-texture colour (black-purple), both with
  connected textures enabled and with them disabled.
- Root cause: the purple particles were **not** the break effect (that one is the upstream
  `ClientLevelMixin`, which substitutes the material and was already correct) but the
  **mining-hit** particles. They are spawned by `ParticleEngine#crack(BlockPos, Direction)`,
  called from `Minecraft#continueAttack` → `Minecraft#addHitEffects`. That method reads the block
  state **from the level itself** (`level.getBlockState(pos)`) and builds the `TerrainParticle`
  from it — the copycat models carry no particle texture, so the icon resolved to
  `minecraft:missingno`. The upstream (NeoForge) mod has the same gap: it hooks the break effect
  only, never the hit effect.
- Fix (in `common`, so both loaders get it):
  - `ParticleEngineMixin` redirects the `TerrainParticle` construction inside
    `ParticleEngine#crack` and passes the **material** of the copycat instead of the copycat
    state. When the block entity is already gone it falls back to `create:copycat_base` — air
    would resolve to the missing sprite again.
  - `TerrainParticleMixin` cancels NeoForge's extra `TerrainParticle#updateSprite(BlockState,
    BlockPos)` for copycat states: NeoForge resolves the sprite a **second** time, from the
    original state, and would undo the material sprite. Vanilla has no such method, so the
    injection is `require = 0` and is simply skipped there.
- The connected textures are not involved: the particle uses the particle icon of the material
  itself, not the connected one.

### Gates

- `grep -rl "porting_lib" fabric/src/generated common/src/generated` → empty
  (`common/src/generated` does not exist).
- `grep -rln "porting_lib" --include=*.java --include=*.json --include=*.gradle common fabric neoforge`
  → empty — the only remaining mention is this documentation.
- `grep -rn "net\.fabricmc\.fabric\.impl" --include=*.java common fabric neoforge` → empty.
- `grep -rn "net\.caffeinemc\..*impl" --include=*.java common fabric neoforge` → empty.
- The dedicated server starts to `Done` with **0** `Parsing error loading recipe` and **0**
  `FAILED during APPLY | was not applied`.
- Recipes: Fabric **68** / NeoForge **68**, the `copycats:*` id lists are **identical**; all 68
  Fabric recipes and all 68 Fabric advancements carry `fabric:load_conditions`.
- The 68 Fabric recipes were read and parsed by the loader — a `/reload` re-parses all of them with
  the same **0** errors — and the `copycats:feature_enabled` condition evaluates to enabled for the
  shipped configuration. Vanilla has no playerless recipe enumeration (`/recipe give` needs a player
  target), so the last mile of this gate is the recipe book in a client.
- The vendored Fabric data tree is **byte identical** to the NeoForge generated one (loot tables and
  tags, all eight tag namespaces).
- The compiled `common` module contains **no** `DeferredHolder` reference any more.
- The fence/wall behaviour matches the upstream one and was verified on a dedicated server through
  RCON: a copycat fence does **not** join a copycat wall (`east=false`), a copycat wall does **not**
  join a copycat fence (`west=none`), while the fence↔fence and the fence↔fence-gate connections are
  still there (`east=true`). The same holds for the vanilla neighbours.

## Known follow-ups (still open)

- `modImplementation("curse.maven:athena-841890:…")` — the upstream Athena compat
  (`AthenaCompatImpl`, guarded by `Mods.ATHENA`) needs the library at compile time; it is an
  optional integration, not a Porting Lib usage.
