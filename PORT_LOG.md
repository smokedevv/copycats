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

## Known follow-ups (not part of this change)

- `fabric/src/generated/resources/data/copycats/recipes/crafting/*.json` — **68** recipes still use
  the `porting_lib:conditional` type, and Porting Lib is **not** a runtime dependency
  (it is not in the loaded-mod list). The datagen run still passes
  `-Dporting_lib.datagen.existing_resources=…` / `-Dporting_lib.datagen.existing-mod=create`.
  → Phase 4: replace the recipe type and drop the Porting Lib datagen wiring.
- The generated resources use the **pre-1.21 plural** data folder names
  (`recipes/`, `loot_tables/`, `advancements/`, `tags/items/`). Minecraft 1.21.1 uses the
  **singular** names (`recipe/`, `loot_table/`, `advancement/`, `tags/item/`), so these files are
  silently ignored by the game — no recipes, no loot tables, no advancements are loaded.
  → Phase 4: migrate the whole data tree.
- `modImplementation("curse.maven:athena-841890:…")` — the upstream Athena compat
  (`AthenaCompatImpl`, guarded by `Mods.ATHENA`) needs the library at compile time; it is an
  optional integration, not a Porting Lib usage.
