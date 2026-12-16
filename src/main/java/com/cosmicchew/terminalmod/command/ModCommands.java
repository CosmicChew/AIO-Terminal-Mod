package com.cosmicchew.terminalmod.command;

import com.cosmicchew.terminalmod.block.entity.FluidGeneratorBlockEntity;
import com.cosmicchew.terminalmod.block.entity.FluidTankBlockEntity;
import com.cosmicchew.terminalmod.block.entity.PowerCableBlockEntity;
import com.cosmicchew.terminalmod.block.entity.SolidGeneratorBlockEntity;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.block.entity.UniversalCableBlockEntity;
import com.cosmicchew.terminalmod.block.multiblock.FluidTankMultiblock;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.entity.DeployedUnitTracker;
import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import com.cosmicchew.terminalmod.item.BodycamServerManager;
import com.cosmicchew.terminalmod.item.MindChipData;
import com.cosmicchew.terminalmod.item.MindChipItem;
import com.cosmicchew.terminalmod.item.WirelessCardItem;
import com.cosmicchew.terminalmod.network.AioCommandTabletActionPayload;
import net.minecraft.ChatFormatting;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

public class ModCommands {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext buildContext) {
        LiteralArgumentBuilder<CommandSourceStack> terminalMod = buildCommandTree("aioterminalmod", buildContext);
        LiteralArgumentBuilder<CommandSourceStack> aioTerminal = buildCommandTree("aioterminal", buildContext);

        dispatcher.register(terminalMod);
        dispatcher.register(aioTerminal);

        // Standalone alias /filltank <fluid>
        dispatcher.register(Commands.literal("filltank")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.argument("fluid", IdentifierArgument.id())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.FLUID.keySet(), builder))
                        .executes(ctx -> executeFillTank(ctx.getSource(), IdentifierArgument.getId(ctx, "fluid")))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildCommandTree(String rootName, CommandBuildContext buildContext) {
        return Commands.literal(rootName)
                // bodycam (available to all players)
                .then(Commands.literal("bodycam")
                        .then(Commands.literal("request")
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(ctx -> {
                                            ServerPlayer viewer = ctx.getSource().getPlayerOrException();
                                            ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                                            if (viewer.getUUID().equals(target.getUUID())) {
                                                ctx.getSource().sendFailure(Component.translatable("message.aioterminalmod.bodycam.cannot_request_self"));
                                                return 0;
                                            }
                                            var res = BodycamServerManager.requestBodycamConsent(viewer, target);
                                            if (res == BodycamServerManager.ConsentRequestResult.ALREADY_AUTHORIZED) {
                                                ctx.getSource().sendSuccess(() -> Component.translatable(
                                                        "message.aioterminalmod.bodycam.already_authorized",
                                                        target.getDisplayName().getString()), false);
                                                return 1;
                                            }
                                            return res == BodycamServerManager.ConsentRequestResult.REQUEST_SENT ? 1 : 0;
                                        })))
                        .then(Commands.literal("accept")
                                .then(Commands.argument("viewer", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                ctx.getSource().getServer().getPlayerNames(), builder))
                                        .executes(ctx -> {
                                            ServerPlayer target = ctx.getSource().getPlayerOrException();
                                            String viewerName = StringArgumentType.getString(ctx, "viewer");
                                            return BodycamServerManager.acceptBodycamConsent(target, viewerName) ? 1 : 0;
                                        })))
                        .then(Commands.literal("deny")
                                .then(Commands.argument("viewer", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                ctx.getSource().getServer().getPlayerNames(), builder))
                                        .executes(ctx -> {
                                            ServerPlayer target = ctx.getSource().getPlayerOrException();
                                            String viewerName = StringArgumentType.getString(ctx, "viewer");
                                            return BodycamServerManager.denyBodycamConsent(target, viewerName) ? 1 : 0;
                                        })))
                        .then(Commands.literal("revoke")
                                .then(Commands.argument("viewer", StringArgumentType.word())
                                        .suggests((ctx, builder) -> {
                                            java.util.List<String> opts = new java.util.ArrayList<>();
                                            opts.add("all");
                                            java.util.Collections.addAll(opts, ctx.getSource().getServer().getPlayerNames());
                                            return SharedSuggestionProvider.suggest(opts, builder);
                                        })
                                        .executes(ctx -> {
                                            ServerPlayer target = ctx.getSource().getPlayerOrException();
                                            String viewerOrAll = StringArgumentType.getString(ctx, "viewer");
                                            int count = BodycamServerManager.revokeBodycamConsent(target, viewerOrAll);
                                            if (count == 0) {
                                                ctx.getSource().sendFailure(Component.translatable("message.aioterminalmod.bodycam.revoke_none"));
                                                return 0;
                                            }
                                            return count;
                                        }))))

                // mindchip (OP level 2)
                .then(Commands.literal("mindchip")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("max")
                                .executes(ctx -> executeMindChipSet(ctx.getSource(), MindChipData.MAX_KNOWLEDGE, true)))
                        .then(Commands.literal("fill")
                                .executes(ctx -> executeMindChipSet(ctx.getSource(), MindChipData.MAX_KNOWLEDGE, true)))
                        .then(Commands.literal("complete")
                                .executes(ctx -> executeMindChipSet(ctx.getSource(), MindChipData.MAX_KNOWLEDGE, true)))
                        .then(Commands.literal("set")
                                .then(Commands.argument("count", IntegerArgumentType.integer(0, MindChipData.MAX_KNOWLEDGE))
                                        .executes(ctx -> executeMindChipSet(ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "count"), false))))
                        .then(Commands.literal("reset")
                                .executes(ctx -> executeMindChipSet(ctx.getSource(), 0, false)))
                        .then(Commands.literal("inspect")
                                .executes(ctx -> executeMindChipInspect(ctx.getSource()))))

                // unit (OP level 2)
                .then(Commands.literal("unit")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("recharge")
                                .executes(ctx -> executeUnitRechargeByType(ctx.getSource(), "all", ctx.getSource().getPlayerOrException()))
                                .then(Commands.literal("all")
                                        .executes(ctx -> executeUnitRechargeByType(ctx.getSource(), "all", ctx.getSource().getPlayerOrException())))
                                .then(Commands.literal("drones")
                                        .executes(ctx -> executeUnitRechargeByType(ctx.getSource(), "drones", ctx.getSource().getPlayerOrException())))
                                .then(Commands.literal("meks")
                                        .executes(ctx -> executeUnitRechargeByType(ctx.getSource(), "meks", ctx.getSource().getPlayerOrException())))
                                .then(Commands.literal("robots")
                                        .executes(ctx -> executeUnitRechargeByType(ctx.getSource(), "robots", ctx.getSource().getPlayerOrException())))
                                .then(Commands.argument("targets", EntityArgument.entities())
                                        .executes(ctx -> executeUnitRechargeEntities(ctx.getSource(), EntityArgument.getEntities(ctx, "targets")))))
                        .then(Commands.literal("status")
                                .executes(ctx -> executeUnitStatus(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> executeUnitStatus(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))))

                // power
                .then(Commands.literal("power")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("fill")
                                .executes(ctx -> executePowerFill(ctx.getSource(), null))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(ctx -> executePowerFill(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("drain")
                                .executes(ctx -> executePowerDrain(ctx.getSource(), null))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(ctx -> executePowerDrain(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("set")
                                .then(Commands.argument("amount", IntegerArgumentType.integer(0))
                                        .executes(ctx -> executePowerSet(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "amount"), null))
                                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                .executes(ctx -> executePowerSet(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "amount"), BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))))

                // tank
                .then(Commands.literal("tank")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("rebuild")
                                .executes(ctx -> executeTankRebuild(ctx.getSource(), null))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(ctx -> executeTankRebuild(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("clear")
                                .executes(ctx -> executeTankClear(ctx.getSource(), null))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(ctx -> executeTankClear(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("fill")
                                .then(Commands.argument("fluid", ResourceArgument.resource(buildContext, Registries.FLUID))
                                        .then(Commands.argument("amount_mb", IntegerArgumentType.integer(1))
                                                .executes(ctx -> executeTankFill(ctx.getSource(), ResourceArgument.getResource(ctx, "fluid", Registries.FLUID).value(), IntegerArgumentType.getInteger(ctx, "amount_mb"), null))
                                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                        .executes(ctx -> executeTankFill(ctx.getSource(), ResourceArgument.getResource(ctx, "fluid", Registries.FLUID).value(), IntegerArgumentType.getInteger(ctx, "amount_mb"), BlockPosArgument.getLoadedBlockPos(ctx, "pos"))))))))

                // inspect
                .then(Commands.literal("inspect")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ctx -> executeInspect(ctx.getSource(), null))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(ctx -> executeInspect(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))

                // config
                .then(Commands.literal("config")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ctx -> executeConfig(ctx.getSource())))

                // filltank
                .then(Commands.literal("filltank")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("fluid", IdentifierArgument.id())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.FLUID.keySet(), builder))
                                .executes(ctx -> executeFillTank(ctx.getSource(), IdentifierArgument.getId(ctx, "fluid")))));
    }

    private static BlockPos resolvePos(CommandSourceStack source, @Nullable BlockPos pos) throws CommandSyntaxException {
        if (pos != null) return pos;
        if (source.getEntity() instanceof ServerPlayer player) {
            HitResult hit = player.pick(10.0D, 0.0F, false);
            if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult bhr) {
                return bhr.getBlockPos();
            }
        }
        throw new SimpleCommandExceptionType(Component.literal("§c[TerminalMod] No target block within 10 blocks. Look at a block or specify coordinates [x y z].")).create();
    }

    private static final SimpleCommandExceptionType ERR_INVALID_UNIT_TARGET =
            new SimpleCommandExceptionType(Component.translatable("command.aioterminalmod.unit.invalid_target"));

    private static int executeUnitRechargeByType(CommandSourceStack source, String filter, ServerPlayer owner) {
        var server = source.getServer();
        java.util.UUID ownerUuid = owner.getUUID();
        boolean doMeks = filter.equals("all") || filter.equals("meks");
        boolean doDrones = filter.equals("all") || filter.equals("drones");
        boolean doRobots = filter.equals("all") || filter.equals("robots");

        int count = 0;
        for (ServerLevel sl : server.getAllLevels()) {
            for (var e : sl.getAllEntities()) {
                if (!e.isAlive()) continue;
                if (doMeks && e instanceof MekFollowerEntity f && ownerUuid.equals(f.getOwnerUUID())) {
                    f.adminRechargeFull();
                    count++;
                } else if (doDrones && e instanceof AioSecurityDroneEntity d && ownerUuid.equals(d.getOwnerUUID())) {
                    d.adminRechargeFull();
                    count++;
                } else if (doRobots && e instanceof AioConstructorRobotEntity r && ownerUuid.equals(r.getOwnerUUID())) {
                    r.adminRechargeFull();
                    count++;
                }
            }
        }
        if (owner.level() instanceof ServerLevel ownerLevel) {
            AioCommandTabletActionPayload.sendSync(owner, ownerLevel);
        }
        final int finalCount = count;
        source.sendSuccess(() -> Component.translatable("command.aioterminalmod.unit.recharged", finalCount)
                .withStyle(ChatFormatting.GREEN), true);
        return finalCount;
    }

    private static int executeUnitRechargeEntities(CommandSourceStack source, java.util.Collection<? extends net.minecraft.world.entity.Entity> targets)
            throws CommandSyntaxException {
        int count = 0;
        java.util.Set<java.util.UUID> ownersToSync = new java.util.HashSet<>();
        for (var e : targets) {
            if (!e.isAlive()) continue;
            if (e instanceof MekFollowerEntity f) {
                f.adminRechargeFull();
                if (f.getOwnerUUID() != null) ownersToSync.add(f.getOwnerUUID());
                count++;
            } else if (e instanceof AioSecurityDroneEntity d) {
                d.adminRechargeFull();
                if (d.getOwnerUUID() != null) ownersToSync.add(d.getOwnerUUID());
                count++;
            } else if (e instanceof AioConstructorRobotEntity r) {
                r.adminRechargeFull();
                if (r.getOwnerUUID() != null) ownersToSync.add(r.getOwnerUUID());
                count++;
            }
        }
        if (count == 0) {
            throw ERR_INVALID_UNIT_TARGET.create();
        }
        var server = source.getServer();
        for (java.util.UUID ownerUuid : ownersToSync) {
            ServerPlayer sp = server.getPlayerList().getPlayer(ownerUuid);
            if (sp != null && sp.level() instanceof ServerLevel sl) {
                AioCommandTabletActionPayload.sendSync(sp, sl);
            }
        }
        final int finalCount = count;
        source.sendSuccess(() -> Component.translatable("command.aioterminalmod.unit.recharged", finalCount)
                .withStyle(ChatFormatting.GREEN), true);
        return finalCount;
    }

    private static int executeUnitStatus(CommandSourceStack source, ServerPlayer targetPlayer) {
        var server = source.getServer();
        java.util.UUID ownerUuid = targetPlayer.getUUID();
        String playerName = targetPlayer.getDisplayName().getString();

        java.util.List<Component> rows = new java.util.ArrayList<>();
        int mekCount = 0;
        int droneCount = 0;
        int robotCount = 0;

        for (ServerLevel sl : server.getAllLevels()) {
            String dim = sl.dimension().identifier().getPath();
            for (var e : sl.getAllEntities()) {
                if (!e.isAlive()) continue;
                if (e instanceof MekFollowerEntity f && ownerUuid.equals(f.getOwnerUUID())) {
                    mekCount++;
                    int hpPct = f.getMaxHealth() > 0 ? Math.round((f.getHealth() * 100.0F) / f.getMaxHealth()) : 0;
                    int fePct = f.getMaxEnergy() > 0 ? Math.round((f.getEnergy() * 100.0F) / f.getMaxEnergy()) : 0;
                    String chipInfo;
                    if (f.hasCompletedMindChip()) {
                        chipInfo = "Chip: 100%";
                    } else if (f.getInstalledMindChip() != null) {
                        chipInfo = "Chip: " + f.getInstalledMindChipData().knowledge() + "/" + MindChipData.MAX_KNOWLEDGE;
                    } else {
                        chipInfo = "Chip: Missing";
                    }
                    rows.add(Component.translatable("command.aioterminalmod.unit.status_row_mek",
                            f.getDisplayName().getString(),
                            f.getCommandMode().getLabel(),
                            hpPct, f.getEnergy(), f.getMaxEnergy(), fePct,
                            dim, f.blockPosition().getX(), f.blockPosition().getY(), f.blockPosition().getZ(),
                            chipInfo).withStyle(ChatFormatting.AQUA));
                } else if (e instanceof AioSecurityDroneEntity d && ownerUuid.equals(d.getOwnerUUID())) {
                    droneCount++;
                    int hpPct = d.getMaxHealth() > 0 ? Math.round((d.getHealth() * 100.0F) / d.getMaxHealth()) : 0;
                    int fePct = d.getMaxEnergy() > 0 ? Math.round((d.getEnergy() * 100.0F) / d.getMaxEnergy()) : 0;
                    String modeStr = switch (d.getMode()) {
                        case AioSecurityDroneEntity.MODE_SENTRY_ONLY -> "Sentry Only";
                        case AioSecurityDroneEntity.MODE_REPAIR_ONLY -> "Repair Only";
                        default -> "Sentry & Repair";
                    };
                    rows.add(Component.translatable("command.aioterminalmod.unit.status_row",
                            "DRONE", d.getDisplayName().getString(), modeStr,
                            hpPct, d.getEnergy(), d.getMaxEnergy(), fePct,
                            dim, d.blockPosition().getX(), d.blockPosition().getY(), d.blockPosition().getZ())
                            .withStyle(ChatFormatting.RED));
                } else if (e instanceof AioConstructorRobotEntity r && ownerUuid.equals(r.getOwnerUUID())) {
                    robotCount++;
                    int hpPct = r.getMaxHealth() > 0 ? Math.round((r.getHealth() * 100.0F) / r.getMaxHealth()) : 0;
                    int fePct = r.getMaxEnergy() > 0 ? Math.round((r.getEnergy() * 100.0F) / r.getMaxEnergy()) : 0;
                    String modeStr = switch (r.getCommandModeIndex()) {
                        case 1 -> "Active / Build";
                        case 2 -> "Return to Pad";
                        case 3 -> "Charging";
                        case 4 -> "Docked / Charged";
                        default -> "Standby";
                    };
                    rows.add(Component.translatable("command.aioterminalmod.unit.status_row",
                            "ROBOT", r.getDisplayName().getString(), modeStr,
                            hpPct, r.getEnergy(), r.getMaxEnergy(), fePct,
                            dim, r.blockPosition().getX(), r.blockPosition().getY(), r.blockPosition().getZ())
                            .withStyle(ChatFormatting.GOLD));
                }
            }
        }

        int mekMax = DeployedUnitTracker.getMekFollowerCap();
        int droneMax = DeployedUnitTracker.getSecurityDroneCap();
        int robotMax = DeployedUnitTracker.getConstructorRobotCap();
        final int fMek = mekCount;
        final int fDrone = droneCount;
        final int fRobot = robotCount;

        source.sendSuccess(() -> Component.translatable("command.aioterminalmod.unit.status_header",
                playerName, fMek, mekMax, fDrone, droneMax, fRobot, robotMax)
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), false);

        if (rows.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("command.aioterminalmod.unit.status_empty", playerName)
                    .withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        for (Component row : rows) {
            source.sendSuccess(() -> row, false);
        }
        return rows.size();
    }

    private static final SimpleCommandExceptionType ERR_NO_MIND_CHIP =
            new SimpleCommandExceptionType(Component.translatable("command.aioterminalmod.mindchip.no_chip"));

    private static ItemStack findHeldMindChip(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (!main.isEmpty() && main.getItem() instanceof MindChipItem) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        if (!off.isEmpty() && off.getItem() instanceof MindChipItem) {
            return off;
        }
        return ItemStack.EMPTY;
    }

    private static int executeMindChipSet(CommandSourceStack source, int count, boolean maxedMessage) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ItemStack chip = findHeldMindChip(player);
        if (chip.isEmpty()) {
            throw ERR_NO_MIND_CHIP.create();
        }
        int clamped = Math.max(0, Math.min(MindChipData.MAX_KNOWLEDGE, count));
        MindChipData updated = MindChipItem.getChipData(chip).withKnowledge(clamped);
        MindChipItem.setChipData(chip, updated);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();

        int pct = Math.round((clamped * 100.0F) / MindChipData.MAX_KNOWLEDGE);
        if (maxedMessage) {
            source.sendSuccess(() -> Component.translatable(
                    "command.aioterminalmod.mindchip.maxed", clamped, MindChipData.MAX_KNOWLEDGE), true);
        } else if (clamped == 0) {
            source.sendSuccess(() -> Component.translatable(
                    "command.aioterminalmod.mindchip.reset", MindChipData.MAX_KNOWLEDGE), true);
        } else {
            source.sendSuccess(() -> Component.translatable(
                    "command.aioterminalmod.mindchip.set", clamped, MindChipData.MAX_KNOWLEDGE, pct), true);
        }
        return 1;
    }

    private static int executeMindChipInspect(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ItemStack chip = findHeldMindChip(player);
        if (chip.isEmpty()) {
            throw ERR_NO_MIND_CHIP.create();
        }
        MindChipData data = MindChipItem.getChipData(chip);
        int scans = data.knowledge();
        int pct = Math.round((scans * 100.0F) / MindChipData.MAX_KNOWLEDGE);
        boolean ready = scans >= MindChipData.MAX_KNOWLEDGE;
        source.sendSuccess(() -> Component.translatable(
                ready ? "command.aioterminalmod.mindchip.inspect_ready" : "command.aioterminalmod.mindchip.inspect_incomplete",
                scans, MindChipData.MAX_KNOWLEDGE, pct), false);
        return 1;
    }

    private static int executePowerFill(CommandSourceStack source, @Nullable BlockPos specifiedPos) throws CommandSyntaxException {
        BlockPos pos = resolvePos(source, specifiedPos);
        ServerLevel level = source.getLevel();
        BlockEntity be = level.getBlockEntity(pos);

        if (be instanceof TerminalBlockEntity tbe) {
            int max = tbe.getMaxEnergy();
            tbe.setStoredEnergy(max);
            source.sendSuccess(() -> Component.literal("§a[TerminalMod] Filled Terminal energy at " + pos.toShortString() + " to " + max + " FE."), true);
            return 1;
        } else if (be instanceof SolidGeneratorBlockEntity sbe) {
            int max = sbe.getMaxEnergy();
            sbe.setStoredEnergy(max);
            source.sendSuccess(() -> Component.literal("§a[TerminalMod] Filled Solid Generator energy at " + pos.toShortString() + " to " + max + " FE."), true);
            return 1;
        } else if (be instanceof FluidGeneratorBlockEntity fbe) {
            int max = FluidGeneratorBlockEntity.MAX_ENERGY;
            fbe.setStoredEnergy(max);
            source.sendSuccess(() -> Component.literal("§a[TerminalMod] Filled Fluid Generator energy at " + pos.toShortString() + " to " + max + " FE."), true);
            return 1;
        } else if (be instanceof PowerCableBlockEntity pbe) {
            int max = pbe.getEffectiveCapacity();
            pbe.setStoredEnergy(max);
            source.sendSuccess(() -> Component.literal("§a[TerminalMod] Filled Power Cable energy at " + pos.toShortString() + " to " + max + " FE."), true);
            return 1;
        } else if (be instanceof UniversalCableBlockEntity ube) {
            ube.setStoredEnergy(UniversalCableBlockEntity.MAX_ENERGY);
            source.sendSuccess(() -> Component.literal("§a[TerminalMod] Filled Universal Cable energy at " + pos.toShortString() + " to " + UniversalCableBlockEntity.MAX_ENERGY + " FE."), true);
            return 1;
        }

        EnergyHandler energyHandler = level.getCapability(Capabilities.Energy.BLOCK, pos, null);
        if (energyHandler != null) {
            int space = (int) Math.min(energyHandler.getCapacityAsLong() - energyHandler.getAmountAsLong(), Integer.MAX_VALUE);
            if (space > 0) {
                try (Transaction tx = Transaction.open(null)) {
                    energyHandler.insert(space, tx);
                    tx.commit();
                }
            }
            source.sendSuccess(() -> Component.literal("§a[TerminalMod] Filled energy capability at " + pos.toShortString() + "."), true);
            return 1;
        }

        source.sendFailure(Component.literal("§c[TerminalMod] Block at " + pos.toShortString() + " does not store energy."));
        return 0;
    }

    private static int executePowerDrain(CommandSourceStack source, @Nullable BlockPos specifiedPos) throws CommandSyntaxException {
        BlockPos pos = resolvePos(source, specifiedPos);
        ServerLevel level = source.getLevel();
        BlockEntity be = level.getBlockEntity(pos);

        if (be instanceof TerminalBlockEntity tbe) {
            tbe.setStoredEnergy(0);
            source.sendSuccess(() -> Component.literal("§e[TerminalMod] Drained all energy from Terminal at " + pos.toShortString() + "."), true);
            return 1;
        } else if (be instanceof SolidGeneratorBlockEntity sbe) {
            sbe.setStoredEnergy(0);
            source.sendSuccess(() -> Component.literal("§e[TerminalMod] Drained all energy from Solid Generator at " + pos.toShortString() + "."), true);
            return 1;
        } else if (be instanceof FluidGeneratorBlockEntity fbe) {
            fbe.setStoredEnergy(0);
            source.sendSuccess(() -> Component.literal("§e[TerminalMod] Drained all energy from Fluid Generator at " + pos.toShortString() + "."), true);
            return 1;
        } else if (be instanceof PowerCableBlockEntity pbe) {
            pbe.setStoredEnergy(0);
            source.sendSuccess(() -> Component.literal("§e[TerminalMod] Drained all energy from Power Cable at " + pos.toShortString() + "."), true);
            return 1;
        } else if (be instanceof UniversalCableBlockEntity ube) {
            ube.setStoredEnergy(0);
            source.sendSuccess(() -> Component.literal("§e[TerminalMod] Drained all energy from Universal Cable at " + pos.toShortString() + "."), true);
            return 1;
        }

        source.sendFailure(Component.literal("§c[TerminalMod] Block at " + pos.toShortString() + " does not store energy."));
        return 0;
    }

    private static int executePowerSet(CommandSourceStack source, int amount, @Nullable BlockPos specifiedPos) throws CommandSyntaxException {
        BlockPos pos = resolvePos(source, specifiedPos);
        ServerLevel level = source.getLevel();
        BlockEntity be = level.getBlockEntity(pos);

        if (be instanceof TerminalBlockEntity tbe) {
            tbe.setStoredEnergy(amount);
            source.sendSuccess(() -> Component.literal("§a[TerminalMod] Set Terminal energy at " + pos.toShortString() + " to " + tbe.getStoredEnergy() + " FE."), true);
            return 1;
        } else if (be instanceof SolidGeneratorBlockEntity sbe) {
            sbe.setStoredEnergy(amount);
            source.sendSuccess(() -> Component.literal("§a[TerminalMod] Set Solid Generator energy at " + pos.toShortString() + " to " + sbe.getStoredEnergy() + " FE."), true);
            return 1;
        } else if (be instanceof FluidGeneratorBlockEntity fbe) {
            fbe.setStoredEnergy(amount);
            source.sendSuccess(() -> Component.literal("§a[TerminalMod] Set Fluid Generator energy at " + pos.toShortString() + " to " + fbe.getStoredEnergy() + " FE."), true);
            return 1;
        } else if (be instanceof PowerCableBlockEntity pbe) {
            pbe.setStoredEnergy(amount);
            source.sendSuccess(() -> Component.literal("§a[TerminalMod] Set Power Cable energy at " + pos.toShortString() + " to " + pbe.getStoredEnergy() + " FE."), true);
            return 1;
        } else if (be instanceof UniversalCableBlockEntity ube) {
            ube.setStoredEnergy(amount);
            source.sendSuccess(() -> Component.literal("§a[TerminalMod] Set Universal Cable energy at " + pos.toShortString() + " to " + ube.getStoredEnergy() + " FE."), true);
            return 1;
        }

        source.sendFailure(Component.literal("§c[TerminalMod] Block at " + pos.toShortString() + " does not store energy."));
        return 0;
    }

    private static int executeTankRebuild(CommandSourceStack source, @Nullable BlockPos specifiedPos) throws CommandSyntaxException {
        BlockPos pos = resolvePos(source, specifiedPos);
        ServerLevel level = source.getLevel();
        BlockEntity be = level.getBlockEntity(pos);

        if (be instanceof FluidTankBlockEntity tankBe) {
            FluidTankMultiblock.onTankPlaced(level, pos);
            FluidTankBlockEntity ctrl = tankBe.getController();
            int w = ctrl.getMultiblockWidth();
            int h = ctrl.getMultiblockHeight();
            int d = ctrl.getMultiblockDepth();
            long cap = ctrl.getCapacity();
            source.sendSuccess(() -> Component.literal(String.format("§a[TerminalMod] Rebuilt fluid tank multiblock at %s: %dx%dx%d (Capacity: %,d mB).",
                    pos.toShortString(), w, h, d, cap)), true);
            return 1;
        }

        source.sendFailure(Component.literal("§c[TerminalMod] Block at " + pos.toShortString() + " is not a Fluid Tank."));
        return 0;
    }

    private static int executeTankFill(CommandSourceStack source, Fluid fluid, int amountMb, @Nullable BlockPos specifiedPos) throws CommandSyntaxException {
        BlockPos pos = resolvePos(source, specifiedPos);
        ServerLevel level = source.getLevel();
        BlockEntity be = level.getBlockEntity(pos);

        if (be instanceof FluidTankBlockEntity tankBe) {
            ResourceHandler<FluidResource> handler = tankBe.getFluidResourceHandler(null);
            if (handler != null) {
                int filled;
                try (Transaction tx = Transaction.openRoot()) {
                    filled = handler.insert(FluidResource.of(fluid), amountMb, tx);
                    if (filled > 0) {
                        tx.commit();
                    }
                }
                int finalFilled = filled;
                source.sendSuccess(() -> Component.literal(String.format("§a[TerminalMod] Filled %,d mB of %s into tank at %s (Total: %,d / %,d mB).",
                        finalFilled, BuiltInRegistries.FLUID.getKey(fluid), pos.toShortString(), tankBe.getStoredAmount(), tankBe.getCapacity())), true);
                return 1;
            }
        } else if (be instanceof FluidGeneratorBlockEntity fbe) {
            ResourceHandler<FluidResource> handler = fbe.getFluidResourceHandler(null);
            if (handler != null) {
                int filled;
                try (Transaction tx = Transaction.openRoot()) {
                    filled = handler.insert(FluidResource.of(fluid), amountMb, tx);
                    if (filled > 0) {
                        tx.commit();
                    }
                }
                int finalFilled = filled;
                source.sendSuccess(() -> Component.literal(String.format("§a[TerminalMod] Filled %,d mB of %s into generator tank at %s (Total: %,d / %,d mB).",
                        finalFilled, BuiltInRegistries.FLUID.getKey(fluid), pos.toShortString(), fbe.getStoredAmount(), FluidGeneratorBlockEntity.TANK_CAPACITY)), true);
                return 1;
            }
        }

        source.sendFailure(Component.literal("§c[TerminalMod] Block at " + pos.toShortString() + " is not a valid fluid container."));
        return 0;
    }

    private static int executeTankClear(CommandSourceStack source, @Nullable BlockPos specifiedPos) throws CommandSyntaxException {
        BlockPos pos = resolvePos(source, specifiedPos);
        ServerLevel level = source.getLevel();
        BlockEntity be = level.getBlockEntity(pos);

        if (be instanceof FluidTankBlockEntity tankBe) {
            ResourceHandler<FluidResource> handler = tankBe.getFluidResourceHandler(null);
            if (handler != null) {
                clearFluidHandler(handler);
                source.sendSuccess(() -> Component.literal("§e[TerminalMod] Cleared all fluid from tank at " + pos.toShortString() + "."), true);
                return 1;
            }
        } else if (be instanceof FluidGeneratorBlockEntity fbe) {
            ResourceHandler<FluidResource> handler = fbe.getFluidResourceHandler(null);
            if (handler != null) {
                clearFluidHandler(handler);
                source.sendSuccess(() -> Component.literal("§e[TerminalMod] Cleared all fluid from generator tank at " + pos.toShortString() + "."), true);
                return 1;
            }
        }

        source.sendFailure(Component.literal("§c[TerminalMod] Block at " + pos.toShortString() + " is not a valid fluid container."));
        return 0;
    }

    private static void clearFluidHandler(ResourceHandler<FluidResource> handler) {
        try (Transaction tx = Transaction.openRoot()) {
            boolean extractedAny = false;
            for (int i = 0; i < handler.size(); i++) {
                FluidResource res = handler.getResource(i);
                int amt = handler.getAmountAsInt(i);
                if (!res.isEmpty() && amt > 0) {
                    if (handler.extract(i, res, amt, tx) > 0) {
                        extractedAny = true;
                    }
                }
            }
            if (extractedAny) {
                tx.commit();
            }
        }
    }

    private static int executeInspect(CommandSourceStack source, @Nullable BlockPos specifiedPos) throws CommandSyntaxException {
        BlockPos pos = resolvePos(source, specifiedPos);
        ServerLevel level = source.getLevel();
        BlockEntity be = level.getBlockEntity(pos);

        if (be == null) {
            source.sendFailure(Component.literal("§c[TerminalMod] No BlockEntity at " + pos.toShortString() + " (" + BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()) + ")"));
            return 0;
        }

        if (be instanceof TerminalBlockEntity tbe) {
            source.sendSuccess(() -> Component.literal("§b=== [Terminal Block Inspection: " + pos.toShortString() + "] ==="), false);
            source.sendSuccess(() -> Component.literal(String.format("§7• Power: §f%,d §7/ §f%,d FE §7(Requires Power: §e%s§7)",
                    tbe.getStoredEnergy(), tbe.getMaxEnergy(), ServerConfig.isRequirePower())), false);

            boolean activeCharge = tbe.isWirelessChargingActive(level.getGameTime());
            int chargeRate = tbe.getLastWirelessChargeRate();
            String chargeStatus = !ServerConfig.isWirelessChargingEnabled() ? "§cDisabled in Config" :
                    (activeCharge ? String.format("§aActive (Charging at §e%d FE/t§a, Max Rate: §e%d FE/t§a)", chargeRate, ServerConfig.getWirelessChargeRateFePerTick()) :
                            String.format("§7Idle (Configured Rate: §e%d FE/t§7)", ServerConfig.getWirelessChargeRateFePerTick()));
            source.sendSuccess(() -> Component.literal("§7• Wireless FE Charging: " + chargeStatus), false);

            ItemStack bay0 = tbe.getDriveContainer().getItem(0);
            ItemStack bay1 = tbe.getDriveContainer().getItem(1);
            source.sendSuccess(() -> Component.literal("§7• Drive Bay 0 (Item): " + (bay0.isEmpty() ? "§8Empty" : "§a" + bay0.getHoverName().getString())), false);
            source.sendSuccess(() -> Component.literal("§7• Drive Bay 1 (Fluid): " + (bay1.isEmpty() ? "§8Empty" : "§9" + bay1.getHoverName().getString())), false);

            ItemStack card = tbe.getWirelessSlot().getItem(0);
            if (!card.isEmpty() && WirelessCardItem.isLinked(card)) {
                source.sendSuccess(() -> Component.literal("§7• Wireless Link Slot: §aLinked to " +
                        WirelessCardItem.getLinkedPos(card).toShortString() + " [" + WirelessCardItem.getLinkedDimension(card).identifier() + "]"), false);
            } else {
                source.sendSuccess(() -> Component.literal("§7• Wireless Link Slot: " + (card.isEmpty() ? "§8Empty" : "§eUnlinked Card")), false);
            }
            return 1;
        }

        if (be instanceof FluidTankBlockEntity tankBe) {
            FluidTankBlockEntity ctrl = tankBe.getController();
            source.sendSuccess(() -> Component.literal("§b=== [Fluid Tank Inspection: " + pos.toShortString() + "] ==="), false);
            source.sendSuccess(() -> Component.literal("§7• Role: " + (tankBe.isController() ? "§6Controller" : "§7Member (Controller at " + ctrl.getBlockPos().toShortString() + ")")), false);
            source.sendSuccess(() -> Component.literal(String.format("§7• Dimensions: §e%dx%dx%d §7(Volume: §f%d blocks§7)",
                    ctrl.getMultiblockWidth(), ctrl.getMultiblockHeight(), ctrl.getMultiblockDepth(),
                    ctrl.getMultiblockWidth() * ctrl.getMultiblockHeight() * ctrl.getMultiblockDepth())), false);
            String fluidName = ctrl.getLockedFluid() == Fluids.EMPTY ? "Empty" : BuiltInRegistries.FLUID.getKey(ctrl.getLockedFluid()).toString();
            source.sendSuccess(() -> Component.literal(String.format("§7• Fluid: §b%s §7(§f%,d §7/ §f%,d mB) §7[§e%.1f%%§7]",
                    fluidName, ctrl.getStoredAmount(), ctrl.getCapacity(),
                    ctrl.getCapacity() > 0 ? (ctrl.getStoredAmount() * 100.0 / ctrl.getCapacity()) : 0.0)), false);
            return 1;
        }

        if (be instanceof SolidGeneratorBlockEntity sbe) {
            source.sendSuccess(() -> Component.literal("§b=== [Solid Generator Inspection: " + pos.toShortString() + "] ==="), false);
            source.sendSuccess(() -> Component.literal(String.format("§7• Power: §f%,d §7/ §f%,d FE", sbe.getStoredEnergy(), sbe.getMaxEnergy())), false);
            source.sendSuccess(() -> Component.literal(String.format("§7• Generation Rate: §e%d FE/t §7(Burning: %s§7, BurnTime: §f%d§7/§f%d ticks§7)",
                    sbe.getGenerationRate(), sbe.isBurning() ? "§aYes" : "§cNo", sbe.getBurnTime(), sbe.getMaxBurnTime())), false);
            ItemStack fuel = sbe.getItem(SolidGeneratorBlockEntity.SLOT_FUEL);
            ItemStack charge = sbe.getItem(SolidGeneratorBlockEntity.SLOT_CHARGE);
            source.sendSuccess(() -> Component.literal("§7• Fuel Slot: " + (fuel.isEmpty() ? "§8Empty" : "§f" + fuel.getCount() + "x " + fuel.getHoverName().getString())), false);
            source.sendSuccess(() -> Component.literal("§7• Charge Slot: " + (charge.isEmpty() ? "§8Empty" : "§b" + charge.getHoverName().getString())), false);
            return 1;
        }

        if (be instanceof FluidGeneratorBlockEntity fbe) {
            source.sendSuccess(() -> Component.literal("§b=== [Fluid Generator Inspection: " + pos.toShortString() + "] ==="), false);
            source.sendSuccess(() -> Component.literal(String.format("§7• Power: §f%,d §7/ §f%,d FE", fbe.getStoredEnergy(), FluidGeneratorBlockEntity.MAX_ENERGY)), false);
            String fluidName = fbe.getLockedFluid() == Fluids.EMPTY ? "Empty" : BuiltInRegistries.FLUID.getKey(fbe.getLockedFluid()).toString();
            source.sendSuccess(() -> Component.literal(String.format("§7• Internal Tank: §b%s §7(§f%,d §7/ §f%,d mB)",
                    fluidName, fbe.getStoredAmount(), FluidGeneratorBlockEntity.TANK_CAPACITY)), false);
            source.sendSuccess(() -> Component.literal(String.format("§7• Burning: %s §7(BurnTime: §f%d§7/§f%d ticks§7, Rate: §e%d FE/t§7)",
                    fbe.isBurning() ? "§aYes" : "§cNo", fbe.getBurnTime(), fbe.getMaxBurnTime(), fbe.getActiveRate())), false);
            ItemStack charge = fbe.getItem(FluidGeneratorBlockEntity.SLOT_CHARGE);
            source.sendSuccess(() -> Component.literal("§7• Charge Slot: " + (charge.isEmpty() ? "§8Empty" : "§b" + charge.getHoverName().getString())), false);
            return 1;
        }

        if (be instanceof UniversalCableBlockEntity ube) {
            source.sendSuccess(() -> Component.literal("§b=== [Universal Cable Inspection: " + pos.toShortString() + "] ==="), false);
            source.sendSuccess(() -> Component.literal(String.format("§7• Channels: Energy (§e%s§7), Fluid (§b%s§7), Item (§a%s§7)",
                    ube.isEnergyChannelEnabled() ? "ON" : "OFF", ube.isFluidChannelEnabled() ? "ON" : "OFF", ube.isItemChannelEnabled() ? "ON" : "OFF")), false);
            source.sendSuccess(() -> Component.literal(String.format("§7• Stored Energy: §f%,d §7/ §f%,d FE", ube.getStoredEnergy(), UniversalCableBlockEntity.MAX_ENERGY)), false);
            String fluidName = ube.getStoredFluid() == Fluids.EMPTY ? "Empty" : BuiltInRegistries.FLUID.getKey(ube.getStoredFluid()).toString();
            source.sendSuccess(() -> Component.literal(String.format("§7• Stored Fluid: §b%s §7(§f%,d §7/ §f%,d mB)", fluidName, ube.getStoredFluidAmount(), UniversalCableBlockEntity.MAX_FLUID)), false);
            return 1;
        }

        if (be instanceof PowerCableBlockEntity pbe) {
            source.sendSuccess(() -> Component.literal("§b=== [Power Cable Inspection: " + pos.toShortString() + "] ==="), false);
            source.sendSuccess(() -> Component.literal(String.format("§7• Stored Energy: §f%,d §7/ §f%,d FE", pbe.getStoredEnergy(), pbe.getEffectiveCapacity())), false);
            return 1;
        }

        source.sendSuccess(() -> Component.literal("§7[TerminalMod] Inspected generic block entity: §f" + BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType())), false);
        return 1;
    }

    private static int executeConfig(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("§6=== [TerminalMod Server Configuration] ==="), false);
        source.sendSuccess(() -> Component.literal(String.format("§e[Power] §7Require Power: §f%s §7| Idle Drain: §f%d FE/t §7| Op Cost: §f%d FE §7| Max Terminal FE: §f%,d §7| Max Handheld FE: §f%,d §7| Wireless Charging: §f%s §7(Rate: §f%d FE/t§7)",
                ServerConfig.isRequirePower(), ServerConfig.getTerminalBaseIdleDrain(), ServerConfig.getTerminalOperationCost(),
                ServerConfig.getTerminalMaxEnergy(), ServerConfig.getHandheldMaxEnergy(), ServerConfig.isWirelessChargingEnabled(), ServerConfig.getWirelessChargeRateFePerTick())), false);
        source.sendSuccess(() -> Component.literal(String.format("§e[Generators] §7Solid Gen: §f%d FE/t §7| Fluid Gen (Lava: §f%d§7, XP: §f%d§7, Milk: §f%d FE/t§7) | Charge Slot Rate: §f%d FE/t",
                ServerConfig.getSolidGeneratorFePerTick(), ServerConfig.getFluidGeneratorLavaFePerTick(), ServerConfig.getFluidGeneratorXpFePerTick(),
                ServerConfig.getFluidGeneratorMilkFePerTick(), ServerConfig.getGeneratorChargeSlotRate())), false);
        source.sendSuccess(() -> Component.literal(String.format("§e[Logistics] §7Item Rate: §f%d items §7| Fluid Rate: §f%,d mB §7| Cable Rate: §f%,d FE/t §7| Interval: §f%d ticks §7| Max Net Size: §f%d",
                ServerConfig.getItemPipeTransferRate(), ServerConfig.getFluidPipeTransferRate(), ServerConfig.getPowerCableTransferRate(),
                ServerConfig.getCableTickInterval(), ServerConfig.getMaxCableNetworkSize())), false);
        source.sendSuccess(() -> Component.literal(String.format("§e[Tanks & Storage] §7Capacity/Block: §f%,d mB §7| Max Bounds: §f%dx%dx%d §7| Cross-Dimension: §f%s §7| Max Wireless Range: §f%d blocks",
                ServerConfig.getTankCapacityPerBlock(), ServerConfig.getTankMaxWidth(), ServerConfig.getTankMaxHeight(), ServerConfig.getTankMaxWidth(),
                ServerConfig.isAllowCrossDimensionalHandheld(), ServerConfig.getMaxWirelessRange())), false);
        return 1;
    }

    private static int executeFillTank(CommandSourceStack source, Identifier fluidId) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("§c[TerminalMod] This command can only be executed by a player holding a tank."));
            return 0;
        }

        ItemStack heldStack = player.getMainHandItem();
        if (heldStack.isEmpty()) {
            source.sendFailure(Component.literal("§c[TerminalMod] You must be holding a valid TerminalMod fluid tank in your main hand."));
            return 0;
        }

        // Verify the held item is a tank item/block-item from terminalmod supporting either Capabilities.Fluid.ITEM or custom fluid DataComponentType
        var itemAccess = ItemAccess.forPlayerInteraction(player, InteractionHand.MAIN_HAND).oneByOne();
        ResourceHandler<FluidResource> itemFluidHandler = itemAccess.getCapability(Capabilities.Fluid.ITEM);
        boolean isTankItem = heldStack.is(com.cosmicchew.terminalmod.init.ModItems.FLUID_TANK_ITEM.get())
                || heldStack.is(com.cosmicchew.terminalmod.init.ModItems.TANK_VALVE_ITEM.get())
                || (heldStack.getItem() instanceof BlockItem bi && (bi.getBlock() instanceof com.cosmicchew.terminalmod.block.FluidTankBlock || bi.getBlock() instanceof com.cosmicchew.terminalmod.block.TankValveBlock))
                || heldStack.has(com.cosmicchew.terminalmod.init.ModDataComponents.STORED_FLUID.get())
                || itemFluidHandler != null;

        if (!isTankItem) {
            source.sendFailure(Component.literal("§c[TerminalMod] Held item '" + heldStack.getHoverName().getString() + "' is not a valid TerminalMod fluid tank."));
            return 0;
        }

        if (!BuiltInRegistries.FLUID.containsKey(fluidId)) {
            source.sendFailure(Component.literal("§c[TerminalMod] Unknown or unregistered fluid: " + fluidId));
            return 0;
        }

        Fluid fluid = BuiltInRegistries.FLUID.getValue(fluidId);
        if (fluid == null || fluid == Fluids.EMPTY) {
            source.sendFailure(Component.literal("§c[TerminalMod] Cannot fill tank with empty fluid: " + fluidId));
            return 0;
        }

        FluidResource fluidResource = FluidResource.of(fluid);
        int maxCapacity = (int) FluidTankBlockEntity.BASE_CAPACITY_MB;
        if (itemFluidHandler != null && itemFluidHandler.size() > 0) {
            int cap = itemFluidHandler.getCapacityAsInt(0, fluidResource);
            if (cap > 0) maxCapacity = cap;
        }

        FluidStack filledStack = new FluidStack(fluid, maxCapacity);

        // 1. Set mod's custom fluid DataComponent
        heldStack.set(com.cosmicchew.terminalmod.init.ModDataComponents.STORED_FLUID.get(), filledStack);

        // 2. Set CustomData tag for block placement NBT preservation
        CompoundTag tag = heldStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putString("LockedFluid", fluidId.toString());
        tag.putLong("StoredAmount", (long) maxCapacity);
        heldStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

        // 3. Update Item Capability handler if present
        if (itemFluidHandler != null) {
            try (Transaction tx = Transaction.openRoot()) {
                for (int i = 0; i < itemFluidHandler.size(); i++) {
                    FluidResource existing = itemFluidHandler.getResource(i);
                    int amt = itemFluidHandler.getAmountAsInt(i);
                    if (!existing.isEmpty() && amt > 0) {
                        itemFluidHandler.extract(i, existing, amt, tx);
                    }
                }
                itemFluidHandler.insert(fluidResource, maxCapacity, tx);
                tx.commit();
            }
        }

        player.containerMenu.broadcastChanges();

        String fluidName = fluid.defaultFluidState().createLegacyBlock().getBlock().getName().getString();
        int finalCapacity = maxCapacity;
        source.sendSuccess(() -> Component.literal("§a[TerminalMod] Successfully filled held "
                + heldStack.getHoverName().getString() + " with "
                + String.format(java.util.Locale.US, "%,d", finalCapacity) + " mB of "
                + fluidName + " (" + fluidId + ")."), true);

        return 1;
    }
}
