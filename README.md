# Nelian Client 1.21 (source)

Nelian Client for Minecraft 1.21.11, built on [MCP-Reborn](https://github.com/Hexeption/MCP-Reborn) (Mojang
mappings). This folder does **not** contain Minecraft's code: `gradlew setup` decompiles it, then Nelian's
changes are applied from `patches/`.

| Folder | What | Licence |
|---|---|---|
| `patches/` | one unified diff per changed Minecraft file | see the repository `LICENSE` |
| `src/nelian/` | Nelian's own code (`client.Nelian`) and assets | see the repository `LICENSE` |
| `celeritas/` | the Celeritas renderer (Embeddium/Sodium 0.5 + Oculus fork), changed for Nelian | **LGPL-3.0** (`celeritas/COPYING.LESSER`) |
| `tools/` | patch tool, build script, ProGuard config | see the repository `LICENSE` |
| everything else | MCP-Reborn's Gradle project | `MCP-License` |

## Build

Needs JDK 21 and Python 3.

```
./gradlew setup                         # decompile Minecraft 1.21.11 into src/main/java
python tools/nelian_patches.py apply    # apply Nelian's patches
./gradlew runClient                     # run (dev mode, --betaenv)
./gradlew nelianJar celeritasJar        # build/nelian/Nelian-1.21.jar + build/nelian/celeritas.jar
```

`python tools/nelian_patches.py make` writes `patches/` back after changing Minecraft files.
`PORTING.md` lists every hook and how to port to another Minecraft version; `celeritas/README.md` describes
the renderer, how its source was made and how it is packaged.

The Firebase address and key of the badge/cosmetics service are not in the repository
(`@NELIAN_FIREBASE_URL@`, `@NELIAN_FIREBASE_KEY@` in `BadgeManager`); without them badges and cosmetics
sync are off.
