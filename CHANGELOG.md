# Changelog

All notable changes to **AIO Terminal** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

---

## [1.0.8] - 2026-12-02

### Added
- **Mob Grinder Canister Durability & Essence Recharging:**
  - Added configurable tiered durability to all sealed Mob Canisters (`stacksTo(1)` with live durability bar & `terminalmod:canister_damage` DataComponent): **750 cycles** for Standard Hostile Mobs (`mobCanisterStandardDurability`), **350 cycles** for Mid-Tier / Nether / High-Value Mobs (`mobCanisterMidTierDurability`), and **75 cycles** for Rare / Boss Mobs (`mobCanisterBossDurability`).
  - Each completed Mob Grinder cycle in `TerminalBlockEntity` consumes 1 durability; at 0 durability canisters become **Depleted** without being destroyed and safely pause grinding.
  - Added Essence recharging to `CompressionMachineBlockEntity`: insert a damaged or depleted `[Mob] Canister` with matching `[Mob] Essence` to restore durability proportionally (`16x` matching Essence = 100%, configurable via `mobCanisterRechargeEssenceCost`) with no new Mob Core, signature drops, or XP required.
  - Updated `MobCanisterItem` hover tooltips, `CompressionMachineScreen` recharge indicators, `TerminalScreen` Mob Grinder durability bar & depleted banner, and the AIO Terminal Guidebook Mob Grinding chapter.
- **Tiered Generators (Copper → Nether Star):**
  - Added 7 new chained generator tiers (`copper_generator`, `iron_generator`, `gold_generator`, `emerald_generator`, `diamond_generator`, `netherite_generator`, `nether_star_generator`) with custom 16×16 pixel-art textures (top, bottom, side, front off, front lit), scaled internal buffers/tanks, `GeneratorTier` GUI styling & 32-bit rate sync, Speed & Efficiency Upgrade support, built-in item Charge Slot, NeoForge 26.1.2 `Energy`/`Fluid`/`Item` capabilities, `WrenchItem`, `NetworkSecurityHelper`, `FtbSecurityCompat`, `Jade` tooltips, and pickaxe tags/loot tables.
  - Copper through Netherite tiers are **Lava-only** (`40,000 mB` / `500 FE/t` / `500K FE` buffer up to `1,280,000 mB` / `25,000 FE/t` / `25M FE` buffer), with `netherite_generator` crafted exclusively in a **Smithing Table** from `diamond_generator` + Netherite Upgrade Smithing Template + `#c:ingots/netherite`.
  - `nether_star_generator` burns `minecraft:nether_star` at `100,000 FE/t` base with a `100,000,000 FE` internal buffer.
- **Tiered Fluid Tanks (Copper → Netherite):**
  - Added 6 new tiered fluid tank blocks & items (`copper_fluid_tank` at `40,000 mB`/block through `netherite_fluid_tank` at `1,280,000 mB`/block) with distinct tier-framed 16×16 translucent pixel-art textures, multipart connected faces, and composite special item fluid rendering.
  - Enforced same-tier multiblock merging (up to `3×3×32`), full `FluidTankRenderer`, `FluidTankItemRenderer`, `TankValveBlockEntity`, `FluidPipeBlockEntity`, `UniversalCableBlockEntity`, `Jade`, `WrenchItem`, `Capabilities.Fluid.BLOCK`, and `copy_components` loot table support (`terminalmod:stored_fluid`, `minecraft:custom_data`).
  - `netherite_fluid_tank` is crafted exclusively in a **Smithing Table** from `diamond_fluid_tank` + Netherite Upgrade Smithing Template + `#c:ingots/netherite`, preserving stored fluid data components.
- **Gold Dust (`terminalmod:gold_dust`):** Added Gold Dust item, texture, model, `#c:dusts/gold` / `#c:dusts` tags, Creative Tab entry, and 1:1 Smelting & Blasting recipes into Gold Ingots.

### Fixed
- **Nested Root Transaction Server Tick Crash (Item Pipes & Attached Storage Networks):**
  - Fixed an `IllegalStateException` server tick crash on Minecraft 26.1.2 / NeoForge when `ItemPipeBlockEntity` opened a root `Transaction` and called into `TerminalBlockEntity`'s `ResourceHandler<ItemResource>`, which previously routed through `IItemHandler.of(...)` / `ItemResourceHandlerAdapter` (`ItemUtil.insertItemReturnRemaining`) and attempted to open a second root `Transaction` on the same thread.
  - Propagated `TransactionContext` through `TerminalBlockEntity` (`itemResourceHandler`, `insertItemInternal`, `divertToAdjacentInventories`), `TerminalMenu` (`canAcceptItem`, `depositItemFromExternal`), and `StorageNetwork` (`insertItemToAttached`, `extractItemFromAttached`), interacting directly with `ResourceHandler<ItemResource>` via nested `Transaction.open(tx)` blocks so commit/rollback semantics are strictly preserved with no item duping or voiding.
  - Fixed additional nested root transaction bugs discovered during the transfer audit in `ItemPipeBlockEntity.flushInternalBuffer` (opening `extTx` as a child of `insTx`), `UniversalCableBlockEntity` (`getItemResourceHandler` -> `routeItemToConsumers` propagating `TransactionContext`), `EnergyCellBlockEntity` (`isValidChargeItem` / `isValidDrainItem` nesting inside active transactions), and `DiskWorkbenchBlockEntity.divertToAdjacent`.
- **Missing Crusher Recipes, JEI Sync & Output Stack Safety (Basic & Induction Crushers):**
  - Added Raw Metal Storage Block crushing recipes using `#c:storage_blocks/raw_*` tags yielding **18 dusts** each: Block of Raw Tin (`18x Tin Dust`), Block of Raw Copper (`18x Copper Dust`), Block of Raw Iron (`18x Iron Dust`), and Block of Raw Gold (`18x Gold Dust`).
  - Added Gold Ore (`#c:ores/gold` -> `2x Gold Dust`) and Raw Gold (`#c:raw_materials/gold` -> `2x Gold Dust`) crushing recipes, and verified Tin Ore (`#c:ores/tin`, including `tin_ore` and `deepslate_tin_ore` -> `2x Tin Dust`) and `#c:storage_blocks/raw_tin` tags.
  - Fixed missing `OnDatapackSyncEvent` recipe sync (`event.sendRecipes(ModRecipeTypes.CRUSHING.get())`) so all Crusher recipes reliably sync to clients and display in JEI on both singleplayer and dedicated servers, updated `CrushingRecipeCategory` tooltips to display per-recipe Basic/Induction durations and pressure costs, hardened output slot capacity checks for 18-dust stacks, and updated the in-game AIO Guidebook Crusher entries.

### Changed
- **Netherite Storage Drives → Smithing Table Only:** Removed all `crafting_shaped` and `*_upgrade.json` recipes for `netherite_disk_drive`, `netherite_fluid_drive`, and `netherite_power_drive`, replacing them exclusively with `minecraft:smithing_transform` recipes (Diamond Drive + Netherite Upgrade Smithing Template + `#c:ingots/netherite`) that preserve 100% of stored items, fluids, partition rules, and FE via Data Component transfer.
- **AIO Terminal Guidebook:** Updated Power & Cables, Fluid Tanks, Getting Started, Disk Workbench, and the interactive Recipe Catalog to document all new generator tiers, fluid tank tiers, and Netherite Smithing Table upgrade rules.
- **Documentation:** Updated `README.md` to version `1.0.8`.

---

## [1.0.7] - 2026-12-02

### Added
- **All The Mods 11 (ATM11 v0.16.0 beta) Compatibility & Cross-Mod Capabilities:**
  - Full plug-and-play NeoForge 26.1.2 capability support for modded items, fluids, and Forge Energy (FE) across Pipes, Multiblock Fluid Tanks, Tank Valves/Pumps, Drive Bays, and the AIO Terminal.
  - Added 7 tiers of **Power Bank Drives** (Copper through Creative) usable in existing Terminal and Drive Bay drive slots with FE/RF/J/AE readout toggle in the Terminal GUI.
- **FTB Teams & FTB Chunks Security Compatibility (`FtbSecurityCompat`):**
  - Added soft-dependency FTB Teams and FTB Chunks ownership and chunk-claim automation hooks so player- and team-owned pipes, tanks, pumps, and Terminal networks operate safely in multiplayer claimed chunks.
- **Native Curios, Jade & JEI Integrations:**
  - Added native **Curios** slot integration, **Jade** HUD tooltips for pipes, tanks, power, and Terminals, and an optional **JEI** Crushing recipe category with Basic Crusher and Induction Crusher catalysts and clickable progress arrows.
- **Modular Mob Grinding System (Hostile Mobs):**
  - **Mob Essence Drops:** Killing vanilla hostile mobs has a 50% base chance (+10% per Looting level) to drop a unique `[Mob] Essence` vial. Rare/mini-boss mobs (Warden, Elder Guardian, Evoker, Ravager, Shulker) have a 100% drop chance yielding 2–4 essence per kill. Drop rates are configurable in `terminalmod-server.toml`.
  - **Essence Chamber:** Combine 64x `[Mob] Essence`, 10x signature mob drops, and 15 XP Levels to craft a `[Mob] Core`.
  - **Compression Machine:** Compress a `[Mob] Core` into an `Empty Canister` to produce a `[Mob] Canister`.
  - **Terminal Integration:** Install the `Mob Grind Module` in the Terminal's Left Rail and slot a `[Mob] Canister` to unlock that mob's dedicated Right Rail Grinder, rolling its standard vanilla RNG loot table directly into Terminal storage.
- **Tin Ore, Basic Crusher & Induction Crusher:**
  - **Tin Ore & World Generation:** Added Tin Ore, Deepslate Tin Ore, Raw Tin, Raw Tin Block, Tin Ingot, Tin Dust, Tin Nugget, and Tin Block with standard NeoForge common tags (`c:ores/tin`, `c:ingots/tin`, `c:dusts/tin`, etc.), generating naturally in the Overworld.
  - **Basic Crusher:** Steam-pressure crusher powered by solid fuel and water (buckets or pipes), operating at a 650 PSI minimum pressure threshold with gradual decompression when fuel is not actively burning.
  - **Induction Crusher:** Upgraded FE + water crusher with faster processing and no solid fuel or decompression penalties.
  - **Ore Doubling & Cobblestone Crushing:** Crush Raw Iron, Raw Copper, and Raw Tin 1:2 into dusts; crush Stone/Deepslate ore blocks for double normal yields; convert Cobblestone → Gravel → Sand (1:1).
- **Per-Face Pipe/Cable Configuration & Terminal `@modid` Search:**
  - Added independent per-face configuration (`EnumMap<Direction, FaceConfig>`) across Item Pipes, Fluid Pipes, and Universal Pipes/Cables while preserving existing pipe GUIs.
  - Added `@modid` search filtering in the AIO Terminal interface.

### Changed
- **Tin Recipe Progression:** Updated Empty Canisters, the Induction Crusher, and core AIO Terminal machine recipes to incorporate `#c:ingots/tin`.
- **Crusher Pipe I/O & Terminal Visibility:** Enabled omni-directional Item Pipe and Universal Pipe insertion (Input/Fuel) and extraction (Output) on both Crushers, and scoped attached Crusher visibility in the AIO Terminal strictly to the Output slot.
- **Crusher UI/UX Overhaul:** Added animated water tank, PSI gauge, FE bar, burn flame, crushing progress arrow, ghost slot icons, and detailed hover tooltips.
- **Guidebook Improvements:** Expanded the Guidebook UI horizontally so left-pane chapter titles no longer truncate, and removed inaccurate Substrate Requirements from the Farm Modules chapter.
- **Documentation:** Updated `README.md` to version `1.0.7`.

### Fixed
- **Power Bank Drives & Energy Cell Retention:** Fixed Power Bank Drive charge retention across sync/reloads, Energy Cell `CHG`/`DCHG` slot writeback and storage retention, and Power Cable energy distribution.
- **Fluid Pipe Transfer & Per-Face Isolation:** Fixed Fluid Pipe tank insertion stopping short of 1,000 mB, over-cycling/draining full tanks in `Request` mode, and shared-face config overrides across pipe arms.
- **Data Component Preservation & Common Tags:** Fixed `DataComponentPatch` preservation across fluid and item handlers, `DriveBayBlockEntity` capability invalidation, and `c:` common tag recipe conversions.
- **Guidebook Crash:** Fixed an `IdentifierException` crash when clicking recipes in the Guidebook.
- **Terminal Clear Grid & Shift-Click:** Fixed a `NullPointerException` in `BasicCrusherBlockEntity` fuel validation that prevented the Terminal's Clear Crafting Grid button and shift-clicking in the Basic Crusher from working.
- **Missing JEI & UI Textures:** Fixed missing black-and-purple checkerboard item models for the Essence Chamber and Compression Machine in JEI and the Creative Menu.
- **Essence Tooltips:** Fixed blank drop names in `[Mob] Essence` tooltips and updated them to show the `64x Essence + 10x Drop + 15 XP Levels` requirement.
- **Crusher UI Layout:** Fixed the `H2O` label overlapping the `Inventory` text on the Basic Crusher screen.
- **Datapack & Recipe Parsing:** Fixed NeoForge 26.1.2 recipe tag syntax and Global Loot Modifier loading errors.

---

## [1.0.6] - 2026-11-28

### Added
- **16-Slot Drive Bay Block:** Added a dedicated multi-drive storage bay for expanding Terminal capacity.
- **Modular Husbandry / Ranching:** Added Modular Husbandry cards, animal capture capsules, and passive mob sockets.
- **Disk Workbench & Purge Tool:** Added a 3-tab Disk Workbench (`Transfer`, `Partition`, and `Purge`) with tag (`#namespace:path`), item (`namespace:path`), and mod (`@modid`) partition filtering, plus NBT-heavy item filtering.
- **Granular Access & Team Security:** Added role-based access controls (`Read-Only`, `Deposit-Only`, `Full Access`) with FTB Teams and FTB Chunks integration.
- **Guidebook Recipe Search:** Added a searchable recipes chapter to the in-game AIO Terminal Manual.

### Changed
- **Disk Workbench UI Overhaul:** Widened the workbench panel (`256 × 244`), centered the `Transfer` tab layout, added strict client/server input validation and a scrollable Active Rules list on the `Partition` tab, and replaced unsupported Unicode emoji glyphs on buttons with clean text labels.
- **Documentation:** Updated `README.md` to version `1.0.6`.

### Fixed
- **Item Pipe Extraction & Terminal Sync:** Fixed `Extract` mode failing to transfer items from chests into Terminal storage, and fixed Terminal UI flickering and `Stored: 0` ghost entries when connected pipes were set to `Extract` or `Request`.
- **Disk Workbench Layout & Input:** Fixed Drive slot misalignment across tabs, unresponsive `EditBox` typing on the `Partition` tab, and overlapping/overflowing text across `Transfer`, `Partition`, and `Purge` tabs.

---

## [1.0.5] - 2026-11-27

### Added
- **AIO Terminal Manual (In-Game Guidebook):** Added a craftable, zero-dependency in-game manual with 5 chapters covering Getting Started, Power & Universal Cables, Multiblock Fluid Tanks, Farm & Forest Modules, and Upgrades & Controls.
- **Terminal Quick-Help Button:** Added a `?` button inside the Terminal GUI to open the AIO Terminal Manual directly and return to the Terminal screen when closed.

### Fixed
- **Advancements:** Fixed parsing errors in `terminalmod:advancement/root.json` (including an invalid generator item ID) that prevented the advancement tree from loading. Updated the root advancement to unlock naturally when obtaining a starter mod item and matched the advancement tab icon to the Creative Mode Tab icon.
- **Creative Energy Cell:** Fixed the missing inventory texture (black-and-purple checkerboard) so it renders properly in inventory slots and in-hand.
- **Fluid Storage Tank:**
  - Added fluid type and exact fill-level details to the hover tooltip.
  - Added dynamic item rendering so filled tanks visually display their stored liquid in inventory slots and in-hand.
  - Verified fluid data persistence when breaking or picking up filled tanks.
- **Farm Modules GUI:** Fixed station subtitle text (e.g., *Hydrated Farmland*) overflowing past card borders and the scrollbar.
- **Guidebook Crash:** Fixed a client crash (`Can only blur once per frame`) when opening the AIO Terminal Manual on NeoForge 26.1.2.

---

## [1.0.4] - 2026-11-27
*Target Platform: Minecraft 26.1.2 | NeoForge 26.1.2 | Java 25*

### Added
- **Modular Farm & Forest System (Terminal UI):**
  - Added a dedicated 9×9 Virtual Farm & Forest tab inside the Terminal UI with a center water hydration slot (Water Bucket), Bone Meal slot, and 80 auto-harvesting/replanting crop or sapling plots.
  - Expanded Modular Agriculture to 28 dedicated sockets (19 crops/fungi + 9 forest trees, including Pale Oak) with isolated per-farm plot grids, hydration states, and growth stage arrays.
  - Added craftable Farm Chips and Forest Chips with custom 16×16 textures.
  - Simulates vanilla `randomTickSpeed` growth under Light Level 15, consumes Bone Meal to accelerate growth, rolls authentic block loot tables, and routes output into Terminal storage drives.
- **Terminal Multiplayer Access Control:** Added a `Private` / `Public` access toggle to the Terminal UI header, recording placer ownership and blocking unauthorized players from Private terminals.
- **Autonomous Conduit Transport:** Power Cables, Fluid Pipes, Item Pipes, and Universal Cables now transfer FE, fluids, and items independently without requiring a Terminal Block on the network.
- **Pipe & Logistics Upgrades:**
  - Added Speed Upgrades and Stack Upgrades (up to 64 items) with dedicated upgrade slots in Item Pipes, Fluid Pipes, and Universal Cables.
  - Added Whitelist/Blacklist, Match NBT/Durability, and Match Item Tag filter toggles.
  - Added Round-Robin vs. Nearest-First routing modes on Extract faces.
- **New Machines & Utility Blocks:**
  - **Energy Cell:** Stores FE with configurable input/output faces, front charge indicator, and energy retention when dismantled.
  - **Fluid Pump:** Pumps adjacent world Water and Lava source blocks into its internal buffer and pushes into connected tanks or Fluid Pipes.
  - **Generator Upgrades:** Added Speed and Efficiency upgrades for Solid-Fuel and Fluid Generators.
- **Expanded Wrench Functionality:** Right-click pipe/cable arms to cycle modes (`Normal → Extract → Request/Insert → Disconnected`), right-click Terminals/Generators to rotate, and `Shift + Right-Click` to dismantle.
- **Modpack & Progression Polish:** Added Jade (WTHIT) HUD tooltip support, expanded `terminalmod-server.toml` config options, and added a full Advancement Progression Tree.

### Changed
- **Workstations Default View:** Updated the Workstations panel to open directly to the 9-station selector list by default.
- **Visual & UI Improvements:** Updated Item Pipe, Fluid Pipe, and Universal Cable textures/models/blockstates with crisp 16×16 pixel art; added dynamic hover tooltips to directional buttons, channel toggles, and ghost filter slots; fixed label spacing on Fluid Generator and Universal Cable GUIs; enforced strict slot validation across all agriculture sockets.

### Removed
- **Pitcher Plant / Pitcher Pod Module:** Removed the Pitcher Plant / Pitcher Pod farm station, farm chip, and dedicated socket slot, with safe migration handling for existing saves.

### Fixed
- **Torchflower Crop Age Crash:** Fixed `IllegalArgumentException` where `minecraft:torchflower_crop` was assigned `age = 2` instead of its valid max `age = 1`.
- **Shift-Click Duplication & UI Lockups:** Fixed shift-clicking items into the Terminal duplicating stacks and fixed `TerminalMenu.quickMoveStack` slot bounds/farm-view binding lockups.
- **Advancement JSONs:** Fixed missing background texture on the Applied Terminal Logistics tab and fixed item predicate/parent definitions for power advancements.
- **Solid-Fuel Generator & Universal Cable Logistics:** Fixed Universal Cables inserting Coal/Lava Buckets into the generator fuel slot and fixed FE extraction from running Solid-Fuel Generators.
- **Universal Cable Inventory Discovery & Network Scoping:** Fixed Universal Cables not being traversed during Storage Grid discovery, and strictly scoped Terminal inventory discovery to physically connected pipes/cables.
- **Missing Slot Borders & Textures:** Fixed missing 18×18 slot frames in the Universal Cable GUI and missing item models/localization keys for the Energy Cell and Fluid Pump.

### Notes
- **AI-Assisted Development Disclosure:** Underlying mod concepts, mechanics, and system designs were created by CosmicChew. Portions of the codebase, 16×16 pixel textures, and block/item JSON models were generated with AI assistance (Google Antigravity / Gemini) and manually reviewed, integrated, and tested for NeoForge 26.1.2.

---

## [1.0.3]
- Release removed from repository due to a versioning issue.

---

## [1.0.2] - 2026-11-19

### Added
- **Forge Energy (FE) & AE2 Power Integration:**
  - Terminal Block (`100,000 FE`) and Handheld Terminal (`50,000 FE`) now require power with live FE gauges and offline lockout at `0 FE`.
  - Supports charging via FE and AE2 networks (`1 AE = 2 FE`), with universal 6-sided external mod cable/charger compatibility.
- **Solid-Fuel Generator:** Generates `60 FE/t` (`100,000 FE` buffer) from furnace fuels, with a built-in item Charge Slot.
- **Fluid Generator:** Generates FE from Liquid Experience (`250 FE/t`), Lava (`100 FE/t`), and Milk (`40 FE/t`) with a `20,000 mB` visible glass tank, `250,000 FE` buffer, and Charge Slot.
- **Power Cable & Universal Cable:** Added `2,000 FE/t` Power Cables and 3-in-1 Universal Cables (Items, Fluids, FE) using NeoForge's `Capabilities.Energy.BLOCK` API.
- **Unified Wireless Chip & Curios Charging:** Wirelessly links and trickle-charges Handheld Terminals, including while equipped in the Curios slot.
- **Create-Style Multiblock Fluid Tanks:** Fluid Tanks (`20,000 mB` each) merge up to `3×3×32` (`5,760,000 mB` max) with connected glass, continuous fluid rendering, and smart wrench dismantling that preserves each block's fluid share.
- **Universal Mod Item & Fluid Support:** Full Data Component preservation for any registered modded item or fluid (including `sophisticatedcore:xp_still` and `neoforge:milk`).
- **Configs & Admin Commands:** Added `terminalmod-server.toml`, `terminalmod-client.toml`, and `/terminalmod` (`/aioterminal`) OP commands (`power`, `tank`, `inspect`, `config`).

### Fixed
- **Sophisticated Backpacks & Storage Compatibility:** Fixed recipe/crafting grid conflicts so upgrade/tier recipes preserve container contents.
- **Infinite Fluid Duplication & Drain:** Clamped Fluid Pipe and Multiblock Tank transfers strictly to actual available Terminal stock.
- **Milk Persistence:** Fixed stored Milk disappearing when closing and reopening the Terminal GUI.
- **Multiblock Fluid Frustum Culling:** Expanded `BlockEntityRenderer` bounding box across the full `3×3×32` tank so fluids don't vanish when looking up close to tall tanks.
- **Terminal Liquid XP Icon:** Resolved fluid atlas sprites via `IClientFluidTypeExtensions` so modded fluids render properly.
- **UI Overlap Fixes:** Widened the Fluid Pipe Configuration screen and fixed duplicate overlapping labels on both Generator screens.
- **NeoForge 26.1.2 Capability & Recipe JSONs:** Fixed `RegisterCapabilitiesEvent` `IllegalStateException` and updated recipe JSONs to NeoForge 26.1.2 string-based ingredients.

---

## [1.0.1] - 2026-11-16

### Added
- Added Fluid Tank, Fluid Pipes, Wrench, and hopper support on the Terminal Block.
- Added a configuration UI to pipes.

### Known Issues (at release)
- Fluid Pipe issues pulling from the Terminal Block.
- Terminal Module upgrades could be removed by clicking instead of using the Eject button.

---

## [1.0.0] - 2026-11-03

### Added
- Initial release.
