# Changelog

## 0.1.0-wip

First public version. Heavy work in progress, can contain bugs.

Warning: tested with two targets only. The plugin works with any generator that is installed in your MCreator, but it was only tested with NeoForge 26.3 and NeoForge 1.21.1, on one machine. Every other Minecraft version or mod loader is untested and may fail to generate, fail to build, or produce jars that crash in game. This is most likely for generators that come from third-party plugins (for example a Fabric generator). The same applies to mod elements, procedures, Blockly blocks and templates added by other plugins: they may exist only for the generator they were made for, so they can fail the build of the other targets or be skipped.

- Choose additional targets from the installed generators.
- Shadow workspace per target, generated with that target's own generator.
- Coverage matrix with per-element target checkboxes. Unsupported elements are skipped with a warning.
- Generate, Build all (jars in `build/multi/`), Run client and server per target, Target status.
- Code overrides per target, with a file dialog grouped by mod element.
- Tested by hand with NeoForge 26.3 and 1.21.1.

Not done: debug client for other targets, preferences entry, Fabric (no Fabric generator was tested but it should work out of the box).
