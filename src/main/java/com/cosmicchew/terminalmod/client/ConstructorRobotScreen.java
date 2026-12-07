package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.item.ConstructorRobotData;
import com.cosmicchew.terminalmod.item.RobotPowerCellTier;
import com.cosmicchew.terminalmod.menu.ConstructorRobotMenu;
import com.cosmicchew.terminalmod.network.ConstructorRobotActionPayload;
import com.cosmicchew.terminalmod.network.ConstructorRobotSyncPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Non-overlapping two-column AE2-styled GUI for {@link AioConstructorRobotEntity}:
 * - Top status bar: Robot name, owner, state, speed tier, and battery bar with FE tooltip.
 * - Left panels: Power Cell slot, Blueprint slot, 18-slot Cargo grid, and Player Inventory.
 * - Right panel: Tasks / Items manifest sub-tabs with scissored scrolling list and
 *   5 stacked server-validated action buttons (4px vertical spacing).
 */
public class ConstructorRobotScreen extends AbstractContainerScreen<ConstructorRobotMenu> {
    private static final Identifier BG_TEX =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/constructor_robot.png");

    @Nullable
    private static ConstructorRobotSyncPayload latestSync = null;

    public static void onSyncReceived(ConstructorRobotSyncPayload payload) {
        latestSync = payload;
        com.cosmicchew.terminalmod.client.render.ConstructorRobotGhostRenderer.onSyncReceived(payload);
    }

    private int activeTab = 0; // 0 = Tasks, 1 = Items
    private int newType = 0;
    private int newSize = 5;
    private Direction newFacing = Direction.NORTH;
    private BlockPos newOrigin = BlockPos.ZERO;
    private BlockPos lastSyncedOrigin = null;
    private int scrollOffset = 0;
    private int syncTicks = 0;

    private final List<Button> taskTabWidgets = new ArrayList<>();
    private Button startPauseBtn;
    private Button ghostBtn;
    private Button highlightBtn;
    private Button craftMissingBtn;
    private EditBox coordXBox;
    private EditBox coordYBox;
    private EditBox coordZBox;

    public ConstructorRobotScreen(ConstructorRobotMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, ConstructorRobotMenu.IMAGE_WIDTH, ConstructorRobotMenu.IMAGE_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
        this.taskTabWidgets.clear();

        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && this.newOrigin.equals(BlockPos.ZERO)) {
            this.newOrigin = mc.player.blockPosition().relative(mc.player.getDirection(), 3);
            this.newFacing = mc.player.getDirection().getOpposite();
        }

        int x = this.leftPos;
        int y = this.topPos;

        // Right-panel sub-tabs (x = 184..374, w = 190)
        this.addRenderableWidget(Button.builder(Component.translatable("gui.aioterminalmod.robot.tab.tasks"), b -> {
            this.activeTab = 0;
            this.scrollOffset = 0;
            refreshWidgetVisibility();
        }).bounds(x + 184, y + 39, 94, 14).build());

        this.addRenderableWidget(Button.builder(Component.translatable("gui.aioterminalmod.robot.tab.items"), b -> {
            this.activeTab = 1;
            this.scrollOffset = 0;
            refreshWidgetVisibility();
            sendAction(ConstructorRobotActionPayload.ACTION_SYNC, 0, 0, BlockPos.ZERO, Direction.NORTH);
        }).bounds(x + 280, y + 39, 94, 14).build());

        // Task tab creation controls
        Button typeBtn = Button.builder(typeComponent(this.newType), b -> {
            this.newType = (this.newType + 1) % 5;
            if (this.newType == 4 && this.newSize < 5) {
                this.newSize = 5;
            }
            b.setMessage(typeComponent(this.newType));
        }).bounds(x + 184, y + 56, 84, 14).build();
        this.addRenderableWidget(typeBtn);
        this.taskTabWidgets.add(typeBtn);

        Button sizeMinus = Button.builder(Component.literal("-"), b -> {
            int minSize = (this.newType == 4) ? 5 : 3;
            this.newSize = Math.max(minSize, this.newSize - 2);
        }).bounds(x + 270, y + 56, 16, 14).build();
        this.addRenderableWidget(sizeMinus);
        this.taskTabWidgets.add(sizeMinus);

        Button sizePlus = Button.builder(Component.literal("+"), b -> {
            this.newSize = (this.newSize == 17) ? 18 : Math.min(18, this.newSize + 2);
        }).bounds(x + 324, y + 56, 16, 14).build();
        this.addRenderableWidget(sizePlus);
        this.taskTabWidgets.add(sizePlus);

        Button faceBtn = Button.builder(Component.literal(this.newFacing.getName().substring(0, 1).toUpperCase(Locale.ROOT)), b -> {
            this.newFacing = this.newFacing.getClockWise();
            b.setMessage(Component.literal(this.newFacing.getName().substring(0, 1).toUpperCase(Locale.ROOT)));
        }).bounds(x + 342, y + 56, 32, 14).build();
        this.addRenderableWidget(faceBtn);
        this.taskTabWidgets.add(faceBtn);

        this.coordXBox = createCoordBox(x + 184, y + 72, 62, this.newOrigin.getX());
        this.coordYBox = createCoordBox(x + 248, y + 72, 58, this.newOrigin.getY());
        this.coordZBox = createCoordBox(x + 308, y + 72, 66, this.newOrigin.getZ());
        this.addRenderableWidget(this.coordXBox);
        this.addRenderableWidget(this.coordYBox);
        this.addRenderableWidget(this.coordZBox);

        Button setHereBtn = Button.builder(Component.translatable("gui.aioterminalmod.robot.here"), b -> {
            if (mc.player != null) {
                this.newOrigin = mc.player.blockPosition().relative(mc.player.getDirection(), 3);
                updateCoordBoxes(this.newOrigin);
                sendAction(ConstructorRobotActionPayload.ACTION_SET_TARGET_POS, 0, 0, this.newOrigin, this.newFacing);
            }
        }).bounds(x + 184, y + 88, 44, 13).build();
        this.addRenderableWidget(setHereBtn);
        this.taskTabWidgets.add(setHereBtn);

        Button applyBtn = Button.builder(Component.translatable("gui.aioterminalmod.robot.apply"), b -> applyCoordBoxesToServer())
                .bounds(x + 230, y + 88, 48, 13).build();
        this.addRenderableWidget(applyBtn);
        this.taskTabWidgets.add(applyBtn);

        Button addBtn = Button.builder(Component.translatable("gui.aioterminalmod.robot.add"), b -> {
            this.newOrigin = readOriginFromBoxes();
            sendAction(ConstructorRobotActionPayload.ACTION_ADD_TASK, this.newType, this.newSize, this.newOrigin, this.newFacing);
        }).bounds(x + 280, y + 88, 48, 13).build();
        this.addRenderableWidget(addBtn);
        this.taskTabWidgets.add(addBtn);

        this.ghostBtn = Button.builder(ghostButtonLabel(), b -> {
            com.cosmicchew.terminalmod.client.render.ConstructorRobotGhostRenderer.togglePreview(this.menu.getEntityId());
            b.setMessage(ghostButtonLabel());
        }).bounds(x + 330, y + 88, 44, 13).build();
        this.addRenderableWidget(this.ghostBtn);
        this.taskTabWidgets.add(this.ghostBtn);

        this.highlightBtn = Button.builder(highlightButtonLabel(), b -> {
            com.cosmicchew.terminalmod.client.render.ConstructorRobotGhostRenderer.toggleHighlightMissing(this.menu.getEntityId());
            b.setMessage(highlightButtonLabel());
        }).bounds(x + 322, y + 57, 50, 12).build();
        this.addRenderableWidget(this.highlightBtn);

        // Stacked action buttons (x = 184, w = 190, h = 15, 4px vertical gap)
        this.startPauseBtn = Button.builder(Component.translatable("gui.aioterminalmod.robot.start"), b -> {
            ConstructorRobotSyncPayload sync = getCurrentSync();
            boolean running = sync != null && sync.running();
            sendAction(running ? ConstructorRobotActionPayload.ACTION_PAUSE : ConstructorRobotActionPayload.ACTION_START,
                    0, 0, BlockPos.ZERO, Direction.NORTH);
        }).bounds(x + 184, y + 138, 190, 15).build();
        this.addRenderableWidget(this.startPauseBtn);

        this.addRenderableWidget(Button.builder(Component.translatable("gui.aioterminalmod.robot.restock_now"), b -> {
            sendAction(ConstructorRobotActionPayload.ACTION_RESTOCK_NOW, 0, 0, BlockPos.ZERO, Direction.NORTH);
        }).bounds(x + 184, y + 157, 93, 15).build());

        this.craftMissingBtn = Button.builder(Component.translatable("gui.aioterminalmod.robot.craft_missing"), b -> {
            sendAction(ConstructorRobotActionPayload.ACTION_CRAFT_MISSING, 0, 0, BlockPos.ZERO, Direction.NORTH);
        }).bounds(x + 281, y + 157, 93, 15).build();
        this.addRenderableWidget(this.craftMissingBtn);

        this.addRenderableWidget(Button.builder(Component.translatable("gui.aioterminalmod.robot.charge_pad"), b -> {
            sendAction(ConstructorRobotActionPayload.ACTION_RETURN_TO_CHARGE_PAD, 0, 0, BlockPos.ZERO, Direction.NORTH);
        }).bounds(x + 184, y + 176, 190, 15).build());

        this.addRenderableWidget(Button.builder(Component.translatable("gui.aioterminalmod.robot.recall"), b -> {
            sendAction(ConstructorRobotActionPayload.ACTION_RECALL, 0, 0, BlockPos.ZERO, Direction.NORTH);
        }).bounds(x + 184, y + 195, 190, 15).build());

        this.addRenderableWidget(Button.builder(Component.translatable("gui.aioterminalmod.robot.clear_tasks"), b -> {
            sendAction(ConstructorRobotActionPayload.ACTION_CLEAR_TASKS, 0, 0, BlockPos.ZERO, Direction.NORTH);
        }).bounds(x + 184, y + 214, 190, 15).build());

        refreshWidgetVisibility();
        sendAction(ConstructorRobotActionPayload.ACTION_SYNC, 0, 0, BlockPos.ZERO, Direction.NORTH);
    }

    private EditBox createCoordBox(int bx, int by, int bw, int initialVal) {
        EditBox box = new EditBox(this.font, bx, by, bw, 14, Component.empty());
        box.setMaxLength(8);
        box.setValue(Integer.toString(initialVal));
        box.setFilter(s -> s.isEmpty() || s.equals("-") || s.matches("-?\\d+"));
        return box;
    }

    private void updateCoordBoxes(BlockPos pos) {
        if (coordXBox != null) coordXBox.setValue(Integer.toString(pos.getX()));
        if (coordYBox != null) coordYBox.setValue(Integer.toString(pos.getY()));
        if (coordZBox != null) coordZBox.setValue(Integer.toString(pos.getZ()));
    }

    private BlockPos readOriginFromBoxes() {
        int px = parseCoord(coordXBox != null ? coordXBox.getValue() : "", newOrigin.getX());
        int py = parseCoord(coordYBox != null ? coordYBox.getValue() : "", newOrigin.getY());
        int pz = parseCoord(coordZBox != null ? coordZBox.getValue() : "", newOrigin.getZ());
        return new BlockPos(px, py, pz);
    }

    private static int parseCoord(String s, int fallback) {
        if (s == null || s.isEmpty() || s.equals("-")) return fallback;
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void applyCoordBoxesToServer() {
        this.newOrigin = readOriginFromBoxes();
        updateCoordBoxes(this.newOrigin);
        sendAction(ConstructorRobotActionPayload.ACTION_SET_TARGET_POS, 0, 0, this.newOrigin, this.newFacing);
    }

    private Component ghostButtonLabel() {
        boolean on = com.cosmicchew.terminalmod.client.render.ConstructorRobotGhostRenderer.isPreviewEnabled(this.menu.getEntityId());
        return Component.translatable(on ? "gui.aioterminalmod.robot.ghost_on" : "gui.aioterminalmod.robot.ghost_off");
    }

    private Component highlightButtonLabel() {
        boolean on = com.cosmicchew.terminalmod.client.render.ConstructorRobotGhostRenderer.isHighlightMissingEnabled(this.menu.getEntityId());
        return Component.translatable(on ? "gui.aioterminalmod.robot.highlight_on" : "gui.aioterminalmod.robot.highlight_off");
    }

    private void refreshWidgetVisibility() {
        boolean t1 = (this.activeTab == 0);
        for (Button b : this.taskTabWidgets) {
            b.visible = t1;
            b.active = t1;
        }
        if (this.highlightBtn != null) {
            this.highlightBtn.visible = !t1;
            this.highlightBtn.active = !t1;
        }
        for (EditBox eb : List.of(coordXBox, coordYBox, coordZBox)) {
            if (eb != null) {
                eb.visible = t1;
                eb.active = t1;
            }
        }
    }

    @Nullable
    private ConstructorRobotSyncPayload getCurrentSync() {
        return (latestSync != null && latestSync.entityId() == this.menu.getEntityId()) ? latestSync : null;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (++this.syncTicks >= 15) {
            this.syncTicks = 0;
            sendAction(ConstructorRobotActionPayload.ACTION_SYNC, 0, 0, BlockPos.ZERO, Direction.NORTH);
        }
    }

    private void sendAction(int action, int arg0, int arg1, BlockPos pos, Direction facing) {
        ClientPacketDistributor.sendToServer(new ConstructorRobotActionPayload(
                this.menu.getEntityId(), action, arg0, arg1, pos, facing));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos;
        int y = this.topPos;

        // Blit left 178px of constructor_robot.png 1:1 (zero slot/background drift), then extend right column cleanly
        graphics.blit(RenderPipelines.GUI_TEXTURED, BG_TEX, x, y, 0.0F, 0.0F, 178, this.imageHeight, 320, 238);
        graphics.fill(x + 178, y, x + this.imageWidth, y + this.imageHeight, 0xFF141923);
        graphics.fill(x + 178, y, x + this.imageWidth, y + 1, 0xFF2D384B);
        graphics.fill(x + 178, y + this.imageHeight - 1, x + this.imageWidth, y + this.imageHeight, 0xFF2D384B);
        graphics.fill(x + this.imageWidth - 1, y, x + this.imageWidth, y + this.imageHeight, 0xFF2D384B);
        // Header inner panel extension (y+6..34)
        graphics.fill(x + 178, y + 6, x + this.imageWidth - 6, y + 34, 0xFF0D1118);
        graphics.fill(x + 178, y + 5, x + this.imageWidth - 6, y + 6, 0xFF253042);
        graphics.fill(x + 178, y + 34, x + this.imageWidth - 6, y + 35, 0xFF253042);
        graphics.fill(x + this.imageWidth - 6, y + 5, x + this.imageWidth - 5, y + 35, 0xFF253042);
        // Right column outer frame (x+180..imageWidth-6, y+36..232)
        graphics.fill(x + 180, y + 36, x + this.imageWidth - 6, y + 232, 0xFF0D1118);
        drawOutline(graphics, x + 180, y + 36, this.imageWidth - 186, 196, 0xFF253042);
        // Battery bar frame
        int bx = x + 263, by = y + 11, bw = 108, bh = 10;
        graphics.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, 0xFF253042);
        graphics.fill(bx, by, bx + bw, by + bh, 0xFF07090D);

        ConstructorRobotSyncPayload sync = getCurrentSync();
        int energy = sync != null ? sync.energy() : 0;
        int maxEnergy = sync != null ? sync.maxEnergy() : 0;
        int cellTierIdx = sync != null ? sync.cellTierIndex() : -1;
        int status = sync != null ? sync.status() : AioConstructorRobotEntity.STATUS_NO_POWER_CELL;
        boolean running = sync != null && sync.running();
        RobotPowerCellTier cellTier = cellTierIdx >= 0 ? RobotPowerCellTier.byIndex(cellTierIdx) : null;

        if (this.startPauseBtn != null) {
            this.startPauseBtn.setMessage(Component.translatable(
                    running ? "gui.aioterminalmod.robot.pause" : "gui.aioterminalmod.robot.start"));
        }
        int craftableMissingTypes = 0;
        int totalMissingTypes = 0;
        if (sync != null) {
            for (var m : sync.manifest()) {
                int miss = Math.max(0, m.required() - (m.inCargo() + m.inTerminal()));
                if (miss > 0) {
                    totalMissingTypes++;
                    if (m.craftable()) craftableMissingTypes++;
                }
            }
        }
        boolean hasAutocraft = sync != null && sync.terminalAutocraftReady();
        if (this.craftMissingBtn != null) {
            this.craftMissingBtn.active = hasAutocraft && craftableMissingTypes > 0;
        }

        // Top status bar: Status + Speed Tier + Battery Fill
        float eRatio = maxEnergy > 0 ? Math.clamp((float) energy / (float) maxEnergy, 0.0F, 1.0F) : 0.0F;
        int pct = Math.round(eRatio * 100.0F);
        int eFill = Math.round(bw * eRatio);
        if (eFill > 0) {
            int barColor = (pct <= 3) ? 0xFFEF4444
                    : (status == AioConstructorRobotEntity.STATUS_CHARGING ? 0xFF22C55E
                    : (cellTier != null ? cellTier.getAccentColor() : 0xFF00E5FF));
            graphics.fill(bx, by, bx + eFill, by + bh, barColor);
        }
        graphics.text(this.font, pct + "%", x + 236, y + 12, pct <= 3 ? 0xFFF87171 : 0xFF7DD3FC, false);

        String speedStr = cellTier != null
                ? String.format(Locale.US, "%.2fx", cellTier.getFlightSpeedMultiplier())
                : "1.00x";
        Component speedComp = Component.translatable("gui.aioterminalmod.robot.speed", speedStr);
        int speedX = x + 374 - this.font.width(speedComp);
        graphics.text(this.font, speedComp, speedX, y + 23, 0xFF94A3B8, false);

        String missingName = sync != null ? sync.missingItemName() : "";
        Component fullStatusComp = statusComponent(status, pct, missingName);
        Component statusComp = fullStatusComp;
        int maxStatusW = Math.max(24, speedX - (x + 10) - 8);
        String statusStr = statusComp.getString();
        if (this.font.width(statusStr) > maxStatusW) {
            String ell = "...";
            int ellW = this.font.width(ell);
            String clipped = this.font.plainSubstrByWidth(statusStr, Math.max(4, maxStatusW - ellW)) + ell;
            statusComp = Component.literal(clipped).withStyle(statusComp.getStyle());
        }
        graphics.text(this.font, statusComp, x + 10, y + 23, 0xFFFFFFFF, false);

        if (sync != null && !sync.tasks().isEmpty()) {
            BlockPos taskOrigin = sync.tasks().get(0).origin();
            boolean anyFocused = (coordXBox != null && coordXBox.isFocused())
                    || (coordYBox != null && coordYBox.isFocused())
                    || (coordZBox != null && coordZBox.isFocused());
            if (!anyFocused && !taskOrigin.equals(this.lastSyncedOrigin)) {
                this.lastSyncedOrigin = taskOrigin;
                this.newOrigin = taskOrigin;
                updateCoordBoxes(taskOrigin);
            }
        }

        // Left slots labels (Cell + Blueprint + Cargo)
        int activeDrain = (int) Math.max(0, Math.round(AioConstructorRobotEntity.ACTIVE_DRAIN_PER_TICK * com.cosmicchew.terminalmod.config.ServerConfig.getRobotActiveDrainMultiplier()));
        int drainPerTick = (status == AioConstructorRobotEntity.STATUS_BUILDING || status == AioConstructorRobotEntity.STATUS_RESTOCKING
                || status == AioConstructorRobotEntity.STATUS_LOW_BATTERY || status == AioConstructorRobotEntity.STATUS_RETURNING)
                ? activeDrain
                : AioConstructorRobotEntity.IDLE_DRAIN_PER_TICK;
        int totalSec = (energy / Math.max(1, drainPerTick)) / 20;
        String tierLabel = cellTier != null ? switch (cellTier) {
            case LI_ION -> "Li-Ion";
            case GRAPHENE -> "Graph";
            case CRYO_SUPERCAP -> "Cryo";
            case QUANTUM_CRYO -> "Quant";
        } : Component.translatable("gui.aioterminalmod.robot.empty").getString();
        String timeLabel = String.format(Locale.US, "%d:%02d", totalSec / 60, totalSec % 60);

        graphics.text(this.font, Component.translatable("gui.aioterminalmod.robot.cell"), x + 33, y + 41, 0xFF94A3B8, false);
        graphics.text(this.font, tierLabel, x + 33, y + 51, cellTier != null ? cellTier.getAccentColor() : 0xFFF87171, false);
        graphics.text(this.font, timeLabel, x + 33, y + 61, 0xFFE2E8F0, false);

        boolean hasBp = this.menu.slots.size() > ConstructorRobotMenu.BLUEPRINT_SLOT_INDEX
                && !this.menu.slots.get(ConstructorRobotMenu.BLUEPRINT_SLOT_INDEX).getItem().isEmpty();
        graphics.text(this.font, Component.translatable("gui.aioterminalmod.robot.blueprint"), x + 119, y + 44, 0xFF00E5FF, false);
        graphics.text(this.font, Component.translatable(hasBp ? "gui.aioterminalmod.robot.bp_ready" : "gui.aioterminalmod.robot.empty"),
                x + 119, y + 54, hasBp ? 0xFF4ADE80 : 0xFF64748B, false);

        graphics.text(this.font, Component.translatable("gui.aioterminalmod.robot.cargo"), x + 10, y + 71, 0xFF7DD3FC, false);

        // Right panel tab indicator
        graphics.fill(x + (this.activeTab == 0 ? 184 : 280), y + 53, x + (this.activeTab == 0 ? 278 : 374), y + 54, 0xFF00E5FF);

        if (this.activeTab == 0) {
            graphics.centeredText(this.font, this.newSize + "x" + this.newSize, x + 305, y + 59, 0xFF00E5FF);

            graphics.fill(x + 184, y + 103, x + 374, y + 135, 0xFF0A0E14);
            drawOutline(graphics, x + 184, y + 103, 190, 32, 0xFF253042);

            List<ConstructorRobotData.RobotBuildTask> tasks = sync != null ? sync.tasks() : List.of();
            if (tasks.isEmpty()) {
                graphics.centeredText(this.font, Component.translatable("gui.aioterminalmod.robot.no_tasks"), x + 279, y + 115, 0xFF64748B);
            } else {
                int maxRows = 2;
                this.scrollOffset = Mth.clamp(this.scrollOffset, 0, Math.max(0, tasks.size() - maxRows));
                for (int r = 0; r < maxRows && (r + scrollOffset) < tasks.size(); r++) {
                    int idx = r + scrollOffset;
                    var t = tasks.get(idx);
                    int ry = y + 105 + r * 14;
                    String line = String.format("%d.%s %dx%d", idx + 1, t.getStructureName(), t.size(), t.size());
                    graphics.enableScissor(x + 186, ry, x + 340, ry + 12);
                    graphics.text(this.font, line, x + 187, ry + 2, idx == 0 ? 0xFF00E5FF : 0xFFE2E8F0, false);
                    graphics.disableScissor();
                    graphics.text(this.font, "▲", x + 344, ry + 2, 0xFF7DD3FC, false);
                    graphics.text(this.font, "▼", x + 354, ry + 2, 0xFF7DD3FC, false);
                    graphics.text(this.font, "✕", x + 364, ry + 2, 0xFFF87171, false);
                }
            }
        } else {
            graphics.fill(x + 184, y + 56, x + 374, y + 134, 0xFF0A0E14);
            drawOutline(graphics, x + 184, y + 56, 190, 78, 0xFF253042);

            List<ConstructorRobotSyncPayload.ManifestEntry> manifest = sync != null ? sync.manifest() : List.of();
            if (manifest.isEmpty()) {
                graphics.text(this.font, Component.translatable("gui.aioterminalmod.robot.bom.header"), x + 187, y + 59, 0xFF7DD3FC, false);
                graphics.centeredText(this.font, Component.translatable("gui.aioterminalmod.robot.no_tasks"), x + 279, y + 92, 0xFF64748B);
            } else {
                int totalMissing = 0;
                for (var m : manifest) {
                    totalMissing += Math.max(0, m.required() - (m.inCargo() + m.inTerminal()));
                }
                Component badge = (totalMissing == 0)
                        ? Component.translatable("gui.aioterminalmod.robot.bom.ready")
                        : Component.translatable("gui.aioterminalmod.robot.bom.missing_total", totalMissing);
                graphics.text(this.font, badge, x + 187, y + 59, totalMissing == 0 ? 0xFF4ADE80 : 0xFFF87171, false);

                int maxRows = 5;
                this.scrollOffset = Mth.clamp(this.scrollOffset, 0, Math.max(0, manifest.size() - maxRows));
                graphics.enableScissor(x + 185, y + 69, x + 373, y + 133);
                for (int r = 0; r < maxRows && (r + scrollOffset) < manifest.size(); r++) {
                    var m = manifest.get(r + scrollOffset);
                    int ry = y + 71 + r * 12;
                    int available = m.inCargo() + m.inTerminal();
                    int miss = Math.max(0, m.required() - available);
                    int rowColor = (miss == 0) ? 0xFF4ADE80 : (available > 0 ? 0xFFFBBF24 : 0xFFF87171);

                    graphics.pose().pushMatrix();
                    graphics.pose().translate((float) (x + 187), (float) (ry - 1));
                    graphics.pose().scale(0.625F, 0.625F);
                    graphics.item(m.stack(), 0, 0);
                    graphics.pose().popMatrix();

                    String countStr = (miss > 0 && m.craftable() ? "⚙ " : "") + available + "/" + m.required() + (miss > 0 ? " (-" + miss + ")" : "");
                    int countX = x + 371 - this.font.width(countStr);
                    int maxNameW = Math.max(20, countX - (x + 199) - 4);
                    String name = m.stack().getHoverName().getString();
                    if (this.font.width(name) > maxNameW) {
                        String ell = "…";
                        name = this.font.plainSubstrByWidth(name, Math.max(4, maxNameW - this.font.width(ell))) + ell;
                    }
                    graphics.text(this.font, name, x + 199, ry, rowColor, false);
                    graphics.text(this.font, countStr, countX, ry, rowColor, false);
                }
                graphics.disableScissor();
            }
        }

        // Status line hover tooltip (full untruncated status + missing item count if applicable)
        if (mouseX >= x + 10 && mouseX < speedX - 4 && mouseY >= y + 21 && mouseY < y + 33) {
            List<Component> statusTip = new ArrayList<>();
            statusTip.add(fullStatusComp);
            if (status == AioConstructorRobotEntity.STATUS_MISSING_ITEMS && !missingName.isEmpty() && sync != null) {
                for (var m : sync.manifest()) {
                    if (m.stack().getHoverName().getString().equals(missingName)) {
                        int avail = m.inCargo() + m.inTerminal();
                        statusTip.add(Component.literal("Needed: " + m.required() + " | Available: " + avail)
                                .withStyle(ChatFormatting.YELLOW));
                        break;
                    }
                }
            }
            graphics.setComponentTooltipForNextFrame(this.font, statusTip, mouseX, mouseY);
        }

        // Items / Tasks row hover tooltips
        if (this.activeTab == 1 && sync != null && !sync.manifest().isEmpty()
                && mouseX >= x + 185 && mouseX < x + 373 && mouseY >= y + 70 && mouseY < y + 131) {
            int rowIdx = (mouseY - (y + 70)) / 12 + this.scrollOffset;
            if (rowIdx >= 0 && rowIdx < sync.manifest().size()) {
                var m = sync.manifest().get(rowIdx);
                int avail = m.inCargo() + m.inTerminal();
                int miss = Math.max(0, m.required() - avail);
                List<Component> itemTip = new ArrayList<>();
                itemTip.add(m.stack().getHoverName().copy().withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
                itemTip.add(Component.translatable("gui.aioterminalmod.robot.bom.tip_have_req", avail, m.required()).withStyle(ChatFormatting.AQUA));
                if (miss > 0) {
                    itemTip.add(Component.translatable("gui.aioterminalmod.robot.bom.tip_missing", miss).withStyle(ChatFormatting.RED));
                    if (m.craftable()) {
                        itemTip.add(Component.translatable("gui.aioterminalmod.robot.bom.tip_craftable").withStyle(ChatFormatting.AQUA));
                    }
                }
                graphics.setComponentTooltipForNextFrame(this.font, itemTip, mouseX, mouseY);
            }
        } else if (this.activeTab == 0 && sync != null && !sync.tasks().isEmpty()
                && mouseX >= x + 185 && mouseX < x + 342 && mouseY >= y + 104 && mouseY < y + 133) {
            int rowIdx = (mouseY - (y + 104)) / 14 + this.scrollOffset;
            if (rowIdx >= 0 && rowIdx < sync.tasks().size()) {
                var t = sync.tasks().get(rowIdx);
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal(t.getStructureName() + " (" + t.size() + "x" + t.size() + ")").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        Component.literal("Target: " + t.origin().getX() + ", " + t.origin().getY() + ", " + t.origin().getZ()).withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }
        }

        if (this.activeTab == 0 && this.newType == 4
                && mouseX >= x + 270 && mouseX < x + 340 && mouseY >= y + 56 && mouseY < y + 70) {
            int stages = Math.max(1, this.newSize - 2);
            Component presetName = switch (this.newSize) {
                case 5 -> Component.translatable("gui.aioterminalmod.robot.turbine_preset.compact");
                case 7 -> Component.translatable("gui.aioterminalmod.robot.turbine_preset.standard");
                case 9 -> Component.translatable("gui.aioterminalmod.robot.turbine_preset.industrial");
                case 11 -> Component.translatable("gui.aioterminalmod.robot.turbine_preset.high_output");
                default -> Component.translatable("gui.aioterminalmod.robot.turbine_preset.max_output", stages);
            };
            int maxFlow = stages * 125;
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    presetName.copy().withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.translatable("gui.aioterminalmod.robot.turbine_preset.stats",
                            this.newSize, this.newSize, this.newSize, stages, maxFlow).withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }

        if (this.craftMissingBtn != null && mouseX >= x + 281 && mouseX < x + 374 && mouseY >= y + 157 && mouseY < y + 172) {
            Component tip;
            if (totalMissingTypes == 0) {
                tip = Component.translatable("gui.aioterminalmod.robot.craft_tip.none_missing").withStyle(ChatFormatting.GREEN);
            } else if (!hasAutocraft) {
                tip = Component.translatable("gui.aioterminalmod.robot.craft_tip.no_terminal").withStyle(ChatFormatting.RED);
            } else if (craftableMissingTypes == 0) {
                tip = Component.translatable("gui.aioterminalmod.robot.craft_tip.no_patterns").withStyle(ChatFormatting.YELLOW);
            } else {
                tip = Component.translatable("gui.aioterminalmod.robot.craft_tip.ready", craftableMissingTypes).withStyle(ChatFormatting.AQUA);
            }
            graphics.setComponentTooltipForNextFrame(this.font, List.of(tip), mouseX, mouseY);
        }

        // Battery tooltip
        if (mouseX >= x + 262 && mouseX < x + 372 && mouseY >= y + 10 && mouseY < y + 22) {
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.translatable("gui.aioterminalmod.robot.battery_tip", pct)
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            if (cellTier != null) {
                tooltip.add(Component.literal("Cell: " + cellTier.getShortLabel() + " (" + cellTier.getRuntimeMinutesIrl() + "m IRL)")
                        .withStyle(ChatFormatting.GOLD));
                tooltip.add(Component.literal(String.format(Locale.US, "%,d / %,d FE", energy, maxEnergy)).withStyle(ChatFormatting.WHITE));
                tooltip.add(Component.literal(String.format(Locale.US, "Est. Runtime: %s (%d FE/t)", timeLabel, drainPerTick))
                        .withStyle(ChatFormatting.GREEN));
            } else {
                tooltip.add(Component.translatable("gui.aioterminalmod.robot.no_cell").withStyle(ChatFormatting.RED));
            }
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, 10, 9, 0xFF00E5FF, false);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        this.scrollOffset = Math.max(0, this.scrollOffset + (scrollY < 0 ? 1 : -1));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        for (EditBox eb : List.of(coordXBox, coordYBox, coordZBox)) {
            if (eb != null && eb.isFocused()) {
                if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
                    applyCoordBoxesToServer();
                    eb.setFocused(false);
                    return true;
                }
                if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                    eb.setFocused(false);
                    return true;
                }
                eb.keyPressed(event);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && this.activeTab == 0) {
            ConstructorRobotSyncPayload sync = getCurrentSync();
            List<ConstructorRobotData.RobotBuildTask> tasks = sync != null ? sync.tasks() : List.of();
            int x = this.leftPos;
            int y = this.topPos;
            double mx = event.x();
            double my = event.y();
            for (int r = 0; r < 2 && (r + scrollOffset) < tasks.size(); r++) {
                int idx = r + scrollOffset;
                int ry = y + 105 + r * 14;
                if (my >= ry && my < ry + 12) {
                    if (mx >= x + 343 && mx < x + 353) {
                        sendAction(ConstructorRobotActionPayload.ACTION_MOVE_UP, idx, 0, BlockPos.ZERO, Direction.NORTH);
                        return true;
                    }
                    if (mx >= x + 353 && mx < x + 363) {
                        sendAction(ConstructorRobotActionPayload.ACTION_MOVE_DOWN, idx, 0, BlockPos.ZERO, Direction.NORTH);
                        return true;
                    }
                    if (mx >= x + 363 && mx < x + 374) {
                        sendAction(ConstructorRobotActionPayload.ACTION_REMOVE_TASK, idx, 0, BlockPos.ZERO, Direction.NORTH);
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private static Component typeComponent(int type) {
        return switch (type) {
            case 1 -> Component.translatable("gui.aioterminalmod.robot.type.power_bank");
            case 2 -> Component.translatable("gui.aioterminalmod.robot.type.blueprint");
            case 3 -> Component.translatable("gui.aioterminalmod.robot.type.space_elev");
            case 4 -> Component.translatable("gui.aioterminalmod.robot.type.steam_turbine");
            default -> Component.translatable("gui.aioterminalmod.robot.type.reactor");
        };
    }

    private static Component statusComponent(int status, int pct, String missingItemName) {
        if (status == AioConstructorRobotEntity.STATUS_CHARGING) {
            return Component.translatable("gui.aioterminalmod.robot.status.charging", pct).withStyle(ChatFormatting.AQUA);
        }
        if (status == AioConstructorRobotEntity.STATUS_MISSING_ITEMS && missingItemName != null && !missingItemName.isEmpty()) {
            return Component.translatable("gui.aioterminalmod.robot.status.missing_item", missingItemName).withStyle(ChatFormatting.RED);
        }
        String key = switch (status) {
            case AioConstructorRobotEntity.STATUS_BUILDING -> "gui.aioterminalmod.robot.status.building";
            case AioConstructorRobotEntity.STATUS_RESTOCKING -> "gui.aioterminalmod.robot.status.restocking";
            case AioConstructorRobotEntity.STATUS_MISSING_ITEMS -> "gui.aioterminalmod.robot.status.missing_items";
            case AioConstructorRobotEntity.STATUS_LOW_BATTERY -> "gui.aioterminalmod.robot.status.low_battery";
            case AioConstructorRobotEntity.STATUS_RETURNING -> "gui.aioterminalmod.robot.status.returning";
            case AioConstructorRobotEntity.STATUS_DEPLETED -> "gui.aioterminalmod.robot.status.depleted";
            case AioConstructorRobotEntity.STATUS_NO_POWER_CELL -> "gui.aioterminalmod.robot.status.no_power_cell";
            case AioConstructorRobotEntity.STATUS_NO_TERMINAL -> "gui.aioterminalmod.robot.status.no_terminal";
            case AioConstructorRobotEntity.STATUS_AT_TERMINAL -> "gui.aioterminalmod.robot.status.at_terminal";
            case AioConstructorRobotEntity.STATUS_BUILD_COMPLETE_UNLINKED -> "gui.aioterminalmod.robot.status.build_complete_unlinked";
            default -> "gui.aioterminalmod.robot.status.idle";
        };
        ChatFormatting color = switch (status) {
            case AioConstructorRobotEntity.STATUS_BUILDING, AioConstructorRobotEntity.STATUS_AT_TERMINAL -> ChatFormatting.GREEN;
            case AioConstructorRobotEntity.STATUS_RESTOCKING -> ChatFormatting.AQUA;
            case AioConstructorRobotEntity.STATUS_MISSING_ITEMS, AioConstructorRobotEntity.STATUS_LOW_BATTERY,
                 AioConstructorRobotEntity.STATUS_DEPLETED, AioConstructorRobotEntity.STATUS_NO_POWER_CELL,
                 AioConstructorRobotEntity.STATUS_NO_TERMINAL -> ChatFormatting.RED;
            default -> ChatFormatting.GRAY;
        };
        return Component.translatable(key).withStyle(color);
    }

    private static void drawOutline(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y + 1, x + 1, y + h - 1, color);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }
}
