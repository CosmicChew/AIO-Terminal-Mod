# AIO Terminal (`terminalmod`)

An all-in-one logistics, storage, fluid, energy, and modular agriculture mod built for **Minecraft 26.1.2** on **NeoForge**.

> **Status:** Tech Demo (v1.0.5) — Actively developed by [CosmicChew](https://github.com/CosmicChew).

---

## Features

- **Handheld & Placeable Terminals:** Unified access to connected storage networks with clean, AE2-inspired interface layouts and **Curios** slot integration.
  - Multi-slot usability: Operable from Main Hand, Offhand, Hotbar, or Curios terminal slot.
  - Configurable hotkey: Press **`[K]`** (default keybind, rebindable in Options -> Controls) to toggle the terminal interface from anywhere.
  - Dual drive bays: Accepts any combination of Item and Fluid Storage Drives.
  - Integrated 3x3 crafting grid: Positioned directly under the inventory with live recipe evaluation and safety item return on close.
  - Smooth vertical scrolling: Mouse-wheel scrolling and draggable thumb for browsing extensive inventories.

- **Fluid Multiblock Tanks:** Scalable multiblock fluid storage engineered for high-capacity base logistics.
  - Dynamic multiblock formation with structural validation and valve ports.
  - Integrated fluid capability support for automated piping and bucket interactions.

- **Energy & Universal Cables:** Generation blocks, universal conduits, and a creative-only energy cell for testing power networks.
  - Solid and fluid fuel generators for early-to-midgame energy production.
  - Universal power cables, fluid pipes, and item pipes with configurable side modes.
  - **Creative Energy Cell:** Infinite power source providing unlimited FE storage and extraction, actively pushing unlimited FE to adjacent acceptors across all 6 faces every tick.

- **Modular Agriculture System:** 28 modular agriculture sockets for compact, automated crop and resource production.
  - Dedicated socket bays supporting 19 crops/fungi and 9 forest tree species.
  - Isolated 9x9 plot grid memory and independent growth stage tracking per farm module.
  - Automatic harvesting and direct insertion into connected terminal storage drives.

- **Admin & Testing Utilities:** Server command support to fill a held empty tank with any registered fluid.
  - Command: `/terminalmod filltank <fluid>` (aliases: `/aioterminal filltank`, `/filltank`).
  - Requires Operator permission level 2.
  - Tab completion for all registered non-empty fluids in `BuiltInRegistries.FLUID` (e.g., `minecraft:water`, `minecraft:lava`).
  - Instantly fills held tank to maximum capacity (20,000 mB) with full DataComponent and NBT persistence.

- **Tiered Infinite Disk Drives:**
  - Item Drives: Holds an infinite quantity (`Long.MAX_VALUE`) per slot with strict DataComponent / NBT preservation.
    - Copper (32 slots), Iron (64 slots), Gold (128 slots), Emerald (256 slots), Diamond (512 slots), Netherite (Omni-Slot).
  - Fluid Drives: Dedicated fluid storage per slot with infinite capacity ($1000\text{ mB} = 1\text{ Bucket}$).
    - Right-click with empty bucket to extract, filled bucket to deposit.
    - Tiers scale from Copper (32 types) up to Netherite (Omni-Fluid).

---

## Requirements

- **Minecraft:** `26.1.2`
- **Mod Loader:** NeoForge (`26.1.2`)
- **Java:** Java 25 (Eclipse Temurin JDK 25 recommended for building from source)
- **Optional Compatibility:**
  - [Curios API](https://github.com/The-Illusive-C4/Curios)
  - [JEI (Just Enough Items)](https://github.com/mezz/JustEnoughItems)
  - [Jade](https://github.com/Snownee/Jade)

---

## Building from Source

1. **Clone the repository:**
   ```bash
   git clone https://github.com/CosmicChew/AIO-Terminal-Mod.git
   cd AIO-Terminal-Mod
   ```

2. **Build the project using Gradle:**
   - On Linux / macOS:
     ```bash
     ./gradlew build -x test
     ```
   - On Windows (PowerShell or Command Prompt):
     ```cmd
     .\gradlew.bat build -x test
     ```

3. **Locate the built artifact:**
   - The compiled release JAR will be generated at:
     ```text
     build/libs/terminalmod-1.0.5.jar
     ```

---

## Release History

Detailed release notes and build checksums are tracked in [`BUILD_HISTORY.md`](BUILD_HISTORY.md).

---

## License

This project is licensed under the MIT License. See [LICENSE](LICENSE) for details.
