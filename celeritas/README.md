# Celeritas in Nelian Client 1.21

This folder holds the **Celeritas** renderer (a Sodium-type chunk renderer), kept apart from Nelian's own
code. It is licensed under the **GNU LGPL v3** (`COPYING`, `COPYING.LESSER`) and must be shipped
**unobfuscated, in its own jar**, so users can replace it. Nelian's client code stays under its own terms.

- Upstream: https://git.taumc.org/embeddedt/celeritas (GitHub mirror: GTNewHorizons/Celeritas),
  commit `cab5446193e50c4f334e111c999210f6a117f287` (2026-11-20).
- Celeritas = Embeddium (the last LGPL Sodium, 0.5.11 and earlier) + Oculus (Iris 1.7). It contains no code
  from Sodium 0.6+ / 0.5.12+ (PolyForm Shield). **Never copy code from those versions into this folder.**

## Layout

| Folder | What |
|---|---|
| `common/java` | Celeritas `:common` (Minecraft-independent renderer core), unchanged |
| `common/lwjgl` | its generated LWJGL abstraction (`org.taumc.celeritas.lwjgl`, LWJGL 3 backend) |
| `java` | the `modern` tree for Minecraft 1.21.11: Stonecutter output of the `java` + `postmodern_java` sets, then edited for 1.21.11 (see below) |
| `mixins` | the 38 original mixins, **not compiled**. Reference for the patches that replace them |
| `resources` | shaders, language files, licences |
| `upstream-meta` | the original `fabric.mod.json`, mixin config and access widener, for reference |

## How the source was made

1. In the Celeritas checkout (`E:\Projects\Nelian\Celeritas`, branch `nelian-1.21.11`) a
   `CeleritasTarget("1.21.11", fabric)` was added, then `./gradlew -Pceleritas_target_versions=1.21.11
   :modern:1.21.11-fabric:compileJava` produced `modern/versions/1.21.11-fabric/build/generated/stonecutter/main/`.
2. `java` + `postmodern_java` from there were copied here; mixin classes moved to `mixins/`.
3. Edits for Nelian / real 1.21.11 (upstream treats 1.21.11 like 26.1 in many places):
   - no mod loader: `loader/nelian/NelianEarlyLoaderServices`, `PlatformUtil` (config in `<gameDir>/config`),
     `Celeritas.init()` called from Nelian's boot; Fabric/NeoForge/Mixin-only files removed
     (render/neo, MixinAuditUtil, AnnotationProcessingEngine, ShaderOverridePatcher, ModLogoUtil, loader/forge,
     26.1 settings screen);
   - 26.1 → 1.21.11 API: `BlockModelPart` (not `BlockStateModelPart`), `state.LevelRenderState`,
     `BlockRenderContext.renderLayer` as `ChunkSectionLayer`, `BlockStateModel.collectParts(random, list)`,
     water/lava sprites from `AtlasManager`, `getShade` instead of `CardinalLighting`, fog from
     `FogRenderer.celeritasFogData/celeritasFogColor`, `lightTexture().getTextureView()`, `sortOnUpload()`.
4. Mixins → direct patches on Minecraft's source (`Client-1.21/patches/`), bodies in
   `java/org/embeddedt/embeddium/impl/nelian/CeleritasHooks.java`.

## Packaging (separate jar)

- `./gradlew celeritasJar` → `build/nelian/celeritas.jar`: `org/embeddedt/**`, `org/taumc/**`, `grondag/**`, every file
  of `celeritas/resources` + `celeritas/common/resources`, the ASM library (BSD; vanilla 1.21.11 has none) and
  `META-INF/celeritas/{COPYING,COPYING.LESSER,README.md}`. `nelianJar` excludes the same files.
- `tools/build-client-1.21.sh` builds both, gives `celeritas.jar` to ProGuard only as a library (never obfuscated),
  copies it to `output_obfuscated/` and writes `celeritas.hash`.
- Launcher (`Api/NelianAPI/Nelian121.cs`): downloads `Updates/Client/1.21/celeritas.jar` (checked with
  `celeritas.hash`) to `bin/Celeritas-1.21.runtime`, copies it to `libraries/org/taumc/celeritas/nelian/celeritas-nelian.jar`
  and lists `org.taumc:celeritas:nelian` as a library of the per-launch version (CmlLib puts it on the classpath;
  checked 22 Nov).
- Push: `push.sh client121` uploads both jars and both hashes. **Publish the launcher first**: an older launcher
  starts a Celeritas client without celeritas.jar and the game crashes.
- LGPL: users can replace celeritas.jar; the licence texts are inside it and the settings page names it. The source
  of this modified Celeritas still has to be made available to users (not published yet).

## Settings

1.21.11 has no Celeritas options screen. Nelian's `client/Nelian/gui/GuiCeleritasSettings` lists the
renderer's own options (Quality, Performance, Advanced pages; storage `Celeritas.options()`, saved to
`<gameDir>/config`) with Nelian controls, opened from Video Settings → Renderer → "Celeritas...".
`SliderControl`/`CyclingControl` got getters for this. The built-in pack also exposes the `sodium` and
`embeddium` namespaces (`ClientPackSource`), so Celeritas's language files load.

## Mixins converted so far

PalettedContainer, PackedIntegerArray (SimpleBitStorage), EmptyPaletteStorage (ZeroBitStorage),
ClientWorld + terrain/ClientLevel, Frustum, ClientPacketListener, GameRenderer, MinecraftClient,
ChunkBuilder (RenderBuffers), terrain/LevelRenderer, BakedQuad (now a final class instead of a record),
GlCommandEncoder, GlStateManagerAccessor, BlockColorsAccessor, plus the access-widener entries that were
needed (`NativeImage.pixels`, `GrassColor/FoliageColor.pixels`, `SectionBufferBuilderPool(List)`,
`GlStateManager.TEXTURES/activeTexture/TextureState`).

Optional ones, converted 22 Nov: EntityRenderer (entity culling by visible sections), QuadParticleGroup
(particle culling), QuadParticleRenderState + BufferBuilder (`FastVertexWriter`: whole particle/text
vertices, cheaper matrix transforms), BakedSheetGlyph, SingleQuadParticle and ModelPart (scratch
rotations), Direction, FluidState, Biome, BambooStalkBlock (`skipRendering`), ByteBufferBuilder
(geometric growth), DownloadingTerrainScreen (`LevelLoadTracker`, eye position).
Skipped: OptionsScreenMixin (Nelian has its own button in Video Settings); BufferBuilder.putBakedQuad (26.1 API).
Not applicable to 1.21.11: CommandEncoderMixin (26.1), SectionBufferBuilderPoolMixin (1.21.11 uses a deque),
ChunkBiomeContainer/BiomeManager/BlockColors/Level (empty for this version).
