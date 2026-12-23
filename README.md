# Nelian Client source

Nelian Client is built on Minecraft 1.8.9 (MCP 9.19) with OptiFine HD U M6 pre2.
Minecraft's and OptiFine's code can't be shared, so this folder only holds what Nelian wrote
and the changes Nelian made to the game. Gradle downloads a decompiled MCP 1.8.9 + OptiFine
workspace and applies them on top.

| Folder | What it is |
|---|---|
| `src/Nelian/` | Nelian's own code (package `client.Nelian`) |
| `src/java/` | Other files Nelian added to vanilla packages |
| `src/resources/` | Nelian's own assets (icons, shaders, cosmetics, logo) |
| `patches/` | Changes to Minecraft/OptiFine files, one unified diff per file. `removed.txt` lists deleted files. |
| `buildSrc/` | The setup / patch tool |
| `Overlay/` | Makes the published file: Nelian's own files and patches, without Minecraft (both clients) |

The base is [dxxxxy/mcp1.8.9op](https://github.com/dxxxxy/mcp1.8.9op) (folder `op`) at the commit pinned in
`gradle.properties`. It is downloaded once into `.gradle/nelian/`.

## Requirements

- JDK 17 or newer to run Gradle (`JAVA_HOME`)
- JDK 8 for compiling and running the game. If none is installed, Gradle downloads one.

## Building

```bash
./gradlew setup        # download the base, apply patches, copy Nelian's files -> work/
./gradlew build        # compile; the jar is build/libs/Nelian.jar
./gradlew runClient    # start the game (offline; -Pusername=Name to pick a name)
```

`runClient` needs Minecraft's sounds and languages. They are downloaded into `.gradle/nelian/assets`
the first time; `-Pnelian.assetsDir=<.minecraft/assets>` uses an existing folder instead.
The launcher check is skipped with `--betaenv`, so the game starts without Nelian Launcher.

`work/` is the complete source tree. Open it in your IDE (IntelliJ: open this folder as a Gradle
project; Eclipse: `./gradlew eclipse`, then import).

## Making changes

1. Edit files in `work/`.
2. `./gradlew rebuildPatches` writes your changes back into `patches/` and `src/`.
3. Commit `patches/` and `src/`. `work/` is not committed.

`setup` refuses to overwrite `work/` if it has changes that were not saved with `rebuildPatches`
(`-Pforce` overwrites anyway).

New files go to `src/Nelian/` (under `client/Nelian/`), `src/java/` (other `.java` files) or
`src/resources/`. A file copied from Minecraft and then changed (like `client/Nelian/Render/venom/RenderGlobal.java`)
is stored as a patch whose `---` line names the original file.

## Secrets

Some values are not stored in the repository. The source contains placeholders like
`@NELIAN_FIREBASE_URL@`. Create `secrets.properties` (ignored by git) next to `build.gradle`:

```properties
NELIAN_FIREBASE_URL=https://...
NELIAN_FIREBASE_KEY=...
```

`setup` puts the values into `work/`, and `rebuildPatches` turns them back into placeholders.
Without the file the client still builds, but badges and cosmetics sync won't work.

## The published file

Since 4.7.24 the released client is `Nelian-overlay.jar`: Nelian's files plus patches for Minecraft's classes and
assets. Nelian Launcher (8.2 and newer) takes Minecraft from your computer or from Mojang and applies them there; the
code that does it (`Overlay/src/nelian/overlay`) is inside the file. `Overlay/make-overlay.sh` makes and checks it from a
complete jar; the settings it needs are at the top of the script.

## Not included

Textures, sounds and other assets that come from Minecraft or from resource packs are not included.
The built client uses the vanilla 1.8.9 / OptiFine assets for those.
