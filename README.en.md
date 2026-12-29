[简体中文](README.md) | [English](README.en.md)

# LogiTech 1.12.2 Bridge

**LogiTech 1.12.2 Bridge** is an independent Java 8 rewrite of matl114's LogiTech addon (Build 3, commit `51ee3a5`), restoring its early production chain on the **Slimefun 1.12.2 Bridge** core for Paper/Spigot 1.12.2. It is not a full equivalent port. It currently defines 29 `LOGITECH_`-prefixed entries (three energy-consuming machines and one generator) in two guide groups, "基础材料" and "基础机器" (basic materials and basic machines), and implements the logic gate, boolean generator, logic reactor, abstract ingot / chip / plate, the BUG crafter, and the void quantum generator → paradox → digitizer branch. Later content is not implemented, and unfinished machines are not registered as placeholders.

## What Works

All entries below use the `LOGITECH_` prefix; the trailing underscore in the True/False IDs is part of the ID.

- **Logic gate**: crafted in the enhanced crafting table, three per craft. It is the consumable used by the logic reactor.
- **Boolean generator**: put one matching item in each of the four corner slots (1, 19, 7, 25) to produce 3 True; four pairwise-different items produce 3 False. True and False are unstackable custom potion bottles, with True glowing and False not. Each slot consumes up to `min(count, 53)` items; products appear in the middle column at 4, 13 and 22. 5 J per tick, 100 J capacity, 6 ticks.
- **Logic reactor**: place booleans in the top row (1, 3, 5, 7) and bottom row (37, 39, 41, 43), a logic gate in slot 20, and click slot 13 to start. All four top/bottom pairs equal → Logic; one pair different → Unique; two or three pairs different → Existence; four pairs different → No Logic. Each batch consumes one logic gate and clears all eight boolean slots, including whole stacks; slot 24 outputs one result. 400 J per tick, 4000 J capacity, 3 ticks. Switching it off mid-batch loses the batch. All four reactor recipes (0, 1, 2 and 4 differing pairs) are registered.
- **Abstract ingot, chip ingot and plate**: made in the smeltery; a `REDSTONE_ENGINE` recipe is also available in the enhanced crafting table. Some of these parts have uses in later content that has not been ported.
- **BUG crafter (quick workbench)**: click "版本与说明" on the left side of the boolean generator and claim the white BUG from the random slot in the menu that opens; craft the BUG crafter in the enhanced crafting table. Its left 6×6 grid is ordered. The right side highlights every recipe currently craftable; left-click to select a recipe, Shift+left-click to craft in batches, or use the centre button. Slot 26 is the main output and 52/53 are overflow. Each batch costs 700 J (100 J per tick × 7 ticks), with a 10000 J buffer; right-clicking an icon previews the full 6×6 recipe. All 13 `bench.txt` recipes are registered: the void quantum generator, the digitizer core, and `MATL114`, `LBOOLIZER`, `LENGINE`, `LFIELD`, `LMOTOR`, `LSCHEDULER`, `LIOPORT`, `LCRAFT`, `WORLD_FEAT`, `NETHER_FEAT` and `END_FEAT`.
- **Void quantum generator → paradox → digitizer core**: craft the void quantum generator from its preview in the BUG crafter and place it next to its own energy regulator; it needs no fuel. Slot 0 shows the stored charge, slots 1–8 are outputs that cargo can extract. Every grid tick it contributes a uniform random −180 to +180 J swing, with a 2333 J buffer. When `1000 < charge < 1145`, it produces 1 paradox and clears the buffer. Negative swings mean it may affect other devices when attached to a main grid. With 4 paradox, 4 Unique, 8 Logic Engine Forcefield, 8 logic gates and 12 booleanizers, the digitizer core can be crafted in the BUG crafter. Later digitalizer machines are not connected.

## Requirements

- Paper or Spigot 1.12.2.
- Java 8.
- A Slimefun 1.12.2 Bridge core from the same release family.
- No separate CS-CoreLib, original LogiTech or GuizhanLib plugin is needed at runtime; the core supplies the legacy CSCoreLib menus, Config and protection compatibility classes.

## Installation

1. Put the Slimefun 1.12.2 Bridge core jar and `LogiTech-Bridge.1.jar` into the server's `plugins/` directory.
2. Restart the server. The log line "逻辑工艺：已定义 29 个条目" confirms that all entries were defined.

## Building from Source

The build machine needs JDK 8 and Python 3.

```bash
git clone https://github.com/Cham114/slimefun-1.12.2-bridge.git slimefun-work
git clone <this repository URL> slimefun-work/addons/LogiTech
cd slimefun-work/core
python build.py --addons --test
```

`build.py` compiles every addon present under `addons/`; with only this addon present, it builds the core plus this addon. The output is `core/dist/LogiTech-Bridge.1.jar`, with the core jar in the same directory.

## Usage and Test Checklist

Slot numbers are 0-based, times are Slimefun ticks, and IDs omit the `LOGITECH_` prefix.

1. **Setup**: craft the logic gate, boolean generator and logic reactor in the enhanced crafting table and connect them to an energy network.
2. **Boolean generator**: put one cobblestone in each corner and expect 3 True; use stone, dirt, cobblestone and sand for 3 False. Check that only one item is taken per slot and that True glows while False does not.
3. **Logic reactor**: fill both boolean rows, add a logic gate, and start it via slot 13. Build cases with 0, 1, 2 or 3, and 4 differing pairs and confirm Logic, Unique, Existence and No Logic; verify that exactly one logic gate is consumed and all eight boolean slots are cleared. PORT.md records no in-server verification of the logic reactor.
4. **Smeltery**: make the abstract ingot, chip ingot and plate, and verify the enhanced-table `REDSTONE_ENGINE` recipe.
5. **BUG crafter**: claim a BUG and craft the crafter. Place recipes such as `MATL114` and check recipe highlighting, right-click preview, single and batch crafting, and the messages for low power or a full output.
6. **Void quantum generator**: attach it to an energy regulator and watch the buffer swing between −180 and +180 J. With the regulator disconnected, set the charge to 1000, 1001, 1144 and 1145 J via a test endpoint and run a machine tick; only 1001 and 1144 should produce one paradox and reset to zero. Also check cargo extraction and the full-output case.
7. **Regression edges**: power loss and recovery, reloads, fast clicking, breaking and drops, and batch ingredient consumption still need testing on a real server.

## Repository Layout

- `src/main/java/dev/logitech/`: plugin entry point, item and recipe registration, and the logic reactor, boolean generator, BUG crafter and void quantum generator implementations.
- `src/main/resources/plugin.yml`, `bench.txt`: plugin declaration and the 13 workbench recipes on the 6×6 grid.
- `PORT.md`: port scope, differences from the original, and detailed verification notes.
- `extract.py`: a development-time recipe extraction and read-only comparison tool; it is not used at runtime.

## Scope and Limitations

- This is a **partial port**, not a full equivalent of the original addon. Not covered: later advanced machines, other generators, other uses of paradox, ores and multiblocks, chip programming, storage/space, stacks, networks, tools and equipment, entities, research, the original menu system, original commands and scripts, third-party addon integration, the original config format and legacy save migration.
- Only the early production chain and the quantum power branch described above are implemented; unfinished machines are not registered as placeholders.
- Some 1.12 material fallbacks are used (for example, skull machines become solid blocks and `BATTERY` replaces a missing `ENERGY_CONNECTOR`); booleans are represented as unstackable custom potion bottles.
- The repository contains no automated tests. The workbench recipe data was compared read-only against the original with `extract.py` and returned `OK 13`; that is a data check, not an in-server test. In-game grids, fast clicking, cargo, power-loss recovery and restarts still need real-server testing. See [PORT.md](PORT.md) for details.

## Core Repository

Slimefun 1.12.2 Bridge core: <https://github.com/Cham114/slimefun-1.12.2-bridge>
