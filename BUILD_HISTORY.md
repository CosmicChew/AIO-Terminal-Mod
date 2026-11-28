# Build & Release History

## Summary of Releases

| Version | Date | Environment | Git Tag / Commit | Artifact Path | SHA-256 Checksum | CurseForge Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **1.0.6** | 2026-11-28 | NeoForge 26.1.2 / MC 1.21.4 / Java 25 | `v1.0.6` | `releases/terminalmod-1.0.6.jar` | `21020EBA324083A175B4034FCEE1D16AF609C038FF41E3D2B473BFFBCDC60906` | **Pending Upload** |
| **1.0.5** | 2026-11-27 | NeoForge 26.1.2 / MC 1.21.4 / Java 25 | `v1.0.5` | `releases/terminalmod-1.0.5.jar` | `605622923A2CC173C12A8FE05A16B86E7C6655ECC58FCE3C1BA0D5C1A40F9B59` | **Pending Upload** |
| **1.0.4** | 2026-11-27 | NeoForge 26.1.2 / MC 1.21.4 / Java 25 | `v1.0.4` | `releases/terminalmod-1.0.4.jar` | *Archived* | Superseded |
| **1.0.3** | 2026-11-26 | NeoForge 26.1.2 / MC 1.21.4 / Java 25 | `v1.0.3` | `releases/terminalmod-1.0.3.jar` | *Archived* | Rejected / Deleted |
| **1.0.2** | 2026-11-25 | NeoForge 26.1.2 / MC 1.21.4 / Java 25 | `v1.0.2` | `releases/terminalmod-1.0.2.jar` | *Archived* | Approved |
| **1.0.1** | 2026-11-24 | NeoForge 26.1.2 / MC 1.21.4 / Java 25 | `v1.0.1` | `releases/terminalmod-1.0.1.jar` | *Archived* | Approved |
| **1.0.0** | 2026-11-20 | NeoForge 26.1.2 / MC 1.21.4 / Java 25 | `v1.0.0` | `releases/terminalmod-1.0.0.jar` | *Archived* | Approved |

---

## Release 1.0.6 Details

- **Release Date**: November 28, 2026
- **Target Platform**: NeoForge 26.1.2 (Minecraft 1.21.4)
- **Java Version**: Eclipse Adoptium OpenJDK 25 (Temurin 25.0.1+8)
- **Artifact**: `releases/terminalmod-1.0.6.jar`
- **SHA-256 Checksum**: `21020EBA324083A175B4034FCEE1D16AF609C038FF41E3D2B473BFFBCDC60906`
- **Git Tag**: `v1.0.6`
- **CurseForge Status**: Pending Upload

### New Features & Improvements

1. **Modular Husbandry & Animal Ranching**:
   - Added `ModularRanchingCardItem` (`modular_ranching_card`) installed into the Terminal's left rail directly below the Agriculture socket.
   - Added `AnimalCaptureCapsuleItem` (`animal_capture_capsule`): captures adult passive animals (`COW`, `SHEEP`, `CHICKEN`, `BEE`, `SQUID`/`GLOW_SQUID`, `FROG`, `SNIFFER`) preserving entity NBT, dye color, and variants; shift-right-click releases them back into the world.
   - Right-rail Husbandry panel with 6 capsule sockets, real-time FE upkeep, dynamic cycle durations (default 30s/600t for standard mobs), and vanilla-accurate Bee Hive progression (2400t per stage, 5 stages to harvest honeycomb + honey bottle).
   - Injected milk fluid into `FluidDiskDriveItem` if installed when harvesting cows.

2. **Disk Partitioning & Tag Blocking**:
   - `ItemDiskDriveItem` and `FluidDiskDriveItem` support partitioning and tag blocking saved in `DataComponents.CUSTOM_DATA`:
     - `FilterMode`: `NONE`, `WHITELIST` (Partition), or `BLACKLIST` (Tag Block).
     - `TagFilters` (`c:ores`, `c:tools`, etc.) and `ModFilters` (`@minecraft`, `@create`, etc.).
     - `BlockUnstackableNbt`: Toggle rejecting items with max stack size 1 or custom NBT/enchantments.
   - Informative tooltips on all drives detailing filter mode, active tags, and NBT lock status.

3. **Terminal Global Tag Blocking & External Inventory Diversion**:
   - Global Tag Block presets on `TerminalBlockEntity` for `c:enchantables`, `c:tools`, `c:armor`, `c:food`, and `unstackable`.
   - Diversion logic: Any incoming items rejected by the Global Tag Block or by disk partition/blacklist rules are diverted to adjacent external inventories (`Capabilities.Item.BLOCK`) rather than cluttering digital drives. Items are safely retained if external inventories are missing or full.
   - Interactive quick-toggle buttons on the Terminal's Upgrades panel.

4. **Disk Workbench & Purge Tool (`disk_workbench`)**:
   - New utility block `disk_workbench` featuring a 3-tab dark tech interface:
     - **Tab 1 — Tier Transfer**: Non-destructive item & fluid transfer from Source Disk to Target Disk up to capacity/rules.
     - **Tab 2 — Partition & Tag Block**: Configure filter mode, tag rules, mod rules, one-click preset buttons, and "Copy from Disk Contents".
     - **Tab 3 — Purge Tool**: Browse distinct disk contents with counts, "Purge (Void)" selected, "Eject" to player inventory/world, and "Purge Non-Matching" against active partition rules.

5. **Drive Bay Expansion Block (`drive_bay`)**:
   - Added `DriveBayBlock`, `DriveBayBlockEntity`, `DriveBayMenu`, and `DriveBayScreen` providing external 16-slot server rack expansion for Terminal storage networks.
   - Strictly accepts `ItemDiskDriveItem` and `FluidDiskDriveItem` (max stack size 1 per slot) with instant shift-click support.
   - Priority management: Dedicated priority control (-99 to +99) via `[-]` and `[+]` buttons (hold Shift for ±5), persisted via block entity NBT and synchronized via `DriveBayPriorityPayload`.
   - Topology discovery: `StorageNetwork` dynamically discovers Drive Bays directly adjacent to the Terminal or connected via `Universal Cable`, `Item Pipe`, or `Power Cable` conduits using BFS. Excluded from generic chest capabilities so stored drives are never treated as raw items.
   - Unified storage integration: `TerminalBlockEntity` and `TerminalMenu` seamlessly aggregate drives from the Terminal and all discovered Drive Bays for item/fluid extraction, crafting, autocrafting, piping, and 3-pass priority-ordered insertion (Whitelist partition -> Existing item match -> First non-full drive).
   - High-tech visuals: 4x4 drive caddy faceplate texture with active status LEDs (cyan for item drives, amber for fluid drives, green for standby), side ventilation grilles, top hatch, bottom rubber feet, full blockstate, block and item models, crafting recipe, and drop loot table.

6. **AIO Terminal Manual Expansion & Interactive Recipe Catalog (`GuidebookScreen`, `GuidebookChapter`, `GuidebookRecipeData`)**:
   - Added 4 new manual chapters: **Modular Husbandry** (`ranching_modules`), **Disk Workbench** (`disk_workbench`), **Drive Bay** (`drive_bay`), and interactive **Recipe Catalog** (`recipes`).
   - Sidebar vertical scrolling: Smooth scrollable left navigation bar supporting arbitrary chapter counts with compact styling, scissored clipping, and slim scrollbar.
   - Interactive Recipe Catalog: Real-time search bar filtering all mod items, right-click to clear, hotkey protection preventing screen exit while typing, and scrollable 10-column item grid.
   - Recipe Detail View: Clean 3×3 crafting matrix, craft arrow, output slot with stack counts, support for Shaped and Shapeless recipes, multi-recipe switcher (`1/2`), automatic 1-second cycling of multi-item ingredient alternatives, full item hover tooltips, and dedicated special acquisition cards for non-craftable items (Creative Terminal, Creative Drives, Creative Energy Cell, filled Animal Capture Capsule).

7. **Energy Cell Slot Restrictions & Capability Validation (`EnergyCellBlockEntity`, `EnergyCellMenu`)**:
   - Enforced 3-layer validation on the Energy Cell's Charge (`SLOT_CHARGE = 0`) and Drain (`SLOT_DISCHARGE = 1`) slots across BlockEntity (`canPlaceItem` / `canPlaceItemThroughFace`), Menu slots (`mayPlace`, `getMaxStackSize() = 1`), and shift-click (`quickMoveStack`).
   - Shared validation helpers `isValidChargeItem(ItemStack)` and `isValidDrainItem(ItemStack)` query NeoForge Transfer API `Capabilities.Energy.ITEM` and support the Handheld Terminal (`TerminalItem`) natively while requiring positive capacity and verifying receive/extract capabilities via non-destructive transaction simulation.
   - Non-energy items (such as leather, food, cobblestone, or tools without energy storage) are strictly rejected and shift-click moves them between player inventory and hotbar instead of placing them into cell slots.
   - Added informative multi-line hover tooltips to empty Charge and Drain slots in `EnergyCellScreen` explaining function and accepted item categories (`terminalmod:terminal`, FE / energy devices), backed by localized translation keys in `en_us.json`.

8. **Team & Granular Access Control (FTB Teams & FTB Chunks Integration)**:
   - **Access Roles**: Granular permission model (`NONE`, `READ_ONLY`, `DEPOSIT_ONLY`, `FULL_ACCESS`, `OWNER`) enforced on both client and server:
     - `READ_ONLY`: Browse items/fluids, search, filter; blocked from extracting, inserting, crafting, or modifying socketed cards/drives.
     - `DEPOSIT_ONLY`: Browse and insert items/fluids; blocked from extracting or crafting.
     - `FULL_ACCESS`: Full inventory reading, insertion, extraction, and workstation crafting; blocked from security settings and dismantling.
     - `OWNER` / Server OP: Unrestricted administration, security configuration, and block destruction.
   - **Security Modes**: Four distinct terminal protection modes:
     - `PUBLIC`: All players receive `FULL_ACCESS` to storage; security settings and modules remain owner-protected.
     - `PRIVATE`: Strictly owner-only access; unauthorized players and unauthorized handheld links are completely blocked.
     - `WHITELIST`: Granular per-player authorization list managed via Access Cards or GUI controls.
     - `FTB_TEAM`: Locks terminal permissions to the owner's FTB Team with configurable Member and Ally roles (`dev.ftb.mods.ftbteams`), plus optional FTB Chunks claim protection (`dev.ftb.mods.ftbchunks`). Fully soft-coded via reflection with zero hard dependencies.
   - **Access Card (`access_card`, `ModItems.ACCESS_CARD`)**:
     - Right-click in hand to bind to yourself; right-click target player in world to bind to them; sneak-right-click in air to cycle permission role (`READ_ONLY` ➔ `DEPOSIT_ONLY` ➔ `FULL_ACCESS`).
     - Inserting a bound card into the Security panel's card drop zone automatically registers the player with their assigned role on the Terminal's whitelist.
     - Custom high-tech 16x16 card texture, crafting recipe, creative tab entry, and color-coded dynamic hover tooltips.
   - **UI & Networking**:
     - Dedicated Security tab button on the Terminal right rail (`x = leftPos + CHASSIS_WIDTH + 2, y = topPos + 124`) featuring lock icon `🔒` and live LED indicator.
     - High-contrast Security Mode Bar with bright ARGB colors (`Mode: PUBLIC` green, `Mode: PRIVATE` red, `Mode: WHITELIST` cyan, `Mode: FTB TEAM` gold) and legible light-gray description text (`0xFFB8C0CC`).
     - Interactive Whitelist roster with color-coded Role Cycle box (`Read-Only` yellow, `Deposit-Only` aqua, `Full Access` bright green) and optimistic client-side UI updating.
     - **Safe Legacy Claiming**: Dedicated `"Claim Ownership"` button displayed exclusively when a terminal is unclaimed (`ownerUuid == null`), backed by a strict server-side no-override check.
     - **Ownership Transfer**: Dedicated `👑` transfer button on whitelisted player rows for Owners/OPs with a two-click `"Confirm?"` confirmation guard, cleanly setting the new owner and demoting the former owner to the whitelist with `FULL_ACCESS`.
     - **Network-Wide Security Propagation**: Refined Storage style security traversal (`NetworkSecurityHelper`) that propagates the controlling Terminal's security across all adjacent and cable/conduit-connected devices (including `DriveBayBlock`, Energy Cells, Disk Workbenches, and conduits). Non-owners (unless OP) are strictly barred from opening linked Drive Bays (`"Access Denied: Protected by Terminal Security"`) or breaking network components (`"gui.terminalmod.security.break_denied"`). Standalone devices remain freely accessible.
     - Network packet `TerminalSecurityActionPayload` synchronizing security updates to the server with strict Owner / OP authorization checks.
     - Comprehensive manual documentation in the in-game Guidebook under `security_access` chapter.

9. **Network-Aware Storage Drive Detection & UI Synchronization**:
   - Implemented `hasNetworkItemDrive()`, `hasNetworkFluidDrive()`, and `hasAnyStorageDrive()` on `TerminalBlockEntity` and `TerminalMenu` that query both the Terminal's internal drive slots and all connected `DriveBayBlockEntity` blocks across the storage network.
   - Synchronized `HasItemDrive` and `HasFluidDrive` network states across `createFullSyncTag`, `broadcastFullSync`, and `applySyncData`.
   - Removed false `"Insert a Storage Drive to activate"` dimmed overlay and tooltip in `TerminalScreen` when drives exist in connected Drive Bays.
   - Enabled storage grid interactions (mouse clicks, shift-clicks, quick-moves, transfers) and lit up the `ITEM` and `FLUID` status LEDs on the `SERVER ONLINE` panel whenever drives exist in connected Drive Bays.

10. **Disk Workbench UI Overflow Fixes & Fail-Closed Server-Side Security Enforcement**:
    - **Disk Workbench Screen Overhaul (`DiskWorkbenchScreen`)**:
      - Dynamically wrapped the Transfer tab subtitle (`"Upgrades drive tier & merges stored items up to capacity"`) with 8px horizontal padding using `font.split` and centered lines cleanly below `Transfer All`.
      - Shortened and centered top navigation tabs (`Transfer`, `Partition`, `Purge`) with balanced widths and offsets to fit inside `imageWidth` without label clipping.
      - Shifted player inventory section and `"Inventory"` label upward to eliminate overlapping with the top border of the player slots.
    - **Fail-Closed Access Gate Enforcement**:
      - Updated `TerminalBlockEntity.getAccessRole(Player)` to be strictly fail-closed: public terminals grant `FULL_ACCESS`, owner/OPs receive `OWNER`, legacy unclaimed terminals grant `OWNER` until claimed, while private terminals, unlisted whitelisted users, and non-FTB team members default to `NONE`.
      - Guarded `TerminalBlock.useWithoutItem` on the server: players with `AccessRole.NONE` trigger `CHEST_LOCKED` sound effects and an action-bar message (`"Access Denied: This Terminal is locked by <owner>"`).
      - Guarded `DriveBayBlock.useWithoutItem`: players lacking sufficient role or opening permission trigger `CHEST_LOCKED` and `"Access Denied: Protected by Terminal Security"`.
      - Guarded linked `TerminalItem.use` and `openTerminal`: players with `AccessRole.NONE` are refused access with an action bar notification.
      - Enforced defense-in-depth across `TerminalMenu`: `handleVirtualSlotClick`, `clicked`, and `requestAutocraft` immediately drop interactions when the effective role is `NONE`, `requestAutocraft` requires `canExtract()`, and `stillValid(Player)` fails closed if the effective role is `NONE`.

11. **Automation & Pipe Security Hardening**:
    - **Owner-Controlled Automation Toggle (`allowExternalAutomation`)**: Added a persisted, network-synced toggle on `TerminalBlockEntity` and an interactive toggle button in the Terminal's Security panel (`TerminalScreen`). When `BLOCKED` (default on non-public terminals), external hoppers and pipes cannot pull items, fluids, or storage drives from the Terminal or linked Drive Bays. Owners and OPs can toggle this to `ALLOWED` to permit automated base logistics.
    - **Drive Bay Capability Lockdown**: `DriveBayBlockEntity` implements `WorldlyContainer` with empty slots (`NO_SLOTS = new int[0]`) and unregisters `Capabilities.Item.BLOCK` for external access, ensuring vanilla hoppers, modded item pipes, and mod logistics conduits can never extract or inject storage drives from external faces. Internal `terminalmod` pipes also strictly reject Drive Bay extraction.
    - **Terminal Capability Drain/Extract Gate**: When `!isExternalAutomationAllowed()`, `fluidHandler.drain`, `fluidResourceHandler.extract`, and `itemResourceHandler.extract` on `TerminalBlockEntity` return empty/zero, blocking external extraction while continuing to permit automated insertion (for mob farm deposits and crop drops).
    - **Unauthorized Automation Attachment Defense (`BlockEvent.EntityPlaceEvent`)**: Server-side event listener detects attempts by unauthorized players (`AccessRole.NONE`, `READ_ONLY`, `DEPOSIT_ONLY`) to place hoppers, pipes, conduits, cables, or ducts directly adjacent to protected Terminal blocks, Drive Bays, or network conduits. Unauthorized placements are immediately canceled with an action-bar alert (`"Access Denied: Cannot attach automation to a protected Terminal network."`).

12. **Standalone Handheld Terminal Ownership & Security**:
    - **Standalone Security Persistence (`DataComponents.CUSTOM_DATA`)**: Unlinked `TerminalItem` instances persist full security metadata (`OwnerUUID`, `OwnerName`, `SecurityMode`, `Whitelist`, `LockedTeamId`, `LockedTeamName`, `TeamMemberRole`, `AllyRole`, `RespectFtbClaims`) directly inside `DataComponents.CUSTOM_DATA`.
    - **Precedence Rule**: Handheld Terminals with an installed and linked Wireless Card cleanly defer to the linked Terminal block's security rules. Unlinked (standalone) terminals evaluate and enforce permissions directly from their own item NBT.
    - **Access Gating on Open (`TerminalItem.openTerminal`)**: Non-owners attempting to open a `PRIVATE` or unlisted `WHITELIST` standalone handheld terminal (via right-click, offhand, hotbar, or Curios hotkey) are fail-closed rejected with a red action-bar alert (`"Access Denied: This Handheld Terminal is locked by <owner>"`).
    - **Real-Time Claiming & Security Management (`TerminalSecurityActionPayload`)**: Players can open an unclaimed handheld terminal and click "Claim Ownership" to instantly bind it to their UUID and player name. The GUI immediately refreshes via network synchronization from `Owner: Unclaimed` to `Owner: <PlayerName>`, hiding the claim button and exposing the security configuration panel (mode cycle, whitelist management with Access Cards, and ownership transfer) without needing to reopen the GUI.
    - **Item Hover Tooltips**: When claimed, `TerminalItem` dynamically displays `• Owner: <PlayerName>` and `• Security: <Mode>` in its tooltip across inventories and container views.

13. **Wrench Dismantle & Rotation Security Enforcement**:
    - **Engineer's Wrench Lockdown (`WrenchItem.useOn`)**:
      - Pre-execution security check: Before dismantling (`Shift + Right-Click`) or rotating (`Right-Click`) any `TerminalBlock`, `DriveBayBlock`, or network-connected conduit/machine (pipes, cables, energy cells, generators, valves), the wrench queries `NetworkSecurityHelper.canDismantleOrRotate(level, pos, player)`.
      - Strict Role Gate: Only the Terminal's `AccessRole.OWNER` (or Server OP) can dismantle or rotate network components. For all unauthorized users (`NONE`, `READ_ONLY`, `DEPOSIT_ONLY`, or non-owner `FULL_ACCESS`), the action is canceled with a red action-bar alert (`"Access Denied: Only the Owner can dismantle this block."` or `"Access Denied: Only the Owner can rotate this block."`). Standalone (unlinked) or unclaimed blocks remain freely configurable by anyone.
      - Expanded dismantle targets to include `DriveBayBlock`, `CreativeEnergyCellBlock`, and `DiskWorkbenchBlock` with safe container dropping.
      - Added horizontal rotation support (`FACING`) for `DriveBayBlock`.
    - **Block-Level Wrench Interception (`TerminalBlock.useItemOn` & `DriveBayBlock.useItemOn`)**:
      - `useItemOn` checks if the held item is a wrench (`NetworkSecurityHelper.isWrench(stack)`). If unauthorized, the interaction immediately aborts with `InteractionResult.FAIL` and a red action-bar alert (`"Access Denied: Protected by Terminal Security."`), preventing vanilla or third-party fallback handling.
    - **Third-Party Modded Wrench Interception (`PlayerInteractEvent.RightClickBlock`)**:
      - Registered high-priority (`EventPriority.HIGHEST`) event subscriber on `NeoForge.EVENT_BUS` to intercept external mod wrenches (e.g. Create's Wrench, Mekanism's Configurator, AE2's Certus Quartz Wrench, Powah's Wrench, Thermal's Crescent Hammer) on both client and server before their item interaction logic executes.
      - Broad multi-tag and registry pattern matching detects `c:tools/wrench`, `c:wrenches`, `forge:tools/wrench`, registry paths containing `wrench`, `configurator`, `crowbar`, or `hammer`, or sneaking with non-block tools.
      - When used on a protected Terminal or network-linked component by a non-owner, cancels the event (`setCanceled(true)` & `setCancellationResult(InteractionResult.FAIL)`) and displays `"Access Denied: Protected by Terminal Security."`.

14. **Item Pipe Extract & Request Logistics and Filtering Architecture**:
    - **Extract Mode (External Inventory -> Storage Network)**:
      - Fixed `ItemPipeBlockEntity.tickExtract` to route directly into the connected `TerminalBlockEntity` (and its attached `DriveBayBlockEntity` network) instead of only traversing external chest endpoints.
      - Fixed `TerminalBlockEntity.itemResourceHandler.insert(...)`: resolved transaction simulation flaw where deferred `RootCommitJournal` previously returned `0` accepted items; now properly validates accepted volume via `insertItemInternal(query, true)` and executes full storage insertion upon commit.
      - Integrated anti-voiding safety: simulated extraction checks pipe filter rules (`shouldTransfer`), checks Terminal acceptance capacity across internal drives and Drive Bays, extracts exact allowed quantity from the external inventory, deposits into the Terminal, and safely refunds any unexpected remainder back to the source inventory.
    - **Request Mode (Storage Network -> External Inventory)**:
      - Overhauled `ItemPipeBlockEntity.tickRequest` to pull items directly from the connected `TerminalBlockEntity`'s internal drives and all connected `DriveBayBlockEntity` bays.
      - Dynamic Candidate Harvesting: If a whitelist filter is configured, requests matching filter prototypes; if the filter is empty or set to blacklist, discovers candidate prototypes from items already present in the target chest as well as distinct stored item prototypes from the Terminal network (`getDistinctStoredItemPrototypes()`).
      - Simulates insertion into target inventory slot by slot, extracts up to transfer rate (scaled by Speed and Stack upgrades) from storage drives via `terminal.extractItemFromDrives(proto, count, matchNbt)`, commits insertion into the destination inventory, and refunds any unplaced items back to the Terminal drives.
      - Respects `matchNbt` and `matchTag` filter settings during candidate evaluation and extraction.
    - **Security & Automation Gate Enforcement**:
      - Both Extract and Request modes query `terminal.isExternalAutomationAllowed()` before executing pipe logistics. When a Terminal is set to `PRIVATE` or `WHITELIST` and `allowExternalAutomation` is `false`, item pipe operations are strictly halted. When set to `PUBLIC` or `allowExternalAutomation` is toggled `ALLOWED`, logistics run freely.
      - If no Terminal is connected to the pipe network, pipes seamlessly fall back to peer-to-peer chest-to-chest transfer mode.
    - **Synchronization & Persistence**:
      - Client-server filter synchronization: Updated `ItemPipeBlockEntity.setChanged()` to issue `level.sendBlockUpdated` ensuring changes made in the Pipe Filter UI immediately persist and update the network.
      - Fixed empty filter semantics: An empty Whitelist filter now cleanly allows all items through (acting as an unconfigured pass-through) rather than blocking all items, and an empty Blacklist allows all items through.

15. **Creative Terminal Block & Creative Handheld Terminal**:
    - **Creative Terminal Block (`creative_terminal`, `CreativeTerminalBlock`, `CreativeTerminalBlockItem`)**:
      - Creative-only block (`Rarity.EPIC` with magenta title) sharing full compatibility with `TerminalBlockEntity`, `TerminalMenu`, `TerminalScreen`, `DriveBayBlockEntity`, and `NetworkSecurityHelper`.
      - Pre-installed modules: Automatically pre-populates Creative Storage Drives (Item & Fluid), all core module cards (`ModularCard`, `TradingHallCard`, `ModularHarvestCard`, `ModularRanchingCard`, `WirelessCard`), all 12 workstation upgrade cards, and all 28 Farm & Forest chips upon placement (`onPlace` / `setPlacedBy`) and on first menu initialization.
      - Infinite power: Always reports max stored energy, returns requested energy on extraction without depletion, and all Terminal operations (searching, crafting, wireless links, Agriculture/Ranching/Trading upkeep) operate with zero power cost and never run out.
      - Magenta visuals: 16×16 pixel-art textures (`creative_terminal_front.png`, `creative_terminal_side.png`, `creative_terminal_top.png`, `creative_terminal_bottom.png`) framed with a crisp bright magenta (`#FF00FF` / `#E040FB`) outer bezel border and tech-violet display. Includes horizontal facing blockstates, 3D block and item models, client item definitions, and explosion-safe drop loot table.
    - **Creative Handheld Terminal (`creative_handheld_terminal`, `CreativeTerminalItem`)**:
      - Creative-only handheld device (`Rarity.EPIC`) pre-installed with Creative Item & Fluid Drives, all 12 workstation upgrade cards, all module expansion cards, and all 28 agriculture chips directly in `ModCreativeTabs` and on first open.
      - Infinite energy: Never drains power on open, search, crafting, or cross-dimensional wireless operations; durability/energy bar hidden.
      - Works both wirelessly linked to any Terminal network or as an independent standalone handheld storage unit with complete security integration.
      - Custom 16×16 handheld pixel-art texture (`creative_handheld_terminal.png`) featuring a bright magenta casing outline, antenna tip, and magenta-accented screen highlights.
    - **No Recipes**: Excluded from crafting recipes and only obtainable via Creative tab or `/give`.

16. **Item Pipe Logistics Gating & Storage Bus Desync Resolution**:
    - **Conduit Storage Indexing Gate (`IItemConduit.canIndexSideAsStorage`)**:
      - Added `canIndexSideAsStorage(Direction)` to `IItemConduit` to distinguish active logistical pipes (`Extract`, `Request`, `Insert`) from passive virtual storage buses (`Passive` / `Normal`).
      - Implemented on `ItemPipeBlockEntity` (returns `true` only when `getSideMode(side) == CableSideMode.NORMAL && this.mode == PipeMode.PASSIVE`) and `UniversalCableBlockEntity` (returns `true` only when `itemChannelEnabled && getSideMode(side) == CableSideMode.NORMAL`).
      - Updated `StorageNetwork.updateTopology` BFS and `checkAndSyncIfChanged` to strictly ignore pipe endpoints that are not in storage bus mode. This completely prevents chests being extracted from or requested to from being registered as virtual storage buses.
    - **Fixed Extract Mode Destination Target (`ItemPipeBlockEntity.tickExtract` & `TerminalBlockEntity`)**:
      - Added `insertItemToDrives(ItemStack, boolean)` and `insertItemToDrivesAndReturnRemainder(ItemStack)` to `TerminalBlockEntity`.
      - Updated `tickExtract` to insert directly into Terminal drives and connected Drive Bays (`routeToAttached = false`). This fixes the bug where extracted chest contents were immediately re-inserted back into the same chest by `insertItemToAttached`, allowing drives to properly fill up and increment their `Used` count.
      - Updated `depositItemToDrives` to route directly into digital storage drives, matching its specification.
    - **Terminal UI Flicker & Ghost Entry (`Stored: 0`) Purge**:
      - Purged zero-count entries (`count <= 0` or empty prototypes) in `TerminalMenu.rebuildMetadata()`, `TerminalMenu.refreshDrivesAndPopulate()`, and `TerminalMenu.applySyncData()`.
      - Enhanced `TerminalScreen.updateFilteredEntries()` to filter out invalid or empty entries.
      - Resolved rapid UI flickering: because active extract/request chests are no longer indexed as storage buses, chest item movements no longer invalidate `AttachedStorageBus` signature hashes or trigger full synchronization broadcasts every tick.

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
