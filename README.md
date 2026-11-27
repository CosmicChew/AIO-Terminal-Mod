# Terminal Storage (NeoForge 26.1.2)

A feature-complete, modern storage system mod for **Minecraft 26.1.2 (NeoForge 26.1.2.125)** featuring a handheld terminal, dual disk bays, infinite tiered storage, integrated 3x3 crafting grid, fluid bucket interactions, and continuous metadata sanity synchronization.

---

## 🛠️ Features Overview

### 1. Handheld Terminal (`terminalmod:terminal`)
- **Multi-Slot Usability**: Can be held and operated from your **Main Hand**, **Offhand**, or **Hotbar**.
- **Configurable Hotkey**: Press **`[K]`** (default keybind, rebindable in Options -> Controls) anywhere to seamlessly open or close the terminal.
- **Dual Drive Bays**: Two top-mounted drive slots accepting any combination of Item Drives and Fluid Drives.
- **Integrated 3x3 Crafting Grid**: Positioned under the inventory section, featuring on-the-fly recipe evaluation and automatic safety item return upon closing.
- **Vertical Scrollbar**: Smooth mouse-wheel scrolling and draggable thumb for browsing large drive capacities.

### 2. Tiered Item Storage Drives
Each slot holds an **infinite quantity** (`Long.MAX_VALUE`) of that item while strictly preserving NBT and Data Components (e.g. damaged swords, enchantments, and custom names will never improperly merge into separate items).
- **Copper Disk Drive (Starter)**: 32 Item Slots
- **Iron Disk Drive**: 64 Item Slots
- **Gold Disk Drive**: 128 Item Slots
- **Emerald Disk Drive**: 256 Item Slots
- **Diamond Disk Drive**: 512 Item Slots
- **Netherite Disk Drive**: Omni-Slot (dynamically scales to provide a slot for every item in Minecraft)

### 3. Fluid Storage Drives
Dedicated drives storing fluids per slot with infinite capacity ($1000\text{ mB} = 1\text{ Bucket}$):
- **Right-Click with Empty Bucket**: Fills bucket with $1000\text{ mB}$ of the stored fluid.
- **Right-Click with Filled Bucket**: Empties bucket and deposits $1000\text{ mB}$ into the slot.
- Available in all tiers (Copper: 32 types, Iron: 64 types, Gold: 128 types, Emerald: 256 types, Diamond: 512 types, Netherite: Omni-Fluid).

### 4. Metadata Sanity & Synchronization Engine
- **Visual Locking**: Storage viewport slots strictly map to authoritative drive indices (`scrollRow * 9 + slotIndex`).
- **Sanity Verification**: Every slot validates its metadata component hash. If metadata does not contain the item/fluid, the slot automatically defaults to empty visually, eliminating ghost items or scroll desyncs.
- **Background Audit Thread**: `TerminalSyncTask` continuously scans open menus, verifies NBT integrity, and synchronizes state over the network.

---

## 📜 Crafting Recipes

### Handheld Terminal (3x3 Grid)
```
[ Iron Ingot ]  [ Glass Pane  ]  [ Iron Ingot  ]
[  Repeater  ]  [    Chest    ]  [  Comparator ]
[Smooth Stone]  [Stone Button ]  [Smooth Stone ]
```

### Disk Drives (Item & Fluid)
Base ingredients: **Stone**, **Paper** (or **Bucket** for fluids), **Iron Ingot**, **Redstone Dust**, **Clay Ball**, **Leather**, and the **Tier Material**:
```
[    Stone   ]  [Paper/Bucket ]  [    Stone    ]
[ Iron Ingot ]  [Tier Material]  [Redstone Dust]
[  Clay Ball ]  [   Leather   ]  [  Clay Ball  ]
```
- **Tier 1 (Starter)**: Copper Ingot
- **Tier 2**: Iron Ingot
- **Tier 3**: Gold Ingot
- **Tier 4**: Emerald
- **Tier 5**: Diamond
- **Tier 6**: Netherite Ingot

*Direct tier upgrade recipes (surrounding the previous tier drive with tier materials) are also supported.*

---

## 📦 Build Output
- Mod JAR: `build/libs/terminalmod-1.0.0.jar`
