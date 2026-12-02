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

### F. The `Discarding @Unique` mixin warnings

- Symptom: the log was full of lines like
  `Discarding @Unique public method useItemOn in copycats.mixins.json:CopycatStepBlockMixin from mod copycats because it already exists in CopycatStepBlock`
  — **146** of them in the Fabric client log, **84** in the NeoForge server log.
- Root cause: those `@Unique` methods are **dead code**. Mixin discards a `@Unique` method *per
  target* when the target already declares a method with the same signature, and **every** target of
  **every** affected mixin did — so none of them was ever in effect. Upstream says the same about its
  own stubs, in `neoforge/.../multistate/MultiStateCopycatBlockMixin.java`:
  «The following overrides are just to make the compiler happy about this mixin class. They do not
  actually overwrite the corresponding methods.»
- First attempt (does not compile): the stubs were simply deleted. The mixin classes inherit the
  **protected** vanilla methods (`useItemOn`, `useWithoutItem`, `mirror`, `rotate`) from
  `BlockBehaviour`, while `ICopycatBlock` / `IMultiStateCopycatBlock` declare them **public** with a
  default body — so javac rejects the inherited implementation:
  «attempting to assign weaker access privileges; was public».
- Fix (first attempt — correct for single-target mixins): the stubs were replaced by **`@Shadow`
  declarations** of the same signatures (`useItemOn`, `useWithoutItem`, `mirror`, `rotate`,
  `onLoad`). This is behaviour-neutral and warning-free:
  - a shadow is resolved through the **same** `MixinTargetContext.findMethod` lookup that
    `attachUniqueMethod` uses for a `@Unique` method — it binds to exactly the method whose
    presence made Mixin discard the stub;
  - a shadow is **not merged** into the target, so the target keeps its own implementation, exactly
    as it did with the discarded stub;
  - `conformVisibility` accepts a public shadow over a protected target method
    (PUBLIC(3) ≥ PROTECTED(1)) and lowers the mixin method's visibility to the target's.
  - The one exception is the **common** `CopycatBlockEntityMixin`: it implements
    `ICopycatBlockEntity` directly and does not extend `SmartBlockEntity`, so there is no second
    `onLoad()` default to conflict with and the stub was simply deleted. The **NeoForge** block
    entity mixins extend `SmartBlockEntity`, whose NeoForge `IBlockEntityExtension.onLoad()`
    default collides with `ICopycatBlockEntity.onLoad()` — «inherits unrelated defaults for
    onLoad()» — and are resolved by the shadow.
- **A shadow may not be remappable in a multi-target mixin.** `MixinInfo$State#validateRemappables`
  only runs the check when the mixin has **more than one** target, and `validateRemappable` throws
  `InvalidMixinException: Found a remappable @Shadow annotation on <method> in <mixin>` for every
  shadow whose effective `remap` value is true (the default). Six of the mixins are multi-target —
  the Fabric / NeoForge `CopycatBlockMixin` (16 / 17 targets), the Fabric / NeoForge
  `MultiStateCopycatBlockMixin` (2 each) and the NeoForge `CopycatBlockEntityMixin` (5) and
  `MultiStateCopycatBlockEntityMixin` (2) — and the dedicated server then refused to boot with one
  `InvalidMixinException` per offending mixin.
  The **release jar** breaks in exactly the same way: tiny-remapper rewrites the shadow *names* to
  intermediary (`useItemOn` → `method_55765`) but leaves the `@Shadow` annotation **bare**, so its
  effective `remap` value stays true and the validation fails in production too.
- Fix (final): the four multi-target **block** mixins no longer declare the four methods at all and
  no longer implement the copycat interface — **every target already implements `ICopycatBlock` /
  `IMultiStateCopycatBlock` itself**, so the mixin was only re-adding an interface the target
  already had. The targets keep their own `useItemOn` / `useWithoutItem` / `rotate` / `mirror`
  implementations, exactly as they did with the discarded `@Unique` stubs, and Mixin has nothing
  left to merge, shadow or discard. The two static helpers (`ICopycatBlock.getAppearance` /
  `IMultiStateCopycatBlock.getAppearance`) take the interface as their first argument, so they are
  called with an explicit `(ICopycatBlock) (Object) this` cast — at runtime the mixin instance *is*
  the target instance.
- The two multi-target **NeoForge block-entity** mixins keep a shadow, but declare it as
  **`@Shadow(remap = false)`**: `onLoad` is a Copycats/NeoForge API name that no Minecraft mapping
  touches, so remapping it would be wrong anyway — and a non-remappable shadow is exactly what the
  multi-target validation allows. `remap = false` resolves the shadow by its literal name, which is
  correct on NeoForge (the runtime uses Mojang names) and matches the `onLoad` that every one of the
  seven target block entities declares. The shadow is also the only correct option here: the NeoForge
  block-entity mixin targets block entities with **different** superclasses
  (`CopycatFluidPipeBlockEntity` extends Create's `FluidPipeBlockEntity`, the others extend
  `SmartBlockEntity`), so overwriting `onLoad` — the way the Fabric mixins do it — would skip
  Create's own `onLoad` for the fluid pipes.
- The `CopycatPanelBlockMixin` had to be switched from `remap = false` to remapping: the shadowed
  methods (`useItemOn`, `mirror`, `rotate`) and the `super.getAppearance(...)` call are **vanilla**
  names, and Fabric runs on intermediary names while NeoForge runs on Mojang names. The
  Create-owned `@Inject` targets (`isIgnoredConnectivitySide`, `canConnectTexturesToward`) are not
  affected by remapping.
- The `@Unique` methods that are **not** dead were kept — they add methods the target does not have
  (`CatMixin`, `CopycatStepBlockMixin#getBlockEntity`, `CopycatPanelBlockMixin#getBlockEntity`,
  `CopycatBlockEntityMixin`, `BlockStateBaseMixin`, `BlockStateBaseCacheMixin`, `CopycatBlockMixin`,
  `MultiStateCopycatBlockMixin#maybeMaterialAs`).
- The change is behaviour-neutral: a discarded method was never applied, and a shadow does not
  overwrite the target.

### G. "Trying to mark a block for PostProcessing"

- Symptom: `Trying to mark a block for PostProcessing @ <pos>, but this operation is not supported.`
  was logged on every copycat block-entity update.
- Root cause: the Fabric `BlockEntityUtilsImpl#updateLight` called
  `LevelChunk#markPosForPostprocessing(BlockPos)`. In vanilla 1.21.1 that method **only logs this
  warning and returns** — it is the worldgen API of `ProtoChunk`, and a `LevelChunk` does not support
  it. The real light refresh is `level.getChunkSource().getLightEngine().checkBlock(pos)`.
- Fix: the `markPosForPostprocessing` call (and the now unused `LevelChunk` import) was removed; the
  `checkBlock(pos)` call stays.

### H. Untranslated item tags

- Symptom: the Fabric API convention module printed `Dev warning - Untranslated Item Tags detected`
  and listed the `copycats:*` item tags.
- Root cause: the eleven `copycats:*` item tags (`copycat_beam`, `copycat_block`, `copycat_board`,
  `copycat_box`, `copycat_catwalk`, `copycat_fence`, `copycat_fence_gate`, `copycat_slab`,
  `copycat_stairs`, `copycat_vertical_step`, `copycat_wall`) had no `tag.item.copycats.*` entries in
  the lang file. The check only runs in a **development** environment
  (`FabricLoader#isDevelopmentEnvironment`), so it never shows up in a release jar — but the
  translations are needed anyway, because a recipe viewer shows the raw tag id without them.
- Fix: the eleven keys were added to `common/src/main/resources/assets/copycats/lang/default/tags.json`
  and wired into the datagen (`CCDatagen#provideDefaultLang("tags", …)`), so a NeoForge datagen run
  reproduces them; both byte-identical `en_us.json` copies (Fabric static / NeoForge generated) carry
  them as well.

### I. Multi-state copycats: mirroring and rotating on Fabric

- Symptom: rotating or mirroring a multi-state copycat (e.g. the copycat cogwheel) used the vanilla
  block behaviour instead of the copycat's own connected-texture-aware `transform`.
- Root cause: the Fabric multistate mixin declared **concrete** `mirror`/`rotate` overrides, and a
  mixin method with the same signature as a target method **overwrites** the target's implementation.
  The NeoForge mixin had the same two methods as `@Unique abstract` stubs — Mixin discards those,
  because the targets declare them themselves, so the targets keep their own implementations
  (`MultiStateCopycatBlock` → `IMultiStateCopycatBlock.super.*` → the CT-aware
  `transform(state, new StructureTransform(...))`, `CopycatCogWheelBlock` → `super.mirror`). Fabric
  therefore behaved differently from NeoForge.
- Fix: the two overrides (and the now unused `Mirror`/`Rotation` imports) were deleted from the
  Fabric multistate mixin; both loaders now resolve `mirror`/`rotate` on the target classes.

### J. Debug logging removed

- Symptom: the log carried `Copycats.LOGGER.info("Running !!")` on **every** running effect of a
  copycat block (a player walking over a copycat floor, a copycat cogwheel spinning) and two
  `LOGGER.info(...)` lines from the Fabric creative-tab registration.
- Fix: the three `LOGGER.info` calls were removed
  (`neoforge/.../mixin/foundation/copycat/CopycatBlockMixin#addRunningEffects` and
  `fabric/.../CCCreativeTabsImpl`). The `LOGGER.debug` calls and the datagen `LOGGER.info` in
  `CopycatsRecipeProvider` are upstream's and were kept.

### K. Copycat texture on a cat — implemented

- Request: a **copycat block** can be applied to a cat today, but its **texture** cannot — the
  player must be able to choose the material the cat gets.
- Behaviour now (`common/.../mixin/entity/CatMixin.java`):
  - right-clicking a cat with a **copycat block item** turns it into a copycat cat without a
    material (the fixed `CCCatVariants.COPY_CAT` variant) and consumes the item;
  - right-clicking a copycat cat with **any other block item** puts that block on the cat as its
    material — the material is stored per cat, so every cat can carry a different one, and the
    material that was on the cat before is handed back;
  - right-clicking a copycat cat with the **Create wrench** takes the **material** off the cat and
    drops it — the cat stays a copycat without a texture; right-clicking a copycat cat that has no
    material with the wrench reverts it to its natural variant and drops a plain copycat block.
- Storage: the material is a `BlockState` in **synched entity data**
  (`EntityDataSerializers.OPTIONAL_BLOCK_STATE`, the accessor is defined in `defineSynchedData`), so
  it is synced to the client and survives a chunk save/load. The NBT key is `CopycatMaterial`,
  written with `NbtUtils.writeBlockState` and read back with `NbtUtils.readBlockState`.
- Rendering: `CatRendererMixin` hooks `CatRenderer#getTextureLocation` and hands the material's
  texture to the renderer instead of the texture of the variant.
- The texture itself is built in `CopycatCatTextures`:
  - the material's pixels are taken from the **block atlas** — the very same sprite the game draws
    the blocks of that material with — through the new `SpriteContentsAccessor` mixin
    (`SpriteContents#byMipLevel[0]`), with the plain `assets/<ns>/textures/block/<name>.png` as a
    fallback;
  - the sheet is composed on the copycat cat artwork (`copy_cat.png`, 64x32): the greys of the
    artwork become the **shading** of the material (0.55 … 1.0), so the stripes and the face of the
    copy cat stay readable;
  - the artwork has holes in it (the see-through slits of the belly and the undrawn underside), so
    the holes are **filled** with the shading of the artwork closest to them (a breadth-first fill
    from the solid texels) and the sheet is drawn **opaque**. The cat therefore looks the way a
    copycat block looks: the material covers every face of the model and the belly does not turn
    transparent;
  - the result is a `DynamicTexture` that is cached per material; the cache is invalidated when the
    texture manager drops the texture (a resource reload).

### L. Fabric startup crash: NeoForge's patched Minecraft leaked into the shared module

- Symptom: the Fabric client died during startup, before the world was reachable:

  ```
  java.lang.RuntimeException: Could not execute entrypoint stage 'main' ...
  Caused by: java.lang.NoClassDefFoundError: net/neoforged/neoforge/attachment/AttachmentHolder
      at com.copycatsplus.copycats.CCBlocks.<clinit>(CCBlocks.java:243)
      at com.copycatsplus.copycats.Copycats.init(Copycats.java:37)
      at com.copycatsplus.copycats.fabric.CopycatsImpl.onInitialize(CopycatsImpl.java:19)
  ```

- Root cause: the shared module compiles against **NeoForge's patched** Minecraft, where `Entity`
  and `BlockEntity` extend `net.neoforged.neoforge.attachment.AttachmentHolder`. The Architectury
  transformer computes the stack map frames of the shared classes with ASM and resolves the common
  superclass of two types through its **own** classpath (`ReadClasspathProviderImpl#provide`),
  which keeps the **last** jar that provides a class name. NeoForge's patched Minecraft was the
  last provider of `net/minecraft/**`, so ASM merged two unrelated vanilla types into their
  nearest common ancestor — `AttachmentHolder` — and wrote that NeoForge-only type into the stack
  map frames of the shared class files. The Fabric JVM verifier then aborted on the first class
  that needed such a frame.
- Fix: `common/build.gradle` hands the transformer an explicit `architectury.classpath` in which
  the **Fabric/vanilla Minecraft is last** (the new `transformVanillaMinecraft` configuration,
  published by `fabric/build.gradle`). `net/minecraft/**` therefore resolves against the vanilla
  hierarchy, so the merge falls back to `java/lang/Object` — valid on both loaders — while
  `net/neoforged/**` keeps resolving against NeoForge's patched Minecraft. The frames stay valid on
  NeoForge because javac inserts a `checkcast` wherever a narrowed type is needed, and a
  `checkcast` from `Object` is accepted.
- The rebuilt Fabric jar contains **0** references to
  `net/neoforged/neoforge/attachment/AttachmentHolder` (before the fix: 1 class) and **0**
  references to `net/neoforged/neoforge/client/model/data/ModelData`. `WrappedRenderWorld` — the
  only source of the `ModelData` reference — was NeoForge-only in practice and was moved out of
  `common/` into `neoforge/`.
- The Fabric jar references exactly **7** distinct `net/neoforged` types, all supplied by **Forge
  Config API Port 21.1.x** on a Fabric runtime (`net/neoforged/fml/config/**` and
  `net/neoforged/neoforge/common/ModConfigSpec**`).
- `config_port_version` was pinned to the stale `8.0.0` — the 1.20.1-era **Forge**-flavoured API —
  and is now `21.1.6`, the 1.21.1 **NeoForge**-flavoured API that
  `fuzs.forgeconfigapiport.fabric.api.neoforge.v4` needs. `fabric.mod.json` now declares
  `"forgeconfigapiport": ">=21.1.0"`.

### M. Fabric entity-tick crash: a stub shadowed vanilla's `EntityTypeTest`

- Symptom: with the startup crash fixed, the client reached the world and then died the moment an
  entity was ticked:

  ```
  java.lang.NoSuchMethodError: 'java.lang.Class net.minecraft.class_5575.method_31794()'
      at net.minecraft.class_5572.method_31762(class_5572.java:44)
      ...
  Description: Ticking entity
  Entity Type: minecraft:zombie
  ```

- Root cause: `fabric/src/main/java/net/minecraft/world/level/entity/EntityTypeTest.java` was a
  hand-written stub, added because `EntityTypeTest` was believed to be missing from 1.21.1. It is
  **not** missing: both vanilla 1.21.1 and NeoForge 21.1.213 ship
  `net.minecraft.world.level.entity.EntityTypeTest` with the same API (`forClass`, `forExactClass`,
  `tryCast`, `getBaseClass`). The stub was packaged into the release jar, and Loom remapped it to
  `net/minecraft/class_5575.class` — the **intermediary name of vanilla's own `EntityTypeTest`** —
  so the mod's copy *shadowed* the vanilla class on the Fabric classpath. Vanilla's
  `EntityTypeTest.getBaseClass()` (`method_31794`) does not exist on the stub, so every entity
  lookup (`LevelReader.getEntities`, `method_18023`) died with `NoSuchMethodError`.
- Fix: the stub was deleted. The two Fabric classes that used it (`ScaledBlockAndTintGetterFabric`,
  `FilteredBlockAndTintGetterFabric`) import the real vanilla class — same package, so the import
  is unchanged — and their
  `getEntities(EntityTypeTest<Entity, T>, AABB, Predicate<? super T>)` override now binds to
  vanilla `LevelReader#method_18023`.
- The Fabric jar now **references** `net/minecraft/class_5575` (vanilla's `EntityTypeTest`) in the
  `method_18023` descriptor and **packages no copy of it** — the two states that were mixed up
  before.

### N. The in-game links point at the port's repository

- Request: the mod site and the problem/crash notification shown in the game must point at the
  port's repository instead of the original one.
- Changed:
  - `gradle.properties` — `mod_url` → `https://github.com/smokedevv/copycats`,
    `mod_issues` → `https://github.com/smokedevv/copycats/issues` (the NeoForge `displayURL` and
    `issueTrackerURL` are built from these);
  - `fabric/src/main/resources/fabric.mod.json` — `contact.homepage` / `contact.issues`;
  - `neoforge/src/main/resources/META-INF/neoforge.mods.toml` — `updateJSONURL` →
    `https://raw.githubusercontent.com/smokedevv/copycats/fabric-1.21.1-port/update.json`
    (NeoForge's update checker fetches it and offers the update prompt with its link);
  - `update.json` — `homepage` → `https://github.com/smokedevv/copycats/`;
  - `common/src/main/resources/data/copycats/neruina/auto_report.json` — `repo` →
    `smokedevv/copycats` (the crash report / "report a problem" link);
  - `fabric/build.gradle` and `neoforge/build.gradle` — the `publishMods` changelog link.
- The `promos` of `update.json` are left alone on purpose: the recommended build for 1.21.1 is
  `3.0.10` and the port builds `3.0.11`, so no update prompt is shown. Bumping the recommended
  version would point players at a build that is not published yet.
- The publishing target `https://maven.pkg.github.com/copycats-plus/copycats` in `build.gradle` is
  **not** an in-game link — it is the maven repository the artifacts are published to — so it was
  left unchanged.

### O. The Create wrench tag was missing on NeoForge

- Symptom: the copycat cat feature needs the Create wrench to take the material off a cat.
  `TagUtils.getWrenchTag()` is an Architectury `@ExpectPlatform` seam and the NeoForge platform had
  **no implementation** of it — the Fabric one returned the tag `c:tools/wrench`, but the NeoForge
  side was missing, so the call threw an `AssertionError` at runtime.
- Both loaders ship the tag file `data/c/tags/item/tools/wrench.json` with the content
  `["create:wrench"]` (the Create tag), so the tag id `c:tools/wrench` resolves on both of them.
- Fix: `neoforge/src/main/java/com/copycatsplus/copycats/utility/neoforge/TagUtilsImpl.java`
  returns `TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c",
  "tools/wrench"))` — the same id the Fabric implementation uses.

### P. The Fabric release on GitHub

- Request: a GitHub release for the Fabric port.
- The `release.yml` workflow of the upstream repo did not fit the port:
  - it built **only** `:neoforge` — the port releases the Fabric loader;
  - its "Find jars" step searched for
    `<archives_base_name>-<version>+mc.<mc>-<platform>.jar` (`copycats-3.0.11+mc.1.21.1-fabric.jar`),
    a name this build never produces — the jars are named after the subproject
    (`fabric-3.0.11+mc.1.21.1-fabric.jar`), so the step found **nothing** and the artifact upload had
    no files;
  - it never created a **GitHub Release** — the jar only ended up as an Actions artifact;
  - it published the maven artifacts to `maven.pkg.github.com/copycats-plus/copycats`, the upstream
    organisation's package registry, which the fork's token cannot write to.
- Fix (in `.github/workflows/release.yml` and `build.gradle`):
  - the workflow builds `:fabric:build` and publishes the **fabric** module;
  - the "Find jars" step looks the jars up by their real names;
  - a new step creates the **GitHub Release** for the tag and attaches the jar — an already existing
    release is updated (`gh release upload --clobber`) instead of failing;
  - `permissions: contents: write` for the release API;
  - the GitHub Packages target is the user's own repository
    (`https://maven.pkg.github.com/smokedevv/copycats`);
  - the release description lives in `.github/release-notes.md`.
- The Modrinth / CurseForge and Discord steps stay guarded by their secrets, which the fork does not
  have — they are skipped.
- The first release is `v3.0.11+mc1.21.1-fabric` on the `fabric-1.21.1-port` branch, with
  `fabric-3.0.11+mc.1.21.1-fabric.jar` attached.
- The tag is read by the build itself: `version = "${getGitTag()}+mc.${minecraft_version}-${project.name}"`
  takes the text between the first `v` and the first `+` of `git describe --tags --abbrev=0`, so the
  tag has to start with a `v` and carry a `+` (`v3.0.11+mc1.21.1-fabric` → `3.0.11`) — a tag without
  them would build the jars as `0.0.0`.

### Q. The cat was not recognised as a copycat cat after a sync or a reload

- Symptom: a copycat cat could be turned into a copycat cat and could be given a material, but only
  **right after** it had been made. Once the client had the entity data of the cat, or once the chunk
  had been saved and loaded again, the cat was **not** a copycat cat any more: the material could
  neither be changed nor taken off with the wrench, and the copycat texture was not drawn.
- Root cause: the copycat cat is recognised by its **cat variant**, and the variant was compared
  with `Holder.equals`:
  `currentVariant.equals(CCCatVariants.COPY_CAT)`.
  `CCCatVariants.COPY_CAT` is a **standalone** holder
  (`Holder.Reference.createStandAlone(...)`), while the variant of a cat that came from the network
  or from the NBT is the **registry** holder of the same variant. `Holder` does not implement
  `equals`, so the two holders are never equal — the comparison was always false, no matter which
  side it was asked on.
- Fix:
  - `CCCatVariants` now keeps the `ResourceKey` of the copycat variant
    (`CCCatVariants.COPY_CAT_KEY`) next to the standalone holder and compares by that key:
    `CCCatVariants.isCopyCat(Holder<CatVariant>)` → `variant.unwrapKey().map(COPY_CAT_KEY::equals)`.
    The key is the same on both sides — the standalone holder carries it from the moment it is
    created (`Holder.Reference#createStandAlone` stores the key, `unwrapKey()` returns it) and the
    registry holder carries the key of the entry it was restored from;
  - all three comparison sites in `CatMixin` (give a material, take a material off, apply a block
    item) go through that helper now.
- The cat is now a copycat cat on the server **and** on the client, before and after a sync, after a
  chunk reload and after a reconnect.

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
- The dedicated server starts to `Done` with **0** `Discarding @Unique` warnings (the log-warning
  cleanup) and **0** `FAILED during APPLY | was not applied`.
- No multi-target mixin declares a remappable `@Shadow`: the dedicated server starts to `Done` with
  **0** `InvalidMixinException` on **both** loaders, and the release jar contains **no** bare
  `@Shadow` in any multi-target mixin.
- The dedicated server logs **0** `Trying to mark a block for PostProcessing`.
- `grep -rn "LOGGER.info" --include=*.java common fabric neoforge` → only the upstream datagen
  lines; none of our debug logging is left.
- The two `en_us.json` copies (Fabric static / NeoForge generated) are byte-identical and carry the
  eleven `tag.item.copycats.*` keys.
- The Fabric multistate mixin declares no `mirror`/`rotate` override any more — such an override
  would overwrite the target's CT-aware implementation.
- The remapped release jar carries intermediary names for the new shadows, which is the empirical
  proof that the `remap = false` → remapping switch of `CopycatPanelBlockMixin` is correct. The
  multi-target mixins carry no shadow at all any more.
- The Fabric release jar packages **no** class under `net/minecraft/**` (0 entries) and the NeoForge
  release jar likewise (0 entries). A packaged `net/minecraft/**` class shadows the real vanilla
  class on the runtime classpath — this is how the `EntityTypeTest` stub broke entity ticking.
- `:fabric:verifyNoNeoForgeLeaks` and `:fabric:verifyNoShadowedVanillaClasses` are wired into
  `:fabric:check`, so both leak classes of bug fail the build instead of shipping.
- The Create wrench tag resolves on **both** loaders: `c:tools/wrench` is backed by
  `data/c/tags/item/tools/wrench.json` (`["create:wrench"]`) on both sides, and both platforms
  implement the `TagUtils.getWrenchTag()` seam — a missing implementation would throw an
  `AssertionError` at runtime.
- The in-game links point at the port's repository: `grep -rn "copycats-plus" --include=*.toml
  --include=*.json --include=*.properties common fabric neoforge` → empty. The only remaining
  mention of the original repository is the historical issue links in `CHANGELOG.md` and the credits
  in `README.MD`.
- The release workflow finds what it publishes: the "Find jars" step looks for
  `<platform>-<version>+mc.<mc>-<platform>.jar` — the names the build actually produces
  (`fabric-3.0.11+mc.1.21.1-fabric.jar`).

## Known follow-ups (still open)

- `modImplementation("curse.maven:athena-841890:…")` — the upstream Athena compat
  (`AthenaCompatImpl`, guarded by `Mods.ATHENA`) needs the library at compile time; it is an
  optional integration, not a Porting Lib usage.
