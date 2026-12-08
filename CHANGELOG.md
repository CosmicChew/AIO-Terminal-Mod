# Changelog

All notable changes to **AIO Terminal** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

---

## [1.1.0] - 2026-12-07

> *Note: Mod code, 2D textures, and 3D voxel models were generated with AI assistance based on original mod concepts, mechanics, and feature designs created by CosmicChew.*

### Added
- **Mind-Chip AIO Mek Followers (`mek_follower_chassis`, `MekFollowerEntity`, `MekFollowerScreen`, `MekFollowerRenderer`):**
  - Craftable bipedal armored Mek companion (`Robotic Constructor Workstation`) with `500,000 FE` base buffer (expandable via Power Cell slot), 4 armor slots, mainhand/offhand slots, Mind-Chip slot, 18-slot cargo pack, `Capabilities.Energy.ENTITY` / `Capabilities.Item.ENTITY`, and lossless Sneak-Right-Click pickup via `MekFollowerData`.
  - **5 Swappable Mind-Chips:** `Combat` (`mind_chip_combat`, Red/Orange visor), `Mining & Gather` (`mind_chip_miner`, Amber visor — harvests `#c:ores` and offloads to linked Terminal), `Logistics & Restock` (`mind_chip_logistics`, Cyan visor — restocks owner supplies from Terminal), `Medic & Support` (`mind_chip_medic`, Emerald visor — nano-stims & debuff purge), and `Recon & Sentry` (`mind_chip_sentry`, Violet visor — perimeter guard & client-safe Sonar Pulse).
  - **Command Modes, Auto-Charging & Safety:** `FOLLOW`, `HOLD`, `GUARD`, and `CHARGE` modes (GUI & `[H]` keybind), automatic `<15%` Charge Station Plate docking until `95%` + wireless Solar/Nuclear Mek Suit trickle charging, owner/team friendly-fire protection, `DISABLED - REBOOT REQUIRED` downed state, and `[mek_followers]` server config guards.
- **Mind-Chip Programming, Tier Upgrades (`MK-I` to `MK-III`) & Custom AI Filters (`AioWorkbenchScreen`, `MindChipData`, `MindChipWorkbenchPayload`):**
  - Contextual **Mind-Chip Programmer** mode in the **AIO Workbench** when a Mind-Chip is docked, supporting server-validated `MK-I` -> `MK-II` -> `MK-III` upgrades (Titanium/Electrum Plates, Silicon Wafers, Polyethylene, Positronic Logic Cores, High-Density FE Cells, and FE) and `mekFollowerAllowMk3Chips` config guard.
  - Persistent role-specific AI rules stored in `MindChipData`: Combat/Sentry target filters (`Hostiles`, `Creeper Safe Distance`, `Endermen`, `PvP Guard`, `Closest / Low HP / Owner First` priority), Miner filters (`#c:ores`, `Skip Stone`, 4 custom block filters, `MK-III` vein-mining), Logistics thresholds (`Food/Ammo/Torch` + 4 custom items), Medic triage (`25%–75%` HP, `Owner Only` vs `Owner + Team`, `MK-III` hazard buffs), and universal Power Conservation (`Charge <10%–40%` + `Idle Sleep Mode`).
- **Multi-Follower Squad Formations & AIO Terminal Squad Command Panel (`MekSquadManager`, `SquadFormation`, `TerminalScreen`):**
  - Per-player `MekSquadManager` (`ModAttachments.MEK_SQUAD_DATA`) supporting **`FREE_ROAM`**, **`WEDGE`** (V-formation with vanguard & wingmen), **`PERIMETER_RING`** (360° guard circle), and **`ESCORT_LINE`** (column file) with terrain-snapped target coordinates, tactical Mind-Chip slot priority, and automatic combat/mining/charging yield.
  - Unified **Squad Command** left-rail tab in the **AIO Terminal** (Block, Handheld, and Mek Suit) with formation selector, spacing controls, one-click squad orders (`Follow`, `Hold`, `Guard Here`, `Charge`, `Rally @Me`), live per-follower roster cards (`Posture`, `GUI`, `10s Ping`), 5-second ground-level cyan formation slot indicators (`SquadFormationPreviewRenderer`), quick-command keybinds, and `mekSquadFormationUpdateIntervalTicks` / `mekSquadMaxFormationRadius` config guards.
- **Tactical Callout Logs & Sortie Telemetry Reports (`MekCalloutPayload`, `MekCalloutClientStore`, `TelemetryVisorClientRenderer`):**
  - Event-driven, rate-limited `MekCalloutPayload` callouts (`COMBAT_CONTACT`, `COMBAT_KILL`, `MINING_HAUL`, `LOGISTICS_RESTOCK`, `MEDIC_TRIAGE`, `LOW_SUPPLIES`, and cooldown-bypassing `CRITICAL` `UNIT_DOWNED` alerts) with HUD banner rail (`OFF` / `CRITICAL_ONLY` / `WARNINGS_AND_CRITICAL` / `ALL_TACTICAL`), `Focus Last Callout Mek Unit` keybind, and server/client config guards.
  - Collapsible **[LOG] / [STAT]** drawer inside the AIO Terminal **Squad Command** panel storing the last `50` timestamped callouts (with category filter tabs and click-to-ping) plus per-follower session sortie counters (`Hostiles Defeated`, `Damage Dealt/Taken`, `Blocks Mined`, `Items Restocked`, `Stims Applied`, `FE Consumed`) and `[RESET STATS]`.
- **Scanner Gun (`0/50` Knowledge), Command Tablet & Mek Mobility Fixes (`ScannerGunItem`, `AioCommandTabletItem`, `MekFollowerEntity`, `MekFollowerRenderer`):**
  - Added **AIO Scanner Gun** (`scanner_gun`) to scan unique mobs/blocks (with per-target cooldown) and train Mind-Chip Knowledge from `0/50` to `50/50` for scaling damage and mining speed bonuses.
  - Added **AIO Drone & Mek Command Tablet** (`security_repair_drone_tablet`) opening a unified command GUI for active Mek Followers, Security Drones, and Constructor Robots (never spawning entities on right-click).
  - Fixed 4-slot wireless Solar/Nuclear AIO Mek Suit charging (`500 FE/t` up to `100%`), unclipped `MekFollowerScreen` posture buttons, `boundChargerPos` + Charge Station Plate pathfinding, upright hand weapon/tool alignment in `MekFollowerRenderer`, `Slime`/`MagmaCube` (`Enemy`) targeting, and smart obstacle/sprint-jump/safe ground-gap leaping (`<= 3.5` blocks wide, `<= 5` blocks fall).
- **Anti-Spam AIO Mek Sword Special for Mek Followers (`AioMekSwordItem`, `RazorSlashEntity`, `MekFollowerEntity`):**
  - Refactored `AioMekSwordItem.triggerAioSwordSpecial` and `RazorSlashEntity` for non-player `MekFollowerEntity` execution with owner/team friendly-fire protection.
  - Enforced server-side `mekAioSwordSpecialCooldownTicks` (`120` ticks), `mekAioSwordMinBatteryPercent` (`25%`) reserve, line-of-sight, and tactical threat gating (2+ nearby hostiles, `>= 20` HP target, owner peel, or `4–10m` gap-close), plus `Slash: ON/OFF` toggle in the AIO Workbench Mind-Chip Programmer.
- **Dynamic Hostile-Only Targeting & Ender Dragon Boss Support (`MekFollowerEntity`, `DynamicMobCatalog`):**
  - Added `DynamicMobCatalog.isHostileMob(...)` mirroring the Essence system's dynamic `EntityType` / `MobCategory.MONSTER` / `#c:hostile` / `Enemy` / `EnderDragon` classification while excluding players, villagers, wandering traders, passive/neutral mobs, and tamed pets.
  - Added multipart `EnderDragon` targeting (`48m` LOS flight range, `EnderDragonPart` hitbox reach, and `dragon.hurt(level, hitPart, ...)` routing) so Mek Followers engage the Ender Dragon and modded hostiles reliably.
- **Security & Repair Drone Discoverability (`AioSecurityDroneItem`, `ModCreativeTabs`, `TerminalJeiPlugin`):**
  - Standardized item/entity naming (`AIO Security & Repair Drone`), added mode/workstation hover tooltips, pre-loaded the Creative Tab stack with a charged `high_density_li_ion_cell` (`SecurityDroneData.createWithDefaultCell()`), registered `ROBOTIC_ASSEMBLY` in JEI (`RoboticAssemblyCategory`), and added the 6-ingredient assembly recipe to the Guidebook.
- **Universal Modded-Mob Support via `BOUND_ENTITY_TYPE` (`DynamicMobCatalog`, `ModDataComponents`, `TerminalJeiPlugin`):**
  - Registered persistent/network-synced `BOUND_ENTITY_TYPE` (`Identifier`) `DataComponentType` and universal `mob_essence`, `mob_core`, and `sealed_mob_canister` items (preserving legacy `MobGrindType` items for full save compatibility).
  - Added `DynamicMobCatalog` scanning `BuiltInRegistries.ENTITY_TYPE` across vanilla and all loaded mods (`MobCategory.MONSTER` + configurable `mobGrindAllowNeutralMobs` & `mobGrindEntityBlacklist` excluding Villagers, Traders, Zombie Villagers, non-living entities, and `aioterminalmod:*` robots/drones by default) for dynamic Essence drops, Essence Chamber crafting, Compression Machine sealing/recharging, Creative Tab entries, and Terminal Mob Grinder loot-table simulation.
  - Added JEI `ISubtypeInterpreter<ItemStack>` registration and runtime-generated JEI categories for **Essence Chamber**, **Compression Machine**, and **Terminal Mob Grinder** across every discovered vanilla and modded mob.
- **Optical Line-of-Sight & Path-Reachable Targeting (`MekFollowerEntity`, `AioSecurityDroneEntity`):**
  - Enforced `ClipContext.Block.VISUAL` optical line-of-sight (`hasVisualLineOfSight`), `createPath(..., 0).canReach()` path-reachability checks, and a `100`-tick unreachable-target blacklist so Mek Followers ignore underground cave mobs and sealed-off threats instead of staring at floors or walls.
  - Added `60`-tick (`3s`) line-of-sight loss pursuit memory (plus `20`-tick periodic reachability validation) and Security Drone `Sonar Highlight` threat relay (`<= 24` blocks, path-verified before handoff).
- **Amphibious 3D Underwater Diving & Horizontal Hydro-Swim Pose for Mek Followers & Drone Water Clearance (`MekFollowerEntity`, `MekSquadManager`, `MekFollowerRenderer`, `AioSecurityDroneEntity`, `AioConstructorRobotEntity`):**
  - Upgraded `MekFollowerEntity` to `AmphibiousPathNavigation(canFloat=false)` with conditional buoyancy in `AmphibiousMekMoveControl` (actively diving/climbing in 3D toward underwater owners, combat targets, ores, and charge pads instead of surface-pinning; floating only when idle or targeting above water), server-authoritative `Pose.SWIMMING` (`0.6x0.6` hitbox), `DamageTypes.DROWN` immunity, `0.42` shoreline step-up, and `MekSquadManager` 3D underwater formation tracking.
  - Added player-style horizontal prone diving rotations (`-90° - xRot` pitch + `PoseStack` swim offset) in `MekFollowerRenderer#setupRotations` with `swimAmount` interpolation so `MekFollowerModel`, `HumanoidArmorLayer` (including AIO Mek Suit), held items, and `MekFollowerVisorLayer` stay flush while swimming with `ParticleTypes.BUBBLE` wake trails.
  - Added `+1.5m` water-surface hover floor & submersion clearance safeguards on `AioSecurityDroneEntity` and `AioConstructorRobotEntity` (unless assigned an explicit underwater target).
  - Added `[RECORD BASE SNAPSHOT]` (`16x16x16` around anchor, skipping natural terrain), a Custom Blueprint slot (`AioBlueprintScannerItem` / `AioBlueprintItem` `Pos1`–`Pos2` layouts), `NO BASE SNAPSHOT RECORDED` / `MONITORING X BLOCKS` status indicators in `SecurityDroneScreen` & `AioCommandTabletScreen`, and step-by-step Repair Drone learning documentation in the AIO Guide Book.
  - Added **Soft-Dependency External Multiblock Introspection (`ExternalMultiblockAdapter`)** & **Blueprint Scanner Structure Spec Scan Mode** (`MODE_BOX_SELECT` / `MODE_STRUCTURE_SCAN` via `Shift + Right-Click` air), supporting Patchouli data-driven patterns, Mekanism multiblock cuboids, AE2 Crafting CPUs / Quantum Rings, and Create Fluid Tanks / Item Vaults / Steam Engines with 4-way player-facing alignment and zero hard mod dependencies.
  - Preserved full `BlockState` properties (`Block.UPDATE_ALL` + `BlockState.CODEC`), added runtime state-equivalence checks (ignoring transient `lit`/`powered`/`formed`/`active` states), guarded against Create contraptions/technical blocks while allowing modded `BlockEntity` structures in snapshots (still never overwriting existing `BlockEntity` blocks), and added universal `Capabilities.Item.BLOCK` (`ItemStack.isSameItem`) restocking fallback on the linked Terminal and adjacent inventories.
  - Enforced **Non-Destructive Restore-Only Repair** (`air / replaceable` and `BlockEntity == null` only by default, with `Strict Overwrite` off by default and gated by `mekRepairDroneAllowStrictOverwrite`, still hard-blocking `BlockEntity`, unbreakable, bed, and portal blocks) plus **Live Snapshot Auto-Sync** on authorized owner/teammate `BlockEvent.EntityPlaceEvent` and `BlockEvent.BreakEvent` edits inside the snapshot zone.
  - Added toggleable **Holographic Cyan Wireframe Overlay** (`RepairDroneWireframeRenderer`, `RepairSnapshotOverlayPayload`) rendering the Repair Drone's snapshot bounding box (`#00E5FF`), drone-to-zone dashed link, `MISSING` (`#FF5252`) / `MISMATCHED` (`#FFB300`) discrepancy highlights, and translucent **Ghost-Block Previews** (exact `BlockState` orientation, live target emerald pulse + emitter beam, `Ghost: ON/OFF`, and `pipShowRepairDroneGhostBlocks` config) via `SecurityDroneScreen`, `AioCommandTabletScreen`, and `Toggle Repair Zone Wireframe` keybind.
- **Single-Piece AIO Mek Suit Charging for Mek Followers (`MekFollowerEntity`, `AioMekArmorItem`, `MekSuitEventHandler`):**
  - Equipping any single AIO Mek Suit piece (`HEAD`, `CHEST`, `LEGS`, or `FEET`—no full 4-piece set required) with **Solar Charging** or **Nuclear Core** on a `MekFollowerEntity` now generates FE per tick, charges the follower's internal `FE` buffer up to `100%`, and distributes excess FE to all rechargeable `FE` / `AE2` / `Mekanism` items in its equipment and 18-slot cargo inventory.
- **AIO Security & Repair Drone AI & QOL Overhaul (`AioSecurityDroneEntity`, `SecurityDroneData`, `SecurityDroneScreen`):**
  - Replaced tight idle circling with 4 player-selectable flight/duty modes (`Patrol Perimeter`, `Follow Owner`, `Hover Overwatch`, `Return to Pad / Recall`) plus `<=15%` auto-recall to bound `ChargeStationPlateBlockEntity` (or owner inventory fallback) and `Shift + Right-Click` Charge Station Plate `GlobalPos` binding on `AioSecurityDroneItem`.
  - Added throttled 10-tick perimeter threat scanning (`8–48m` configurable radius, `2–12m` hover altitude) with smooth target tracking, rate-limited `[DRONE ALERT]` Telemetry Visor HUD banners (`MekCalloutPayload`), client-safe Sonar entity highlights (`SonarPulseResultPayload`), `250 FE` / `5s` electric stun/damage arcs, and anti-stuck terrain/water clearance + leaf suffocation immunity.
  - Overhauled `SecurityDroneScreen` with custom Drone Name editing, `OWNER_ONLY` / `TEAM_LOCKED` / `PUBLIC` access locks, battery runtime estimate, one-click flight & combat mode buttons, radius/altitude steppers, and `Sonar` / `Alerts` / `PvP` toggles.
- **Decoupled Picture-in-Picture (PiP) Surveillance & Recon Suite:**
  - **Team Body-Cam & Telemetry Visor HUD:** Live offscreen PiP body-cam feed rendering with Night-Vision and Thermal imaging modes.
  - **AIO Security Camera:** Gimbal pan/tilt camera supporting `1x`–`8x` optical zoom, `P1`–`P4` patrol presets, motion-detection cone, and redstone/comparator output.
  - **Signal Relays & Subspace Antenna:** Basic and Advanced AIO Signal Relays plus Quantum AIO Subspace Antenna for range extension, multi-hop routing, and cross-dimension links.
  - **Encrypted Frequency Channels & AIO Encryption Keycard:** Channel access modes (`PUBLIC`, `OWNER_ONLY`, `TEAM_LOCKED`, `KEYCARD_ONLY`) secured by the AIO Encryption Keycard.
  - **AIO Tactical Table & Storage Drive Archive:** Multi-feed surveillance table with primary viewport controls and Storage Drive snapshot capture/archive playback.
  - **AIO Scout Drone & Drone Docking/Recharge Pad:** Live PiP Scout Drone feed with remote piloting and automated `WP1`–`WP8` waypoint patrol, recharge, and relaunch loops.

---

## [1.0.9] - 2026-12-06

> *Note: Mod code, 2D textures, and 3D voxel models were generated with AI assistance based on original mod concepts, mechanics, and feature designs created by CosmicChew.*

### Added
- **Animated Industrial Steam Turbine Rotor & Central Rotary Rod (`SteamTurbineRenderer` + `MultiblockBlueprintRegistry`):** Redesigned the Steam Turbine interior around a single central vertical rotary rod (`Turbine Rotor` shaft column) with large, pitched radial airfoil impeller blades sweeping through the surrounding air chamber and smoothly interpolating rotation based on live turbine RPM.
- **Contained Internal Steam Particles (`SteamTurbineClientEffects`):** Added rising white `CLOUD` steam wisps strictly inside the sealed turbine chamber around the spinning rotor shaft, dissipating below the glass roof without clipping outside.
- **Dynamic Positional Audio (`SteamTurbineSoundInstance` + `NuclearReactorSoundInstance`):** Added RPM pitch-scaled looping mechanical hum audio to the Industrial Steam Turbine (`aioterminalmod:block.steam_turbine.hum`) and thermal-scaled core fission hum (`aioterminalmod:block.nuclear_reactor.hum`) + high-heat (`>75%`) Geiger counter clicks (`aioterminalmod:block.nuclear_reactor.geiger`) to the Heavy Water Nuclear Reactor.
- **Craftable 2D Structure Blueprints & Duplication (`blank_blueprint`, `nuclear_reactor_blueprint`, `steam_turbine_blueprint`, `battery_bank_blueprint`):** Added `Blank Blueprint` (`Paper + #c:dyes/blue` -> `2x`) and structure-specific schematic blueprints with custom `16x16` blueprint-blue 2D schematic icons, right-click in-world placement silhouette projection (Shift+Right-Click / Shift+Scroll to cycle sizes or clear), AIO Construction Robot compatibility, and `2x` crafting-grid duplication recipes (`Structure Blueprint + Blank Blueprint + #c:dyes/black`).
- **Selectable Steam Turbine Height Presets (`ConstructorRobotScreen`):** Added multi-height Steam Turbine presets (`Compact 3-Rotor`, `Standard 5-Rotor`, `Industrial 7-Rotor`, `High-Output 9-Rotor`, up to `16-Rotor`) with live dimension/stage/flow tooltips in the AIO Construction Robot blueprint selector, placement silhouettes, and BOM calculator.
- **Nuclear Reactor Positional Audio & High-Heat Geiger Clicks (`NuclearReactorSoundInstance` + `NuclearReactorClientAudio`):** Added `aioterminalmod:block.nuclear_reactor.hum` (continuous mono core fission & coolant hum scaling pitch `0.60–1.25` and volume `0.0–0.70` with active fission / core heat), startup/shutdown cues, and periodic `aioterminalmod:block.nuclear_reactor.geiger` clicks above `75%` heat (`40` ticks down to `15` ticks near critical temperature).
- **Closed-Loop Nuclear Steam Cycle & Industrial Steam Turbine (`3×3×3`–`18×18×18`):** Added `Steam` fluid (`aioterminalmod:steam`, `#c:steam`), **Reactor Steam Output Port (`reactor_steam_port`)**, and the variable-size **Industrial Steam Turbine** multiblock (`steam_turbine_controller`, `steam_turbine_port`, `turbine_casing`, `turbine_glass`, `turbine_rotor_blade`, `turbine_copper_coil`) with a central rotary rod column (`3–16` stages), open air clearance, and unified large-scale pitched radial impeller blades whose max Steam flow (`125 mB/t`/stage), thermal efficiency (`+8%`/extra stage up to `2.0x`), FE buffer, and FE/t output scale with `rotorShaftHeight` (live stages/flow/FE/t shown in GUI & Jade), spinning up to `1,800 RPM` (up to `2B FE/t`) with a **100% lossless** closed-loop Heavy Water condenser (`25 mB` Steam -> `1 mB` Heavy Water, auto-pushed from Turbine Ports), a **Throttle / Vent Excess Steam** toggle in the Turbine GUI, interactive **3D Guidebook visualizer** in the `Industrial Steam Turbine` chapter, face-aligned in-world **3D placement silhouette** (`5×5×5`–`18×18×18`) with missing-block diagnostics & completion particles, and built-in **AIO Constructor Robot** (`5×5×5`–`18×18×18`) & **AIO Blueprint Table** (`5×5×5`–`9×9×9`) blueprint support.
- **Chemical Uranium Enrichment, Reprocessing, MOX Fuel & Reactor SCRAM:** Added `Uranium Hexafluoride (UF6)` (`Crusher -> Liquid Mixer -> Centrifuge -> Crystallizer`), `enriched_uranium_pellet`, `depleted_uranium_ingot`, spent fuel rod reprocessing (`depleted_uranium_rod` & `nuclear_waste` -> `reprocessed_uranium_ingot`, `plutonium_pellet`, `lead_dust`), `reprocessed_uranium_rod`, `mox_fuel_rod` (`1.5x` thermal/steam/FE output), inert `vitrified_waste_canister`, Reactor **Auto-SCRAM** (`OFF` / `>85°C` / `<10% Coolant`) + manual **SCRAM**, and `0–15` Redstone Comparator telemetry on Reactors and Ports.
- **Per-Chunk Radiation Contamination, `Nuclear Poisoning` & Shielding:** Added sparse per-dimension `ChunkRadiationSavedData` with exponential half-life recovery cooldowns (`radiationHalfLifeTicks`, 15-min default), `Decontamination Scrubber` (`15x` 3×3 chunk cleanup), `Geiger Counter` (audio clicks + live chunk `mSv/h` & `MM:SS` cooldown HUD), `Lead-Lined Spent Fuel Cask` (18-slot 100% containment), `Rad-Away Injector` (`-400 mSv`), custom `Nuclear Poisoning I–III` (`aioterminalmod:nuclear_poisoning`) & `aioterminalmod:radiation` damage type, **AIO Hazmat Suit** (`20%`/piece, `100%` full set with custom yellow/black 3D armor & matching 2D icons), and **AIO Mek Suit Radiation Shielding Module** (`100%` powered immunity).
- **3-Satellite Orbital Constellation & AIO Mek Suit HUD Minimap:** Added `aio_telemetry_satellite`, persistent per-dimension `AioOrbitalConstellationData` (`SavedData` + `AioOrbitalConstellationSyncPayload`), **Deploy Satellite** launch option in `AioOrbitalSpaceElevatorScreen` (`2.5M FE` + `1,000 mB Heavy Water`), `aio_orbital_minimap_chip` (7th Helmet slot, `[N]` toggle, `[=]` 1x/2x/4x zoom, `5 FE/t`), and `AioOrbitalMinimapHud` (`RegisterGuiLayersEvent` + incremental `DynamicTexture`) scaling from 0-satellite static -> 1-sat cyan terrain -> 2-sat entity radar -> 3+ satellite full-color HD terrain, compass, and live robot/drone/multiblock/ore telemetry.
- **Space-Harvested & Microgravity Resources, Orbital Missions & AIO Elevator Output Port:** Added `aio_elevator_output_port` (27-slot + `16,000 mB` fluid downlink port with auto-ejection), `aio_helium_3` gas (`AIO Helium-3 Gas`), 16 `"AIO "`-prefixed space/microgravity items (`aio_helium_3_canister`, `aio_lunar_ilmenite_regolith`, `aio_deuterium_cryo_ice`, `aio_iridium_ingot`/`plate`, `aio_osmium_ingot`/`plate`, `aio_platinum_ingot`/`dust`, `aio_palladium_ingot`/`dust`, `aio_meteoric_nickel_iron_ingot`, `aio_zblan_optical_fiber`, `aio_zero_g_superalloy_ingot`, `aio_monocrystalline_silicon_boule`, `aio_aerogel_foam_insulation`) with `c:` common tags, **Missions** tab in `AioOrbitalSpaceElevatorScreen` (Lunar Harvest, Asteroid Mining, Microgravity Zero-G Synthesis), downstream Centrifuge/Electrolyzer/Slicer/Alloy Smelter/Crystallizer recipes, and the `aio_orbital_missions` Guidebook chapter.
- **AIO Orbital Space Elevator & 5-Phase Project Assembly:** Added the `11×11×9` Ground Anchor multiblock (`aio_orbital_space_elevator_controller`, `aio_reinforced_titanium_truss`, `aio_carbon_tether_cable_block`, `aio_superconducting_tether_core`, `aio_elevator_input_port`, `aio_heavy_water_cooling_manifold`) with sky-access validation, towering `Y=384+` orbital tether beam + ascending Cargo Shuttle BER animation, interactive 3D Guidebook visualizer, in-world silhouette ghost, `AioConstructorRobotEntity` build support, 12 Project Assembly items across existing machines, and 5 permanent Phase unlocks (`aio_mk2_overclock_module`, `aio_orbital_drop_beacon`, `aio_orbital_solar_receiver`, `aio_quantum_cryo_cell` Tier 4 2h IRL cell, and `aio_orbital_matter_fabricator` + permanent orbital station ring).
- **Holographic Projector Pylon (`holographic_projector_pylon`):** Projects a translucent cyan hard-light **Player Decoy** or **Decoy Turret** `2–8` blocks ahead (`150 FE/t`), taunting hostile Monsters within `24` blocks onto `HologramDecoyEntity` and absorbing hits for `500 FE`.
- **Autonomous Sentry & Structural Repair Micro-Drone (`aio_security_drone`):** Assembled in the Robotic Constructor Workstation with hot-swappable Power Cells, `<=3%` Charge Station Plate docking, AIO Terminal linking, `ExplosionEvent.Detonate` structural block welding, and `24`-block perimeter electric arc defense (`Sentry + Repair`, `Sentry Only`, `Repair Only`).
- **Electromagnetic Mass Driver & Ballistic Cargo Pod Logistics:** Added `mass_driver_launcher`, `mass_driver_catcher`, `titanium_cargo_pod` (`27` stacks + `16,000 mB` fluid `CargoPodData`), and physical ballistic `CargoPodEntity` (`CargoPodRenderer`) flying along a parabolic arc with chunk-forced endpoints, sonic-boom launch ring, Auto-Full/Redstone launch modes, and hydraulic steam-vent reception + auto-ejection.
- **Ionospheric Lightning Spire (`ionospheric_lightning_spire`):** Added a tall conductive spire with thunderstorm blue-violet corona discharge BER (`IonosphericLightningSpireRenderer`), weather-scaled FE + atmospheric `Heavy Water` condensation, `48`-block natural lightning interception (`+250,000 FE` + `+2,000 mB Heavy Water`, zero fire/block damage), and automatic FE/fluid export.
- **Subsurface Seismic Thumper, 3D Holographic Map & Directional Core Drill Rig:** Added `seismic_thumper` (hydraulic piston BER animation, expanding cyan/amber shockwave ring, 30-second `3x3` chunk column `#c:ores` + Crude Oil sampler, rotating 3D wireframe hologram, clickable target UI) and `directional_core_drill` (links to nearby Thumper or manual offset, consumes FE + Water to extract only targeted ore blocks into output/adjacent storage without destroying surrounding terrain), crafted in the Robotic Constructor Workstation.
- **Telemetry Visor Chip (`telemetry_visor_chip`):** Added a 6th Helmet module chip installable in the AIO Workbench and toggleable via `[B]` or the Suit Terminal, featuring a **7-mode target filter** (`All`, `Blocks`, `Mobs`, `Players`, `Blocks + Players`, `Blocks + Mobs`, `Mobs + Players`), `BlockState.FORMED` multiblock sync, passive mob/player telemetry cards, live chunk radiation/cooldown readouts, and depth-disabled X-ray pulse halos within 32 blocks (**Cyan** healthy, **Amber** output full/back-pressured, **Red + ping** starved or incomplete multiblock).
- **Tiered Voltage Power Cables & Universal Cables:** Added 4 new tiers across Power Cables and Universal Cables (**Insulated**, **Jacketed**, **Armored HV**, and **Shielded EHV**) scaling up to **200,000,000 FE/t** energy transfer and up to **512,000 mB/t** fluid transfer on Universal Cables, crafted exclusively from modded materials (`rubber_sheet`, `copper_wire`, `basic_chip`, and `#c:plates/*` for Bronze, Aluminum, Electrum, Steel, Titanium, Silver, and Tungsten Carbide) with zero vanilla shortcuts and fast-break, no-tool-required block properties.
- **Tiered Fluid Pipes:** Added **Copper Fluid Pipe** (`8,000 mB/t`), **PVC Fluid Pipe** (`32,000 mB/t`), and **Silicone Fluid Pipe** (`128,000 mB/t`) with distinct 16×16 pixel-art textures, multipart 3D models/blockstates, self-drop loot tables, and modded-only crafting recipes.
- **Tin Snippers & Copper Wire:** Added reusable **Tin Snippers** (`256` durability, stays in crafting grid) to cut metal plates into **Copper Wire** and reactor/substation parts, plus right-click multiblock inspection on Nuclear Reactors and Power Banks.
- **Variable Multiblock Nuclear Reactor (3×3×3 to 18×18×18):** Added **Reactor Casing**, **Leaded Reactor Glass**, **Graphite Moderator Block**, **Reactor I/O Port**, custom-metric **Fuel Rod Assembly** (`8×16×8`), half-slab **Control Rod Cap** (`12×8×12`), and **Copper Reactor Busbar** (`8×6×8`) with dynamic dimension scanning, fuel/graphite/cap/busbar output scaling, and safe overheat throttling.
- **Multi-Tier Multiblock Capacitor & Transformer Bank (3×3×3 to 18×18×18):** Added **Lead-Acid Capacitor Bank** (`250M` base FE), **Lithium-Ion Battery Bank** (`2.5B` base FE), **Cryo Supercapacitor Bank** (`50B` base FE), and **Tungsten-Carbide Grid Bank** (`1T` base FE) paired with **Transformer Casing**, **Transformer Winding Core**, **Substation Power Port**, and custom-metric **HV Transformer Bushing** (`8×10×8`) using `long`-backed storage and modded-only recipes.
- **AIO Blueprint Scanner (`aio_blueprint_scanner`):** Added `StructureBlueprintData` (`terminalmod:structure_blueprint`, up to `32×32×32` deduplicated block palette), 2-corner in-world selection bounding box, 90-degree rotatable (`Shift + Scroll`) translucent placement ghost (`BlueprintScannerRenderer`), dynamic material tooltips, and direct loading into the **AIO Constructor Robot** Task List & Item List manifest.
- **AIO Constructor Robot, Robotic Constructor Workstation & Modular Power Cells:** Added 7 real-world robotic parts (`titanium_drone_chassis`, `brushless_thruster_rotor`, `optical_lidar_sensor`, `positronic_logic_core`, `precision_servo_actuator`, `micro_hydraulic_gripper`, `high_density_fe_cell`), 3 hot-swappable modular Power Cells (`high_density_li_ion_cell` — `360k FE` / `15m IRL` / `1.0x` / `2.0 blk/s` / `300 FE/t`, `solid_state_graphene_cell` — `720k FE` / `30m IRL` / `1.25x` / `3.3 blk/s` / `450 FE/t`, `supercapacitor_cryo_cell` — `1.44M FE` / `60m IRL` / `1.50x` / `5.0 blk/s` / `600 FE/t`), the FE-powered **Robotic Constructor Workstation** (`aioterminalmod:robotic_assembly` with animated articulated assembly arm BER), and the flying **AIO Constructor Robot** (`AioConstructorRobotEntity`) with dedicated hot-swappable `CELL` slot, 3D phase-flight, insta-mining obstructing blocks directly into cargo, smart cargo audit & Terminal deposit exchange on restock/return, automatic `<=3%` return-to-nearest-`ChargeStationPlate` docking until `100%` recharge, persistent `ConstructorRobotData`, Terminal linking + left-rail **Linked Robots** sub-UI, and a tabbed **Task List / Item List & Cargo** GUI plus AIO Guidebook chapter.
- **AIO Mek Sword, Sword Enchantment Module Chips & Razor Slash:** Added the unbreakable FE-powered **AIO Mek Sword** (`aio_mek_sword`, `16.0` base attack damage / 2× Netherite Sword, `10,000,000 FE` capacity), 7 stackable **Sword Enchantment Module Chips** (**Sharpness V**, **Smite V**, **Bane of Arthropods V**, **Knockback II**, **Fire Aspect II**, **Looting III**, **Sweeping Edge III**) socketable in the **AIO Workbench**, and the **Razor Slash** (`RazorSlashEntity` / `RazorSlashRenderer`) right-click ability (`2,500 FE`) firing a piercing glowing red crescent energy wave—all crafted exclusively from advanced `terminalmod` materials.
- **Nuclear Reactor Multiblock Forming, Diagnostics, Hard Multiblock Gate & 3D Guide Visualizers:** Added `FORMED` state syncing across Nuclear Reactor Controllers, Ports, and Casings with red completion particles and localized notifications on completion, 10-second in-world Shift-right-click structural diagnostics (`ReactorDiagnosticPayload`), a hard multiblock formation requirement (`STATUS_INCOMPLETE`) gating all fuel burn, coolant, FE generation, and capability extraction on Tiered Nuclear Reactors, face-aligned and `Shift + Scroll` size-adjustable (`3×3×3` to `18×18×18`) baked-model placement silhouettes for both Nuclear Reactors and Power Banks (`ReactorSilhouetteRenderer`), scaled full-height checkerboard Fuel Rod + Graphite Moderator interior validation (`+20%` FE/t per adjacent Graphite, proportional Heavy Water consumption), real-time Heavy Water rendering inside the formed reactor chamber (`NuclearReactorRenderer`), and interactive 3D multiblock viewports in the **AIO Guide** (`MultiblockPreviewPipRenderer`) for both Nuclear Reactors and Power Banks (replacing the old Reactor Layer Visuals chapter) with drag orbit, scroll zoom, double-click/`[Rst]` reset, layer slicing, size toggling, and 3D block hover tooltips.
- **AIO Mek Helmet Luck Module Chip:** Added the endgame **Luck Module Chip** (`luck_module_chip`) installable exclusively in the **AIO Mek Helmet** (5th Helmet slot), granting `+10.0` Luck (`minecraft:luck` attribute) for `40 FE/t` with modded-only crafting progression.

### Changed
- **AIO Hazmat Suit Custom 3D Armor & Matching 2D Icons (`HazmatArmorItem` + `aio_hazmat`):** Replaced placeholder AIO Mek Suit armor visuals and plain yellow item icons with a custom safety-yellow suit featuring a bluish glass visor faceplate, matte black chemical-resistant gloves, yellow trousers with dark knee seams, and matte black boots with yellow cuffs—and upgraded the 4-piece full-set bonus from `95%` to **100% Radiation Shielding** (`20%`/piece partial).
- **Steam Turbine Rotor-Height Throughput & FE/t Scaling (`SteamTurbineMultiblock` + `SteamTurbineControllerBlockEntity` + Jade):** Balanced Steam consumption (`125 mB/t` per rotor stage), thermal-to-FE efficiency (`+8%` per extra stage up to `2.0x`), internal FE buffer (`+25M FE`/stage), and FE/t output to scale with `rotorShaftHeight` while preserving a 100% lossless (`25 mB Steam -> 1 mB Heavy Water`) closed loop with the Nuclear Reactor, plus live Rotor Stages, Steam Flow, and FE/t telemetry in the Turbine GUI and Jade overlay.
- **3D Impeller Turbine Rotor, Spinning BER, Exhaust Plumes & Pitch-Scaled Hum (`SteamTurbineRenderer` + `SteamTurbineSoundInstance`):** Redesigned `turbine_rotor_blade` into a multi-stage pitched 3D industrial impeller (`6×16×6` reinforced hub + bearing collars + 3 tiers of `22.5°` angled blades) with `FORMED` blockstate toggling (`TurbineRotorBladeBlock`), dynamic RPM-driven `SteamTurbineRenderer` animation visible through Turbine Glass, RPM-scaled rising steam exhaust plumes & interior wisps (`SteamTurbineClientEffects`), and a pitch/volume-scaled looping mono `SteamTurbineSoundInstance` (`aioterminalmod:block.steam_turbine.hum`).
- **AIO Constructor Robot Live BOM, Request Missing, Craft Missing & Missing-Position Highlighting:** Enhanced the Constructor Robot `Items` tab with rendered `ItemStack` icons, live `Ready` / `Missing X` summary badge, `Available / Required (-Missing)` counts, `⚙` craftable indicators, **Request Missing** Terminal restock feedback (`aioterminalmod.message.robot.*`), **Craft Missing** batch autocrafting via the linked AIO Terminal (`AutocraftEngine.executeBatchCraftForRobot` + `ACTION_CRAFT_MISSING`), and a **Highlight Missing (`HL: On/Off`)** wireframe toggle in `ConstructorRobotGhostRenderer`.
- **Unified Multiblock Pattern Registry (`AioMultiblockRegistry` + `AioMultiblockDefinition`):** Consolidated all controller-based multiblock structures (`nuclear_reactor`, `power_bank`, `space_elevator`, and `steam_turbine`) into `AioMultiblockRegistry` / `AioMultiblockDefinition` as the single source of truth feeding the AIO Guide 3D visualizers, Construction Robot ordered placement plans & BOMs, and `IMultiblockPreviewProvider` / `MultiblockSilhouetteRenderer`.
- **Unified Multiblock 3D Silhouette & Diagnostic Framework (`IMultiblockPreviewProvider` + `MultiblockSilhouetteRenderer`):** Consolidated all multiblock controllers (`NuclearReactorBlock`, `SteamTurbineControllerBlock`, `PowerBankBlock`, and `AioSpaceElevatorControllerBlock`) onto the shared `IMultiblockPreviewProvider` and `MultiblockSilhouetteRenderer` pipeline for face-aligned 3D placement silhouettes, size preset stepping, auto-clear on formation, red completion particles, and 10-second in-world missing-block diagnostics (including `AioSpaceElevatorControllerBlockEntity` diagnostic highlights and formed feedback).
- **Creative Storage Cells Dynamic 10K Auto-Population & Replenishment:** Updated `creative_disk_drive` and `creative_fluid_drive` (and `creative_handheld_terminal` / `creative_terminal` default drives) to lazily cache and dynamically populate **10,000 (10K)** of every non-creative `aioterminalmod` item (excluding creative-only cells/blocks/terminals while preserving survival items such as `creative_flight_card`) and **10,000 mB (10K)** of Water, Lava, Milk, and every `aioterminalmod` source fluid, maintaining constant 10K replenishment on extraction.
- **Solar Panel & Nuclear Reactor Power Rebalance:** Rebalanced Solar Panels (**200,000** to **1,600,000 FE/t**, 2× the Nether Star Generator base) and Nuclear Reactors (**4,800,000** to **50,000,000 FE/t** base, 3× Ultimate Solar and scaling higher in multiblock mode) with `long`-safe energy addition to prevent integer overflow.
- **AIO Mek Suit Workbench Grid & Labels:** Updated the Chestplate module bay to a non-overlapping 3-top / 2-bottom 5-slot grid with `42×38` card frames, `CHESTPLATE MODULES (5)` header, and updated bay labels.
- **Nuclear Reactor Coolant & Output-Full Standby Rebalance:** Rebalanced Basic–Ultimate Heavy Water consumption rates to a smooth sub-linear curve (`base + ceil(sqrt(rods) * tierFactor)`), added `STATUS_OUTPUT_FULL` standby when Steam or FE buffers are full, and scaled Steam output (`1 mB` Heavy Water -> `25 mB` Steam).
- **18×18×18 Multiblock Scanning, Silhouette Alignment & Cable Transfer:** Replaced 1D shell walks with 3D BFS `MultiblockHelper.scanConnectedShell(...)`, fixed `ReactorSilhouetteRenderer` auto-snap alignment on Controllers & Ports, ensured immediate multiblock formation on Robot completion, and fixed Universal Cable FE transfer across Reactor and Power Bank ports.

### Fixed
- **Steam Turbine Layout Sync (`MultiblockBlueprintRegistry` + `RobotBlueprintHelper` + `GuidebookScreen`):** Synced the Industrial Steam Turbine Construction Robot blueprint, BOM counts, in-world silhouette, and 3D AIO Guide visualizer with the central rotary rod + open blade-clearance layout.
- **Asset & Texture Fixes (`turbine_rotor_blade_formed.json` + `hazmat_*.png`):** Added the missing `"particle"` texture reference to `turbine_rotor_blade_formed.json` and fixed invisible/zero-alpha 2D Hazmat Suit Creative Menu icons.
- **Audit & Hardening (Robot Chunk/Dimension Guards, Anti-Voiding Craft Overflow, Side-Safety & Silhouette Cleanup):** Added `level.isLoaded(...)` and `isSameDimension(...)` guards across `AioConstructorRobotEntity` and `ConstructorRobotActionPayload`, prevented item voiding on `AutocraftEngine.executeBatchCraftForRobot` overflow by dropping excess items at the robot, removed top-level client imports from common multiblock port/controller blocks, and added `LevelEvent.Unload` / `ClientPlayerNetworkEvent.LoggingOut` cleanup in `MultiblockSilhouetteRenderer`.
- **Invisibility & Soul Speed Card 2D Graphics:** Replaced duplicate/placeholder card icons with dedicated 16×16 pixel-art textures for **Invisibility Card** (`invisibility_card.png`) and **Soul Speed Card** (`soul_speed_card.png`).
- **Repository Code Quality, Deduplication & Guidebook Sync:** Consolidated shared 6-way conduit `VoxelShape`/direction helpers (`AbstractConduitBlock`), multiblock shell-expansion (`MultiblockHelper`), port controller delegation (`AbstractPortBlockEntity`), crusher block/menu/screen bases (`AbstractCrusherBlock`, `AbstractCrusherMenu`, `AbstractCrusherScreen`), `StorageNetwork`/`AttachedStorageBus` conduit-access guards and insertion passes, and Mek Suit slot lookup/mutation helpers; cached reflective handles in soft-dependency bridges (`AE2Compat`, `MekanismCompat`, `FtbSecurityCompat`), removed unused `recipe/ModRecipes` and duplicate/unused imports, fixed `PowerCableBlock` / `ModCommands` tier capacity reporting, and synchronized AIO Workbench/Guidebook documentation for the 5-slot Chestplate (`Invisibility`) and 2-slot Boots (`Soul Speed`).
- **Standalone NeoForge JEI Sync Guard (`TerminalScreen`):** Guarded `TerminalJeiPlugin` filter sync calls, sync-mode toggle, and tooltip with `ModList.get().isLoaded("jei")` so clicking or using the JEI Sync button without JEI installed never triggers `NoClassDefFoundError`.
- **AIO Mek Suit Workbench Card Spacing & Label Scaling (`AioWorkbenchMenu`, `AioWorkbenchScreen`):** Widened the Workbench GUI (`296×240`) with `40px` module cards spaced by `4px` horizontal and `10px` vertical gaps (`MODULE_SLOT_X`/`MODULE_SLOT_Y` synced in lockstep with card frames and hover hitboxes) and added dynamic `Matrix3x2fStack` label scaling in `drawCenteredMiniLabel` so module labels (`Nightvision`, `Auto-Feed`, `Telemetry`, `Luck`, `No Knockback`, etc.) fit crisply without border overlap or mid-word truncation.
- **Radiation Shielding Module 2D Pixel Art (`radiation_shielding_module.png`):** Replaced the placeholder icon with a custom 16×16 lead-lined circuit card featuring dark gunmetal casing, hazard amber/olive-green perimeter trim, brass corner pins, gold contact traces, and a glowing neon yellow-green radioactive trefoil emblem.
- **Independent Cross-Dimension Deployment Limits & Server-Authoritative Recall (`DeployedUnitTracker`, `DeployedUnitCountSyncPayload`, `AioCommandTabletScreen`, `ServerConfig`):** Added persistent server-authoritative `DeployedUnitTracker` (`ModAttachments.DEPLOYED_UNIT_TRACKER`) tracking independent per-player `UUID` deployment caps across all dimensions and unloaded chunks for **AIO Mek Followers** (`maxActiveMekFollowersPerPlayer`, default `5`), **Security & Repair Drones** (`maxDeployedSecurityRepairDronesPerPlayer`, default `2`), and **Constructor Robots** (`maxDeployedDronesPerPlayer`, default `2`), with zero cross-counting, automatic loaded-chunk reconciliation, clean item-preserving cap rejection messages, live S2C `DeployedUnitCountSyncPayload` updates (including on `ModConfigEvent.Reloading`), and four server-authoritative recall actions (**Recall All**, **Recall Security and Repair Drone**, **Recall AIO Mek Followers**, **Recall AIO Construction Robot**) in `AioCommandTabletScreen`.

---
## [1.0.8] - 2026-12-04

### Added — Materials, Ores & Fluids
- **Real-World Ores & Custom Harvest Tag Gating:** Added Overworld stone and deepslate ores (with worldgen features & biome modifiers), raw ores, dusts, ingots, nuggets, plates, and storage blocks for **Zinc (Sphalerite)**, **Lead (Galena)**, **Aluminum (Bauxite)**, **Silver**, **Nickel (Pentlandite)**, **Lithium (Spodumene)**, **Graphite**, **Titanium (Ilmenite)** (Netherite Pickaxe), **Tungsten (Wolframite)**, **Uranium (Pitchblende)**, **Corundum** (Ruby & Sapphire), and **Kimberlite** (Industrial Diamond), gated by a custom NeoForge block tag ladder (`terminalmod:needs_titanium_drill`, `terminalmod:needs_tungsten_drill`, `terminalmod:needs_diamond_drill`).
- **Unified Tin, Gold Dust & Vanilla Plates:** Unified existing **Tin** into the central enum-driven material system with full `tin_nugget` (9:1 / 1:9 recipes, texture, model, `#c:nuggets/tin`) and `tin_plate` support, added **Gold Dust** (`terminalmod:gold_dust`, `#c:dusts/gold`, 1:1 Smelting & Blasting into Gold Ingots), and added Copper, Iron, Gold, and Netherite plates.
- **Industrial Alloys, Fabrics, Fibers, Plastics & Fluids:** Added 8 alloys (**Bronze**, **Brass**, **Steel**, **Invar**, **Electrum**, **Solder**, **Ferro-Copper**, **Tungsten Carbide**), 22 gems/carbon/polymer/textile materials (including Ruby, Sapphire, Silicon Boule/Wafer, Industrial Diamond, Carbon Fiber/Plate, Fiberglass, Silk Fabric, Aramid Weave, Rubber Sheet, Polyethylene, Polycarbonate), 8 industrial fluids (**Crude Oil**, **Naphtha**, **Ethylene**, **Liquid Polymer**, **Sulfuric Acid**, **Hydraulic Fluid**, **Heavy Water**, **Latex**), and **Tiered Hammers** (Iron, Bronze, Steel, Titanium) for early 2-ingot-to-1-plate crafting.
- **Worldgen Bio-Resources & Oil Pockets:** Added **Rubber Trees** (yielding Unprocessed Resin), underground **Crude Oil** pockets extractable with the existing Fluid Pump, and **Industrial Hemp** & **Mulberry** crops with full support for Terminal agriculture sockets.

### Added — Tiered Machines
- **Unified 4-Tier Processing Machines (`Basic`, `Advanced`, `Elite`, `Ultimate`):** Added tiered **Alloy Smelter** (order-independent 3-input alloying + optional byproduct slot, including powder-metallurgy **Ferro-Copper** from Iron + Copper Dust), **Liquid Mixer** (2-fluid + item catalyst blending for Hydraulic Fluid, Heavy Water, Sulfuric Acid, Liquid Polymer, Polyethylene, and Rubber), **Centrifuge** (Crude Oil fractionation into Naphtha + Ethylene, ore separation, Carbon/Aramid/Silk fiber spinning, and Depleted Uranium Rod reprocessing), **Crystallizer** (Ruby, Sapphire, Silicon Boule, and Industrial Diamond growth), **Slicer** (automated 1:1 ingot-to-plate and Silicon Wafer cutting), **Electrolyzer**, and **Distillation Refinery**.
- **Tier Scaling & Strict Modded Progression:** Scales cleanly from `Basic` (`1.0x`, `20 FE/t`, `20K FE`) through `Advanced` (`2.0x`, `60 FE/t`, `80K FE`), `Elite` (`4.0x`, `180 FE/t`, `320K FE`), and `Ultimate` (`8.0x`, `500 FE/t`, `1.28M FE`), chaining each previous tier in the center with strictly modded Phase 1–2 materials, sided NeoForge Item/Fluid/Energy capabilities, and JEI recipe categories with `+` transfer support.

### Added — Tools, Power & Storage
- **Tiered Powered Mining Drills:** Added the 4-tier FE-powered drill ladder (**Titanium Drill** → **Tungsten Carbide Drill** → **Industrial Diamond Drill** → **Ultimate Drill** with toggleable 3×3 area mining) transitioning smoothly from a Netherite Pickaxe mining Titanium Ore, with zero-breakage FE pause protection.
- **Tiered Solar Panels (`Basic` → `Ultimate`):** Added passive daytime photovoltaic generators (`64` to `4,096 FE/t`) with sky-visibility checks, weather attenuation, and bottom/side FE auto-push.
- **Tiered Nuclear Reactors (`Basic` → `Ultimate`):** Added high-output reactors (`1,500` to `100,000 FE/t`) consuming **Uranium Fuel Rods** (producing recyclable **Depleted Uranium Rods**) and **Heavy Water** coolant (`16,000 mB` tank), with **Safe Overheat Throttling** (never explodes or griefs) and Redstone Control modes.
- **Tiered Charge Station Plates (`Basic` → `Ultimate`):** Added floor-mounted induction pads (`2,000` to `250,000 FE/t`) that rapidly charge worn armor, drills, Handheld Terminals, and inventory FE items when stood upon with spark particle and sound feedback.
- **Tiered Generators (Copper → Nether Star):**
  - Added 7 new chained generator tiers (`copper_generator`, `iron_generator`, `gold_generator`, `emerald_generator`, `diamond_generator`, `netherite_generator`, `nether_star_generator`) with custom 16×16 pixel-art textures (top, bottom, side, front off, front lit), scaled internal buffers/tanks, `GeneratorTier` GUI styling & 32-bit rate sync, Speed & Efficiency Upgrade support, built-in item Charge Slot, NeoForge 26.1.2 `Energy`/`Fluid`/`Item` capabilities, `WrenchItem`, `NetworkSecurityHelper`, `FtbSecurityCompat`, `Jade` tooltips, and pickaxe tags/loot tables.
  - Copper through Netherite tiers are **Lava-only** (`40,000 mB` / `500 FE/t` / `500K FE` buffer up to `1,280,000 mB` / `25,000 FE/t` / `25M FE` buffer), with `netherite_generator` crafted exclusively in a **Smithing Table** from `diamond_generator` + Netherite Upgrade Smithing Template + `#c:ingots/netherite`.
  - `nether_star_generator` burns `minecraft:nether_star` at `100,000 FE/t` base with a `100,000,000 FE` internal buffer.
- **Tiered Fluid Tanks (Copper → Netherite):**
  - Added 6 new tiered fluid tank blocks & items (`copper_fluid_tank` at `40,000 mB`/block through `netherite_fluid_tank` at `1,280,000 mB`/block) with distinct tier-framed 16×16 translucent pixel-art textures, multipart connected faces, and composite special item fluid rendering.
  - Enforced same-tier multiblock merging (up to `3×3×32`), full `FluidTankRenderer`, `FluidTankItemRenderer`, `TankValveBlockEntity`, `FluidPipeBlockEntity`, `UniversalCableBlockEntity`, `Jade`, `WrenchItem`, `Capabilities.Fluid.BLOCK`, and `copy_components` loot table support (`terminalmod:stored_fluid`, `minecraft:custom_data`).
  - `netherite_fluid_tank` is crafted exclusively in a **Smithing Table** from `diamond_fluid_tank` + Netherite Upgrade Smithing Template + `#c:ingots/netherite`, preserving stored fluid data components.
- **Mob Grinder Canister Durability & Essence Recharging:**
  - Added configurable tiered durability to all sealed Mob Canisters (`stacksTo(1)` with live durability bar & `terminalmod:canister_damage` DataComponent): **750 cycles** for Standard Hostile Mobs (`mobCanisterStandardDurability`), **350 cycles** for Mid-Tier / Nether / High-Value Mobs (`mobCanisterMidTierDurability`), and **75 cycles** for Rare / Boss Mobs (`mobCanisterBossDurability`).
  - Each completed Mob Grinder cycle in `TerminalBlockEntity` consumes 1 durability; at 0 durability canisters become **Depleted** without being destroyed and safely pause grinding.
  - Added Essence recharging to `CompressionMachineBlockEntity`: insert a damaged or depleted `[Mob] Canister` with matching `[Mob] Essence` to restore durability proportionally (`16x` matching Essence = 100%, configurable via `mobCanisterRechargeEssenceCost`) with no new Mob Core, signature drops, or XP required.
  - Updated `MobCanisterItem` hover tooltips, `CompressionMachineScreen` recharge indicators, `TerminalScreen` Mob Grinder durability bar & depleted banner, and the AIO Terminal Guidebook Mob Grinding chapter.

### Added — AIO Mek Suit
- **Modular Powered Exosuit:** Added 5 intermediate engineering sub-components (**Micro-Servo**, **Hydraulic Actuator**, **Ballistic Liner**, **Exoskeleton Frame**, **Mek Power Core**), a fire-resistant 4-piece **AIO Mek Suit** (`10,000,000 FE` per piece / `40M FE` set) with zero durability loss, FE-based damage shielding, custom 3D humanoid armor textures with emissive cyan overlays, first-person suit arm rendering (`AioMekArmRenderer`), and the final far-right `AIO Mek Suit` Challenge advancement.
- **Built-In Suit Terminal & Solar+ Inventory Power Sharing:** Added a self-contained Helmet-integrated Suit Terminal hotkey (default `[M]`, rebindable under `AIO Terminal`) with its exclusive left-rail modular toggle panel, configurable above-Netherite breaking power, Solar/Nuclear passive FE generation across all 4 equipped pieces, and passive **Inventory Power Sharing** gated strictly to **Solar** or **Nuclear** tier suit pieces — automatically charging FE (`Capabilities.Energy.ITEM`), AE2 (`2 FE = 1 AE`), and Mekanism Joules (`1 FE = 2.5 J`) items across main inventory, hotbar, offhand, and Curios slots (configurable via `mekSuitInventoryShareFePerTick`) while deducting the exact FE transferred.
- **AIO Workbench — 3D Cybernetic Workstation, Tier Upgrades & Per-Piece Modular Cards:** Added the custom 3D **AIO Workbench** (`terminalmod:aio_workbench`) featuring 5 unique task-specific cybernetic textures (Diagnostic, Split-Screen, and Telemetry back-panel monitors, PCB blueprint workspace mat, and raised cybernetic pedestal) with viewer-oriented UVs and 26.1.2 bounding compliance, a dedicated **Charge Tier Upgrade** slot (`SLOT_TIER` supporting Solar/Nuclear upgrades on all 4 armor pieces while preserving 100% of stored FE, modular cards, toggle states, sonar mode, speed scale, enchantments, and custom names; removed the vanilla crafting table tier recipe `mek_suit_module_install.json`), and dynamic per-piece module bays — **Helmet (4):** Nightvision, Auto-Feed, Waterbreathing, Sonar Pulse; **Chestplate (4):** Fire Resist, Knockback Resist, Strength (`terminalmod:strength_card`), Creative Flight; **Leggings (2):** Step-Up, Movement Speed (1x–10x); **Boots (2):** Liquid Walking, Fire Resist.
- **Data-Driven Auto-Feed:** Updated the Helmet **Auto-Feed Card** to detect vanilla and modded foods via `#c:foods` / `DataComponents.FOOD`, strictly exclude potions (`#c:potions`, `PotionItem`, `DataComponents.POTION_CONTENTS`), consume items cleanly via `ItemStack#finishUsingItem` (preserving modded food effects & container remainders), drain `100 FE` per feed, and sync inventory updates immediately.
- **Sonar Pulse Card (`terminalmod:sonar_pulse_card`):** Added a 5-mode (`OFF` → `MOBS` → `ORES` → `PLAYERS` → `ALL`) active radar card triggered via keybind (default `[V]`, `5,000 FE`, `10s` cooldown, configurable in `terminalmod-common.toml`) featuring an animated expanding cyan ground ripple, 30s ambient Mob Glowing, 30s depth-disabled `#c:ores` wireframe outlines (auto-removed when mined), and caster-only depth-disabled Player outlines with a soft red/amber action-bar alert to pulsed players (no Glowing effect).

### Compatibility
- Standardized all new ores, raw materials, dusts, ingots, nuggets, plates, gems, storage blocks, and fluids under NeoForge `c:` common tags and exposed standard `ItemHandler`, `FluidHandler`, and `EnergyStorage` capabilities for plug-and-play modpack (ATM11) integration.
- Kept all third-party integrations (**FTB Teams / FTB Chunks**, **JEI**, **Jade**, **Curios**, **AE2**, and **Mekanism**) strictly behind `ModList.get().isLoaded(...)` soft-dependency guards.

### Changed
- **Netherite Storage Drives → Smithing Table Only:** Removed all `crafting_shaped` and `*_upgrade.json` recipes for `netherite_disk_drive`, `netherite_fluid_drive`, and `netherite_power_drive`, replacing them exclusively with `minecraft:smithing_transform` recipes (Diamond Drive + Netherite Upgrade Smithing Template + `#c:ingots/netherite`) that preserve 100% of stored items, fluids, partition rules, and FE via Data Component transfer.
- **AIO Terminal Guidebook:** Added 5 new chapters covering Real-World Materials & Ores, Tiered Processing Machines, Pickaxe-to-Drill Progression, Power & Charging, and the expanded 6-page **AIO Mek Suit** chapter (documenting the AIO Workbench, per-piece module compatibility, Suit Terminal left-rail panel, Solar+ FE/AE/J Inventory Power Sharing, Sonar Pulse, and final Challenge advancement), and updated Power & Cables, Fluid Tanks, Getting Started, Disk Workbench, and the interactive Recipe Catalog.

### Fixed
- **AIO Mek Suit Charging Equip SFX Spam & Item Duplication (Survival & Creative):**
  - Fixed armor equip/unequip cycling, SFX spam, and item duplication during active charging in Survival mode by mutating live item stack energy components in-place (`EnergyChargeHelper.chargeInPlace`) instead of replacing inventory slots.
  - Fixed Creative-mode equip SFX spam and armor duplication caused by vanilla client-authoritative Creative inventory sync races by bypassing per-tick passive Solar/Nuclear charging, Inventory Power Sharing (`MekSuitEventHandler`), and Charge Station Plate energy writes (`ChargeStationPlateBlockEntity`) for players in Creative mode.
- **Startup, Recipe & Plugin Errors:** Resolved 5 critical launch and recipe errors across `MekSuitModuleRecipe`, Jade plugin integration, fluid parsing, the distilling recipe list, and `RecipeManager` startup warnings.
- **Nested Root Transaction Server Tick Crash (Item Pipes & Attached Storage Networks):**
  - Fixed an `IllegalStateException` server tick crash on Minecraft 26.1.2 / NeoForge when `ItemPipeBlockEntity` opened a root `Transaction` and called into `TerminalBlockEntity`'s `ResourceHandler<ItemResource>`, which previously routed through `IItemHandler.of(...)` / `ItemResourceHandlerAdapter` (`ItemUtil.insertItemReturnRemaining`) and attempted to open a second root `Transaction` on the same thread.
  - Propagated `TransactionContext` through `TerminalBlockEntity` (`itemResourceHandler`, `insertItemInternal`, `divertToAdjacentInventories`), `TerminalMenu` (`canAcceptItem`, `depositItemFromExternal`), and `StorageNetwork` (`insertItemToAttached`, `extractItemFromAttached`), interacting directly with `ResourceHandler<ItemResource>` via nested `Transaction.open(tx)` blocks so commit/rollback semantics are strictly preserved with no item duping or voiding.
  - Fixed additional nested root transaction bugs discovered during the transfer audit in `ItemPipeBlockEntity.flushInternalBuffer` (opening `extTx` as a child of `insTx`), `UniversalCableBlockEntity` (`getItemResourceHandler` -> `routeItemToConsumers` propagating `TransactionContext`), `EnergyCellBlockEntity` (`isValidChargeItem` / `isValidDrainItem` nesting inside active transactions), and `DiskWorkbenchBlockEntity.divertToAdjacent`.
- **Missing Crusher Recipes, JEI Sync & Output Stack Safety (Basic & Induction Crushers):**
  - Added Raw Metal Storage Block crushing recipes using `#c:storage_blocks/raw_*` tags yielding **18 dusts** each: Block of Raw Tin (`18x Tin Dust`), Block of Raw Copper (`18x Copper Dust`), Block of Raw Iron (`18x Iron Dust`), and Block of Raw Gold (`18x Gold Dust`).
  - Added Gold Ore (`#c:ores/gold` -> `2x Gold Dust`) and Raw Gold (`#c:raw_materials/gold` -> `2x Gold Dust`) crushing recipes, and verified Tin Ore (`#c:ores/tin`, including `tin_ore` and `deepslate_tin_ore` -> `2x Tin Dust`) and `#c:storage_blocks/raw_tin` tags.
  - Fixed missing `OnDatapackSyncEvent` recipe sync (`event.sendRecipes(ModRecipeTypes.CRUSHING.get())`) so all Crusher recipes reliably sync to clients and display in JEI on both singleplayer and dedicated servers, updated `CrushingRecipeCategory` tooltips to display per-recipe Basic/Induction durations and pressure costs, hardened output slot capacity checks for 18-dust stacks, and updated the in-game AIO Guidebook Crusher entries.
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
