# Multi-Target Generator: how to use it

> **Heavy work in progress (0.1.0-wip).** Back up your workspace first.
>
> **Warning: tested with two targets only.** The plugin works with any generator that is installed in your MCreator, but it was only tested with NeoForge 26.3 and NeoForge 1.21.1. Every other version or mod loader, especially generators from third-party plugins such as Fabric, is untested and may fail. The same applies to elements added by other plugins for one specific version or loader. See the README for details.

## The idea in one minute

- You keep editing your mod the normal way. The generator your workspace uses is the **primary target**.
- You pick **additional targets** (other Minecraft versions or mod loaders) from the generators installed in your MCreator.
- For each additional target the plugin makes a **shadow workspace**: a copy of your workspace that uses that target's own generator. It generates, builds and runs from there.
- **Never edit files inside a shadow.** They are replaced every time you generate. Edit the mod in your normal workspace, or use code overrides (below).

## Requirements

- MCreator 2026.3 (build 2026.3.49611)
- Java plugins enabled in MCreator's preferences (restart after changing)
- At least two installed generators, for example NeoForge 26.3 and NeoForge 1.21.1. Other generators come from plugins you install into MCreator yourself.
- Free disk space and time. Each target has its own Gradle caches, build folder and run folder, and the first build of a target downloads a lot.

## Install

1. Download `multi-target-generator.zip`.
2. Put it into MCreator's plugin folder, or load it with the plugin manager, and restart MCreator.
3. Open a **mod workspace** (not a resource pack, data pack or add-on). A **Multi-Target** menu appears in the menu bar.

Opening a workspace with the plugin installed changes nothing. The plugin only writes when you use one of its menu items.

## First setup, step by step

1. Open your mod workspace and save it (Ctrl+S).
2. **Multi-Target > Choose targets...** and tick the extra targets, for example NeoForge 1.21.1. The primary is not listed. Press **Save**.
3. **Multi-Target > Coverage matrix...** to see which of your elements each target supports.
   - A greyed cell means that target cannot generate the element. Hover it to read why.
   - Untick a cell to leave an element out of one target on purpose. Press **Save**.
4. **Multi-Target > Generate selected targets.** Wait for the summary dialog. The first time is slow because of the Gradle download.
5. Read the summary. It lists elements that were skipped, failed, or had **values changed** because the target does not allow them (for example a recipe type). The primary's values are the source, so the target changes only what it must.
6. **Multi-Target > Build all targets.** The primary builds the normal MCreator way, then each extra target. The jars appear in `<workspace>/build/multi/` named `<modid>-<version>-<generator>.jar`.

## Day-to-day work

1. Edit your mod in the primary workspace as usual.
2. Save, then run **Generate selected targets** (or **Build all targets**, which generates first).
3. Check **Multi-Target > Target status...** if you are unsure what is current:
   - **Up to date**, **Out of date** or **Not generated** per target
   - the last generate and build result (kept only until you close MCreator)
   - how many override files each target has

## Running a target

- **Multi-Target > Run client on** and **Run server and client on** list the primary first, then the other targets.
- The primary uses MCreator's normal run buttons. Other targets run from their own shadow, with output in MCreator's normal Gradle console.
- If your workspace changed since the target was generated, it is generated again before it starts.
- A server run asks for the Minecraft EULA once per target, because every target has its own `run/` folder.
- **Only one task runs at a time.** If you start generate, build or run while another is working, you get a dialog saying so. Use **Stop running target** to end a run.
- Debug client is not available for other targets.

## Code overrides: a different file for one target

Use this when one target needs different code, for example another stack size or an API that only exists in one version.

1. Generate the target first.
2. **Multi-Target > Code overrides > Edit generated file of a target...**
3. Pick the target. The tree groups the generated files by the mod element they belong to, then workspace base files and other files. Use the search box to filter.
4. Select a file and press **Edit** (or double-click). The plugin copies **that target's own version** of the file into the override folder and opens it in the code editor.
5. Change it and save. Run **Generate selected targets** or **Build all targets**. Your file now replaces the generated one **for that target only**.

Things to know:
- The override folder is `<workspace>/multitarget-overrides/<generator>/`. Paths inside mirror the workspace, for example `src/main/java/...`.
- **Do not copy a file from the primary's `src/`.** It may use code the other target does not have, and the build fails with errors such as "cannot find symbol". Always start from the dialog.
- Files marked "(override)" already have an override. **Remove override** deletes it and the folders it leaves empty. The generated file is used again after the next generate.
- Overrides are applied after generation, so they always win. If the primary's element changes later, your override does not follow it. Check the override again after big changes.
- Gradle base files such as `build.gradle` cannot be overridden.
- Elements whose code you locked in MCreator are not carried to other targets. Provide their code with an override instead.

## What gets written where

| What | Where | When |
|---|---|---|
| Selected targets and switched-off marks | The workspace file, as metadata | You save Choose targets or the Coverage matrix |
| Shadow workspaces (Gradle caches, builds, worlds) | `<workspace>/.mcreator/multitarget/<generator>/` | Generate, Build all, running another target |
| Built jars | `<workspace>/build/multi/` | Build all targets |
| Override files | `<workspace>/multitarget-overrides/` | You use Code overrides |

MCreator's local history and shareable ZIP exports skip `.mcreator/`, so shadows are not shared. The override folder is a normal workspace folder, so it is included in exports.

Unticking a target in Choose targets does **not** delete anything. To free space, delete `.mcreator/multitarget/<generator>/` yourself.

## When something goes wrong

| What you see | What it means | What to do |
|---|---|---|
| "Another Multi-Target task ... is still working" | Generate, build or run is already active | Wait, or use Stop running target |
| Build popup: "Compile error: File.java:12 ..." | The target's code does not compile | Read the Gradle console. If the file is one of your overrides, start again from the dialog. If not, switch the element off for that target in the matrix |
| An element is listed as unsupported or failed | The target has no such element, or a value is not allowed | Switch it off for that target, or change the element so both targets accept it |
| "Changed values" in the summary | The target replaced a value it does not allow | Check the list. The primary keeps its own values |
| Build says a Java version is missing | The target needs a different Java | Let MCreator download it on the first build, then try again |
| Target seems stuck or broken | Shadow caches may be damaged | Close MCreator, delete `.mcreator/multitarget/<generator>/`, then generate again |
| Menu is missing | The workspace is not a mod workspace, or Java plugins are off | Enable Java plugins in preferences and restart |
| Another plugin's procedures or blocks fail on a target | That plugin is made for one version or loader | Switch the element off for the other targets |

## Known limits

- Only NeoForge 26.3 and 1.21.1 were tested. Fabric was never tested (no generator was available).
- No debug client for extra targets.
- No per-target element editing yet. Only whole files can be overridden.
- Spigot, Paper, data packs, resource packs and add-ons are not offered as targets.
- Elements from other plugins that target one specific version or loader can fail or be skipped on the others.

## Reporting a problem

Say which MCreator build and which targets you used, which menu item, and what you expected. Add the Gradle console output and, if you can, the newest log from `C:\Users\<you>\.mcreator\logs\`.
