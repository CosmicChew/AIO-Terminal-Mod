# AIO Terminal (`aioterminalmod`)

An all-in-one logistics, storage, fluid, energy, nuclear/steam, robotics, and orbital tech mod built for **Minecraft 26.1.2** on **NeoForge**.

> **Status:** v1.0.9 Release — Actively developed by [CosmicChew](https://github.com/CosmicChew).

---

## Development & Inspiration Note

**AIO Terminal** is built with AI assistance across code and visual assets (including 2D pixel art, icons, and 3D block/item models), while every concept, mechanic, and system design comes from my own ideas and passion for tech mods. Treat it as a playable workshop build and prototype—modders and pack makers are welcome to explore how it works, draw inspiration from the mechanics, and adapt ideas into their own projects.

---

## Key Features

- **Central & Portable Terminals:** Manage items, fluids, and energy from placeable or handheld Terminals (in 16 stained glass colors), complete with `@modid` search, integrated crafting, Wireless Cards, `9×9` Magnet Cards, **Curios** slot support, and Private/Public + FTB Teams/FTB Chunks security.
- **Tiered Drives, Drive Bay & Disk Workbench:** Scale Item, Fluid, and Power Bank drives from Copper to Netherite (Smithing Table upgrades preserving contents and data components) and Creative inside a **16-Slot Drive Bay**, with a 3-tab **Disk Workbench** for transfers, partitioning (`#tag`, `item:id`, `@modid`, NBT), and purging.
- **Real-World Ores, Processing & Tools:** Mine and process 12 real-world ores/resources (Zinc, Lead, Aluminum, Silver, Nickel, Lithium, Graphite, Tin, Titanium, Tungsten, Uranium, Corundum, and Kimberlite) with a custom drill harvest ladder, **Basic & Induction Crushers**, 4-tier processing machines (**Alloy Smelter**, **Liquid Mixer**, **Centrifuge**, **Crystallizer**, **Slicer**, **Electrolyzer**, **Distillation Refinery**), **Rubber Trees**, **Crude Oil**, **Hammers**, and reusable **Tin Snippers** (`256` durability) for cutting **Copper Wire** and inspecting multiblocks.
- **Tiered Cables, Fluid Pipes & Rebalanced Power:** Route power and fluids using **Insulated**, **Jacketed**, **Armored HV**, and **Shielded EHV** Power and Universal Cables (up to **200,000,000 FE/t** and **512,000 mB/t**), **Copper**, **PVC**, and **Silicone** Fluid Pipes, multiblock fluid tanks (`3×3×32`), **Fluid Pumps**, and rebalanced Generators, Solar Panels (`200k–1.6M FE/t`), and Nuclear Reactors (`4.8M–50M FE/t` base) with `long`-safe energy clamping.
- **18×18×18 Multiblock Reactors & Capacitor/Transformer Banks:** Build variable `3×3×3` to `18×18×18` Nuclear Reactors (with Reactor Casing, Leaded Glass, Graphite Moderators, I/O Ports, `8×16×8` Fuel Rod Assemblies, `12×8×12` Control Rod Caps, and `8×6×8` Copper Busbars) and `long`-backed Capacitor/Transformer Banks (**Lead-Acid**, **Lithium-Ion**, **Cryo Supercapacitor**, and **Tungsten-Carbide Grid** up to `1T` base FE, with Transformer Cores, Substation Ports, and `8×10×8` HV Bushings). All new conduits and multiblock blocks use fast-break, no-tool-required properties and modded-only recipes.
- **Modular Agriculture, Mob Grinding & AIO Mek Suit:** Socket 28 isolated `9×9` crop/forest chips, run Mob Canister grinding with durability and Essence recharging, and equip the 4-piece **AIO Mek Suit** (`10M FE` per piece / `40M FE` set) with first-person arm rendering, **FE / AE2 / Mekanism J** inventory power sharing, **Sonar Pulse**, and **AIO Workbench** customization.

---

## Requirements & Integrations

- **Minecraft:** `26.1.2`
- **Mod Loader:** NeoForge (`26.1.2`)
- **Java:** Java 25 (Eclipse Temurin JDK 25 recommended for building from source)
- **Soft Dependencies (Optional):** Curios API, JEI, Jade, FTB Teams / FTB Chunks, Applied Energistics 2, Mekanism, and Sophisticated Core / Backpacks / Storage (all guarded behind `ModList.get().isLoaded(...)`).

---

## Building from Source



Clone the repository:
```bash

git clone https://github.com/CosmicChew/AIO-Terminal-Mod.git

cd AIO-Terminal-Mod

```



2. Build the project using Gradle:

```bash

./gradlew build

```

Or on Windows:

```cmd

.\gradlew.bat build

```



3. Built release artifact:
   - Output JAR: `build/libs/AIOTerminalMod-1.0.9.jar`

---

## Changelog

Detailed release notes and version history are documented in [CHANGELOG.md](CHANGELOG.md). Technical build metadata and checksums can be found in [BUILD_HISTORY.md](BUILD_HISTORY.md).

Output JAR: `build/libs/terminalmod-1.0.9.jar`
