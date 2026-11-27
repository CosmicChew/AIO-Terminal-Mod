# Build & Release History

## Summary of Releases

| Version | Date | Environment | Git Tag / Commit | Artifact Path | SHA-256 Checksum | CurseForge Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **1.0.5** | 2026-11-27 | NeoForge 26.1.2 / MC 1.21.4 / Java 25 | `v1.0.5` | `releases/terminalmod-1.0.5.jar` | `605622923A2CC173C12A8FE05A16B86E7C6655ECC58FCE3C1BA0D5C1A40F9B59` | **Pending Upload** |
| **1.0.4** | 2026-11-27 | NeoForge 26.1.2 / MC 1.21.4 / Java 25 | `v1.0.4` | `releases/terminalmod-1.0.4.jar` | *Archived* | Superseded |
| **1.0.3** | 2026-11-26 | NeoForge 26.1.2 / MC 1.21.4 / Java 25 | `v1.0.3` | `releases/terminalmod-1.0.3.jar` | *Archived* | Rejected / Deleted |
| **1.0.2** | 2026-11-25 | NeoForge 26.1.2 / MC 1.21.4 / Java 25 | `v1.0.2` | `releases/terminalmod-1.0.2.jar` | *Archived* | Approved |
| **1.0.1** | 2026-11-24 | NeoForge 26.1.2 / MC 1.21.4 / Java 25 | `v1.0.1` | `releases/terminalmod-1.0.1.jar` | *Archived* | Approved |
| **1.0.0** | 2026-11-20 | NeoForge 26.1.2 / MC 1.21.4 / Java 25 | `v1.0.0` | `releases/terminalmod-1.0.0.jar` | *Archived* | Approved |

---

## Release 1.0.5 Details

- **Release Date**: November 27, 2026
- **Target Platform**: NeoForge 26.1.2 (Minecraft 1.21.4)
- **Java Version**: Eclipse Adoptium OpenJDK 25 (Temurin 25.0.1+8)
- **Artifact**: `releases/terminalmod-1.0.5.jar`
- **SHA-256 Checksum**: `605622923A2CC173C12A8FE05A16B86E7C6655ECC58FCE3C1BA0D5C1A40F9B59`
- **Git Tag**: `v1.0.5`
- **CurseForge Status**: Pending Upload

### New Features & Improvements

1. **Server Command to Fill Held Fluid Tank (`/terminalmod filltank <fluid>`)**:
   - Registered under `/terminalmod filltank <fluid>`, `/aioterminal filltank <fluid>`, and top-level `/filltank <fluid>`.
   - Requires Operator permission level 2 (`hasPermission(2)`).
   - Dynamic tab-completion and suggestion provider registered against all non-empty fluids in `BuiltInRegistries.FLUID`.
   - Validates that the executing player is holding a recognized `terminalmod` fluid tank item or block (`FluidTankItem`, `TankValveItem`, `FluidTankBlock`, `TankValveBlock`, or any item with `ModDataComponents.STORED_FLUID` / item fluid capability).
   - Instantly fills held tank to maximum capacity (20,000 mB) with the selected fluid, serializing to both `ModDataComponents.STORED_FLUID` and `DataComponents.CUSTOM_DATA` (`LockedFluid`, `StoredAmount`) as well as the item fluid capability handler.
   - Provides clear error and success chat messages with localized fluid names, registry IDs, and volumes.

2. **Creative Energy Cell (`creative_energy_cell`)**:
   - Added `CreativeEnergyCellBlock`, `CreativeEnergyCellBlockEntity`, and `CreativeEnergyCellItem`.
   - Infinite power block providing maximum extractable energy (`Long.MAX_VALUE` / `Integer.MAX_VALUE` FE) without ever depleting its internal buffer.
   - Active pushing: Actively discovers and injects unlimited FE into adjacent energy-accepting blocks, conduits, and machines across all 6 block faces every tick.
   - Creative tab integration: Registered exclusively under `ModCreativeTabs.TERMINAL_TAB` directly after the tiered Energy Cell; no crafting or survival recipes.
   - Custom block & item textures featuring distinctive purple/magenta border styling (`#FF78FF`, `#D728FF`, `#8214B4`) sampled from creative terminal and drives, with full blockstates, block models (`creative_energy_cell_level_0` through `level_4`), and item model.
   - Localized item name and hover tooltip indicating "Infinite FE" capacity and "Unlimited FE/t" transfer rate.

3. **Modular Agriculture & System Refinements**:
   - Removed Pitcher Pod farm module, farm chip, recipes, models, and socket references, establishing 28 clean dedicated agriculture bays (19 crops/fungi + 9 forest trees).
   - Preserved per-`FarmType` isolated 9x9 plot grids and growth stage memory.
   - Fixed Torchflower blockstate age bound checking (valid ages: 0 and 1) to prevent `IllegalArgumentException` ticking block entity crashes.
   - Shift-click item duplication bug resolved: strictly subtracts transferred items from the source slot stack in `TerminalMenu.quickMoveStack`.
   - Applied Terminal Logistics (ATL) root advancement tab background texture resolved to valid block texture (`terminalmod:block/terminal_block_bottom`).
   - Fixed generator, multiblock tank, and energy cell advancement loading criteria.
