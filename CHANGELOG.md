# Changelog

## 0.1.0-wip

First public version. Heavy work in progress, can contain bugs.

Warning: only NeoForge 26.3 and 1.21.1 were tested. Other versions and mod loaders are untested and will probably not work if MCreator does not support them natively. Elements from other plugins that are made for one specific version or mod loader (procedures, Blockly blocks, templates) can fail the other targets.

- Choose additional targets from the installed generators.
- Shadow workspace per target, generated with that target's own generator.
- Coverage matrix with per-element target checkboxes. Unsupported elements are skipped with a warning.
- Generate, Build all (jars in `build/multi/`), Run client and server per target, Target status.
- Code overrides per target, with a file dialog grouped by mod element.
- Tested by hand with NeoForge 26.3 and 1.21.1.

Not done: debug client for other targets, preferences entry, Fabric (no Fabric generator was tested but it should work out of the box).
