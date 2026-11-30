## Create: Copycats+ 3.0.11 — the Fabric port for Minecraft 1.21.1

This is the **unofficial Fabric port** of [Create: Copycats+](https://github.com/copycats-plus/copycats)
to Minecraft 1.21.1 with the Fabric loader. It is not an official build of the original mod —
the Modrinth and CurseForge pages of Copycats+ still carry the NeoForge/Forge builds.

### What you need

| Mod | Version |
|---|---|
| Minecraft | 1.21.1 |
| Fabric Loader | 0.19.3+ |
| Fabric API | 0.116.15+1.21.1 |
| Create | **6.0.11-fabric.17** — the [unofficial Create Fabric fork](https://github.com/LeDok/Create-1.21.1-fabric-unofficial) by LeDok |
| Forge Config API Port | 21.1.6+ |

### Download

- `fabric-3.0.11+mc.1.21.1-fabric.jar` — Minecraft 1.21.1, Fabric

### What is in this release

- **A copycat cat can carry a material.** Right-click a cat with any block to give it that
  block's texture; the material is stored per cat and survives a save/load. The cat is drawn with
  the material out of the block atlas, exactly the way a copycat block is drawn — the material
  covers every face of the model, so the cat has no transparent belly.
- **The Create wrench takes the cat back apart.** With a material on the cat, the wrench takes the
  material off and drops it; on a copycat without a material, the wrench reverts the cat to its
  natural variant and drops a plain copycat block.
- **Fixed:** a Fabric client that crashed on startup with
  `NoClassDefFoundError: net/neoforged/neoforge/attachment/AttachmentHolder`.
- **Fixed:** an entity-tick crash on Fabric (`NoSuchMethodError: ... class_5575.method_31794()`)
  caused by a stub that shadowed a vanilla class.
- **Fixed:** the recipes — they are now generated with Fabric resource conditions instead of the
  Porting Lib conditional, and they live in the 1.21.1 singular data folders.
- **Fixed:** the black-purple break particles, the untranslated item tags, the copycat fence ↔
  wall behaviour and the multi-state mirroring/rotating on Fabric.
- **Fixed:** the in-game links (mod site, issue tracker, crash report) now point at this
  repository.

### Credits

The original mod is by [Lysine, Bennyboy1695, Redcat_XVIII](https://github.com/copycats-plus/copycats)
and the Copycats+ team. The Fabric port is by [smokedev1](https://github.com/smokedevv).
The Create Fabric fork this port builds on is by [LeDok](https://github.com/LeDok).
