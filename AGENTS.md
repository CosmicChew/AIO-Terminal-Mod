# AIO Terminal (`aioterminalmod`) — Engineering & Architectural Rules

Target runtime: **Minecraft 26.1.2 / NeoForge 26.1.2** (Java 25 toolchain, active version `1.1.0`).

---

## 1. Armor & DataComponent Sync Guard (Mandatory)

Never reintroduce Creative Inventory item duplication or armor equip-sound spam on the **AIO Mek Suit** or **Hazmat Suit**. Every player tick, charging loop, wireless charger, charge pad, or armor module handler MUST obey all three guards:

1. **Throttle & Skip No-Op Component Writes (`!level.isClientSide()`):**
   - Never mutate `DataComponentType`s (such as `STORED_ENERGY`, module state, or cooldowns) on equipped armor or player inventory `ItemStack`s every single server tick.
   - Batch periodic charging, inventory power sharing, and passive FE upkeep drains to at most once every **10–20 server ticks** (`player.tickCount % 10 == 0` or `level.getGameTime() % 10 == 0`).
   - Always guard `stack.set(...)` against zero-delta / unchanged writes (return early if the clamped value already equals the stored value).
2. **Never Mutate Equipped Slots During Creative Sync & Never Overwrite Slots (`!level.isClientSide()`):**
   - Never mutate equipped armor or inventory `DataComponentType`s while the player is in Creative mode (`player.isCreative()` / `player.getAbilities().instabuild`, especially while a Creative inventory menu is open: `player.isCreative() && player.containerMenu != player.inventoryMenu`), or while the player is carrying an item on their cursor (`!player.containerMenu.getCarried().isEmpty()`). Vanilla's `CreativeInventoryListener` immediately echoes `ClientboundContainerSetSlotPacket` back via `ServerboundSetCreativeModeSlotPacket`, creating an infinite equip-sound ping-pong loop and duplicating dragged/unequipped armor pieces.
   - Always mutate energy/components **in place** on the live `ItemStack` returned by `player.getItemBySlot(slot)` after verifying `!stack.isEmpty() && stack.getItem() instanceof AioMekArmorItem` (via `EnergyChargeHelper.chargeInPlace(...)` or direct `stack.set(...)`). **Never** cache an `ItemStack` before a tick and write it back with `player.setItemSlot(slot, cachedStack)` or `ItemAccess.forPlayerSlot(...)`.
3. **Gate Equip Animations, Sounds & Events on `!ItemStack.isSameItem(oldStack, newStack)`:**
   - Override `shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged)` on all rechargeable armor/tool items to return `slotChanged || !ItemStack.isSameItem(oldStack, newStack)` (via `EnergyChargeHelper.shouldReequip(...)`).
   - Gate all custom equip sounds, equip messages, and `LivingEquipmentChangeEvent` / sound listeners strictly on `!ItemStack.isSameItem(oldStack, newStack)` — never on `ItemStack.matches(...)` or `ItemStack.isSameItemSameComponents(...)`, which fire whenever energy or other `DataComponentType` values change on the same equipped item.

---

## 2. Server Authority & Client Isolation
- All gameplay state, energy transfer, inventory/slot mutations, entity spawning/AI, permissions (`NetworkSecurityHelper`), range checks, and packet validation run strictly on the logical server (`!level.isClientSide()` / `ServerLevel` / `ServerPlayer`).
- All renderers, `RenderTypes`, `EntityModel` layers, HUD overlays, `PipStreamPool`, screens, keybinds, and client audio hooks remain strictly isolated to `Dist.CLIENT`.
- Never use `NoopRenderer` or block/item-atlas `Sheets.translucentItemSheet()` / `putBakedQuad` hacks in entity renderers; render entities with dedicated RGBA textures in `textures/entity/` and entity `RenderTypes` (`entityCutout`, `entityTranslucentEmissive`, `energySwirl`, or `HumanoidMobRenderer` / `LivingEntityRenderer`).
- Never call recursive `LevelRenderer.renderLevel` in PiP pipelines; use the reference-counted `PipStreamPool` + `PipRenderEngine` offscreen pipeline.

---

## 3. NeoForge 26.1.2 APIs, Soft Dependencies & Assets
- Use NeoForge 26.1.2 `ResourceHandler<ItemResource>`, `ResourceHandler<FluidResource>`, `EnergyHandler`, and `Transaction` transfer APIs (zero `@Deprecated(forRemoval = true)` legacy `IItemHandler` / `IFluidHandler` / `IEnergyStorage` / `FluidUtil` usage).
- Keep JEI (`compat/jei/`), FTB Teams/Chunks (`compat/ftb/`), Curios, AE2, and Mekanism strictly soft-dependent so the mod boots cleanly standalone.
- Never draw text, letters, or numbers onto 2D item/block textures or 3D models.
- Never stage or commit `.jar` files to Git; do not modify `gradle/wrapper/gradle-wrapper.properties`.
