# Multi-Target Generator (MCreator Java plugin)

Builds one MCreator mod for several Minecraft versions and mod loaders from a single workspace. It uses only the generators you have installed, so a new target needs no code change.

Works with **MCreator 2026.3 only** (build 2026.3.49611).

> **Heavy work in progress (version 0.1.0-wip).** This plugin is early and can contain bugs. It creates extra folders and files in your workspace (see "What it writes"), and builds with generators and Gradle setups that MCreator does not officially combine like this. **Back up your workspace before you use it**, and do not rely on it for a mod you cannot rebuild. Please report problems.

> **Warning: untested targets.** Only NeoForge 26.3 and NeoForge 1.21.1 were tested, and only by the developer on one machine. The plugin is not tested with other versions or mod loaders and will probably not work with any target version or mod loader that MCreator does not support natively (for example third-party generators such as Fabric). Targets with very different code or Gradle setups can fail to generate, fail to build or build jars that crash in game. The same goes for other MCreator plugins that add procedures, Blockly blocks, mod elements or templates for one specific Minecraft version or mod loader: they exist only for the generators they were made for, the coverage check cannot judge blocks it does not know, so such elements can fail the build of the other targets or be skipped.

## How it works

- Your workspace keeps its normal generator. This is the **primary target**, and you edit it as usual.
- Each additional target gets a **shadow workspace** in `<workspace>/.mcreator/multitarget/<generator>/`. It is a copy of your workspace with the target's own generator, and it builds with that generator's own Gradle base.
- Shadows live inside `.mcreator/`, so local history and shareable ZIP exports skip them.
- Elements a target cannot generate are skipped with a warning. They never stop the other targets.
- Where a target does not allow a value, it changes it (for example a recipe type). The plugin lists every changed value.

## Menu: Multi-Target

| Item | What it does |
|------|--------------|
| Choose targets... | Pick the additional generators (only installed ones are offered) |
| Coverage matrix... | Shows which element supports which target. Untick an element to leave it out of one target |
| Generate selected targets | Creates or refreshes every shadow and reports skipped, failed and changed elements |
| Build all targets | Builds the primary, then each shadow. The jars go to `<workspace>/build/multi/<modid>-<version>-<generator>.jar` |
| Target status... | Shows per target if its code is current, the last generate and build result, and the override file count |
| Code overrides | "Edit generated file of a target..." copies the target's own generated file into its override folder and opens it in the code editor. The other entries open the override folder |
| Run client on / Run server and client on | Starts one target. Output goes to MCreator's normal Gradle console |
| Stop running target | Cancels the running target |

Only one target runs at a time. The first run of a target downloads its dependencies, as in any MCreator workspace. A server run asks for the Minecraft EULA once per target.

## Custom code per target

Files in `<workspace>/multitarget-overrides/<generator>/` mirror the workspace root, for example `src/main/java/com/example/Util.java`. They are copied over that target's shadow after generation, so they replace the generated file for that target only. Gradle base files are never overwritten.

The dialog groups the generated files by the mod element MCreator made them for (for example the item class and its model JSON), then the workspace base files and other files. To start from the right version of a file, use Multi-Target > Code overrides > Edit generated file of a target.... It copies the file generated for that target (not the primary's) into the override folder and opens it. Do not copy a file from the primary's `src/`, because it may use code the other target does not have.

## Install

1. Run `./gradlew jar`.
2. Copy `build/libs/multi-target-generator.zip` into MCreator's plugins folder, or load it through MCreator's plugin manager.
3. Enable Java plugins in MCreator preferences, or the plugin will not load.
4. Restart MCreator and open a mod workspace. The Multi-Target menu appears when the workspace generator is a code target.

## Known limits

- Debug client is not available for additional targets, only the primary.
- Code-locked elements are not carried over to other targets. Supply their code with an override file.
- Spigot and Paper generators, data packs, resource packs and add-ons are not offered as targets.
- A Fabric generator (a third-party plugin) was not tested because it is not installed on the development machine.
- Menu entries beyond the target dialog have been tested in code, not by hand in a window yet.

## Development

Create `gradle.properties` with:

```
mcreator_path=<path to the MCreator 2026.3 source folder>
org.gradle.java.installations.paths=<path to the JetBrains runtime JDK that ships with MCreator>
```

* `runMCreatorWithPlugin`: run MCreator with the plugin loaded
* `test`: unit and integration tests. They reuse MCreator's own test setup and generate real workspaces, so a full run takes several minutes.

The design notes are kept outside this repository.

## What it writes

| What | Where | When |
|---|---|---|
| Selected targets and switched-off marks | The workspace file, as metadata | When you save Choose targets or the Coverage matrix |
| Shadow workspaces (Gradle caches, builds, worlds) | `<workspace>/.mcreator/multitarget/` | Generate, Build all, running another target |
| Built jars | `<workspace>/build/multi/` | Build all targets |
| Override files | `<workspace>/multitarget-overrides/` | When you use Code overrides |

Opening a workspace with the plugin installed changes nothing. Unticking a target deletes none of these files. Delete the shadow folder yourself to free space. Without the plugin the metadata is ignored.

## Reporting problems

Say which MCreator build, which targets (for example NeoForge 26.3 plus 1.21.1), which menu item you used, and copy the Gradle console output or the log in `~/.mcreator/logs/`.
