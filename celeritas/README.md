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
`embeddium` and `iris` namespaces (`ClientPackSource`), so the language files and Iris's GUI textures load.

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

## Shader packs (Iris, Dec 2026)

Celeritas's Iris fork (Oculus / Iris 1.7, LGPL-3.0) is in `java/net/irisshaders/**` and `java/kroppeb/**`, with its
76 mixins under `mixins/net/irisshaders/**` (reference only, not compiled). It goes into `celeritas.jar`, never into
Nelian's obfuscated jar. Never take code from upstream Iris after its licence change, nor from Sodium 0.6+/0.5.12+.

- Source: Stonecutter output for **26.1.2-neoforge** (`./gradlew -Pceleritas_target_versions=26.1.2
  :modern:26.1.2-neoforge:stonecutterGenerate` in the Celeritas checkout), not the 1.21.11 output: its `<26.1`
  branches are 1.20/1.21.1 code, while 1.21.11's render API is close to 26.1. Then fixed for 1.21.11:
  GUI names (`GuiGraphicsExtractor` → `GuiGraphics`, `extract*` → `render*`), 1.21.11 render pipeline names
  (`IrisPipelines`), `LightTexture`/`FogRenderer.celeritasFogData`, no `CardinalLighting`, no NeoForge events
  (`pipeline/LevelStageEvents` is called from patches), no F3 entries (`IrisDebugEntries` removed).
- Accessor mixins became public Minecraft members (`GlStateManager` state classes, `GlRenderPass` fields,
  `SpriteContents`, `TextureAtlas.texturesByName`, `RenderType.state`, ...). Interface mixins became
  `implements` on the Minecraft class (`RenderTarget` → `Blaze3dRenderTargetExt`, `GlStateManager.BooleanState` →
  `BooleanStateExtended`, `TextureAtlas` → `TextureAtlasExtension`) or a cast with a fallback
  (`IrisItemLightProvider.DEFAULT`, `IrisModelPart`, biome category cache in `BiomeUniforms`,
  `DerivedPipeline` dropped: 1.21.11 has no `RenderPipeline.toBuilder`).
- All other mixins: one-line calls from Minecraft's source into
  `java/net/irisshaders/iris/nelian/IrisHooks.java` (each method names the mixin it replaces). Every hook is a no-op
  while no pack pipeline is active, so shaders off renders as before. Patched: Options (init, cloud override),
  RenderSystem.initRenderer, Minecraft (dimension tracking, render scale), GameRenderer (frame timing, projection,
  bobbing in the model view, vanilla hand skipped, night-vision null check), ItemInHandRenderer, LevelRenderer
  (`iris_begin` frame pass with shadows, end of level, phases, frustum, depth for the late debug pass, Fabulous off),
  FeatureRenderDispatcher (entities/particles phases), SkyRenderer (phases, sun/moon toggles, sun path tilt),
  ClientLevelData (horizon), FogRenderer, LightTexture (darkness), Gui (vignette), WeatherEffectRenderer,
  ScreenEffectRenderer, EntityRenderDispatcher (vanilla shadows), GlCommandEncoder (pack programs and gbuffers per
  draw, mesh format, tessellation), GlStateManager (128 texture units, texture info cache), TextureAtlas /
  TextureManager / AbstractTexture (PBR atlases), Biome/Biomes (rainfall, `BIOME_*` defines).
  `ShaderChunkRenderer` (common) takes the pack's terrain programs (was `MixinShaderChunkRenderer`); the renderer's
  `//? if shaders` blocks are switched on.
- Libraries bundled into `celeritas.jar` (as Celeritas does): `org.taumc:glsl-transformation-lib` (fat, from
  maven.taumc.org) and `org.anarres:jcpp` 1.4.14 (Apache-2.0).
- Packs: `<gameDir>/shaderpacks` (1.21: `%AppData%\Microsoft\Game\Nelian\minecraft-1.21\shaderpacks`), settings in
  `<gameDir>/config/embeddium-shaders.properties` (`shaderPack=`, `enableShaders=`). UI: Video Settings → Renderer →
  "Shader Packs..." (`client/Nelian/gui/GuiShaderPacks`, dev `NELIAN_DEV_SCREEN=shaders`); "Pack Options..." opens
  Iris's own screen for the pack's options. Iris's key bindings (R reload, K toggle, O screen) are not registered.
- OptiFine's options for every pack (24 Dec 2026, the right column of `GuiShaderPacks`): `IrisVideoSettings.normalMap`,
  `specularMap`, `shadowQuality`, `handDepth`, `oldHandLight`, `oldLighting` (the last two null = the pack decides), saved in
  the same properties file and applied when the pack is reloaded. Used in `StandardMacros` (`MC_NORMAL_MAP`,
  `MC_SPECULAR_MAP`, `MC_SHADOW_QUALITY`, `MC_HAND_DEPTH`), `IrisRenderingPipeline.onBindAlbedoTexture`,
  `PackShadowDirectives.getResolution`, `HandRenderer.depth` and `PackDirectives`. Render Quality and Upscaling there are
  Iris's own render scale. `Iris.reload()` reads the file again: save the config before calling it.
- Tested 3 Dec 2026 with Complementary Reimagined r5.10.1 (`./gradlew runclient`, `NELIAN_DEV_SHOT`).
- Fixed 22 Dec 2026: `HorizonRenderer.PIPELINE` needs `withDepthWrite(false)` (terrain more than 16 blocks below the
  camera, and the clouds, were hidden by the horizon's bottom plane). Name tags: the GLYPH `ShaderKey`s use the text
  format without entity data, so `IrisHooks.beginNameTags/endNameTags` give `iris_Entity` a constant NAME_TAG id
  (packs drew them black).
- `LateDriverScanner.onContextInitialized` (NVIDIA threaded optimization workaround) is called from
  `CeleritasHooks.preRender` on the first frame.

Not ported (yet), so packs lose these: per-entity / block-entity / item ids for entities (`entity_render_context/*`,
`MixinSubmits`), the extended vertex format for immediate geometry (`MixinBufferBuilder`, `MixinBufferSource`,
`MixinRenderType`, `MixinBlockFeatureRenderer`: entities get no `at_tangent`/`mc_Entity`/`mc_midTexCoord`),
`SubmitNodeCollection` block-entity render type wrap, animated PBR sprites and custom mipmaps (`MixinSpriteContents`),
the PBR-suffix filter (`MixinDirectoryLister`), `BlockStateBase` AO level, system report, the
end portal / beacon shadow tweaks, particle ordering, `HudHideable` screens, and the DH (Distant Horizons) frustum.
1.21.11 draws all features in one call, so the hand has no separate translucent pass and translucent entities are
drawn before the pack's deferred passes.
