package com.cosmicchew.terminalmod.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Persistent DataComponent payload stored on {@link AioConstructorRobotItem} stacks,
 * preserving battery FE, linked AIO Terminal position/dimension, queued build tasks,
 * and 18-slot cargo inventory across item pickup and redeployment.
 */
public record ConstructorRobotData(
        int energy,
        Optional<BlockPos> terminalPos,
        Optional<String> terminalDim,
        List<RobotBuildTask> tasks,
        List<ItemStack> cargo,
        Optional<ItemStack> powerCell,
        Optional<BlockPos> chargePadPos,
        Optional<String> chargePadDim
) {
    public ConstructorRobotData(
            int energy,
            Optional<BlockPos> terminalPos,
            Optional<String> terminalDim,
            List<RobotBuildTask> tasks,
            List<ItemStack> cargo
    ) {
        this(energy, terminalPos, terminalDim, tasks, cargo, Optional.empty(), Optional.empty(), Optional.empty());
    }

    public ConstructorRobotData(
            int energy,
            Optional<BlockPos> terminalPos,
            Optional<String> terminalDim,
            List<RobotBuildTask> tasks,
            List<ItemStack> cargo,
            Optional<ItemStack> powerCell
    ) {
        this(energy, terminalPos, terminalDim, tasks, cargo, powerCell, Optional.empty(), Optional.empty());
    }

    public static final int CARGO_SLOTS = 18;
    public static final int MAX_ENERGY = 360_000; // 15.0 minutes IRL at 20 FE/tick active drain (Tier 1 default)

    public static final ConstructorRobotData EMPTY = new ConstructorRobotData(
            0, Optional.empty(), Optional.empty(), List.of(), List.of(), Optional.empty(), Optional.empty(), Optional.empty()
    );

    public static ConstructorRobotData createWithDefaultCell() {
        ItemStack defaultCell = RobotPowerCellItem.createChargedCell(
                com.cosmicchew.terminalmod.init.ModItems.HIGH_DENSITY_LI_ION_CELL.get()
        );
        return new ConstructorRobotData(
                RobotPowerCellTier.LI_ION.getMaxEnergy(),
                Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(),
                Optional.of(defaultCell)
        );
    }

    public record RobotBuildTask(
            int structureType, // 0 = Nuclear Reactor, 1 = Power Bank, 2 = Custom Blueprint, 3 = Space Elevator, 4 = Steam Turbine
            int size,          // 3..18 (or max axis for blueprint)
            BlockPos origin,
            Direction facing,
            boolean active,
            Optional<StructureBlueprintData> blueprint
    ) {
        public RobotBuildTask(int structureType, int size, BlockPos origin, Direction facing, boolean active) {
            this(structureType, size, origin, facing, active, Optional.empty());
        }

        public RobotBuildTask withOrigin(BlockPos newOrigin) {
            return new RobotBuildTask(this.structureType, this.size, newOrigin, this.facing, this.active, this.blueprint);
        }

        public static final Codec<RobotBuildTask> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("structure_type").forGetter(RobotBuildTask::structureType),
                Codec.INT.fieldOf("size").forGetter(RobotBuildTask::size),
                BlockPos.CODEC.fieldOf("origin").forGetter(RobotBuildTask::origin),
                Direction.CODEC.optionalFieldOf("facing", Direction.NORTH).forGetter(RobotBuildTask::facing),
                Codec.BOOL.optionalFieldOf("active", true).forGetter(RobotBuildTask::active),
                StructureBlueprintData.CODEC.optionalFieldOf("blueprint").forGetter(RobotBuildTask::blueprint)
        ).apply(instance, RobotBuildTask::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, RobotBuildTask> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, RobotBuildTask::structureType,
                ByteBufCodecs.VAR_INT, RobotBuildTask::size,
                BlockPos.STREAM_CODEC, RobotBuildTask::origin,
                Direction.STREAM_CODEC, RobotBuildTask::facing,
                ByteBufCodecs.BOOL, RobotBuildTask::active,
                ByteBufCodecs.optional(StructureBlueprintData.STREAM_CODEC), RobotBuildTask::blueprint,
                RobotBuildTask::new
        );

        public String getStructureName() {
            if (structureType == 4) return "AIO Steam Turbine";
            if (structureType == 3) return "AIO Space Elevator";
            if (structureType == 2 && blueprint.isPresent()) {
                return blueprint.get().name();
            }
            return structureType == 1 ? "Power Bank" : "Nuclear Reactor";
        }
    }

    public static final Codec<ConstructorRobotData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("energy", 0).forGetter(ConstructorRobotData::energy),
            BlockPos.CODEC.optionalFieldOf("terminal_pos").forGetter(ConstructorRobotData::terminalPos),
            Codec.STRING.optionalFieldOf("terminal_dim").forGetter(ConstructorRobotData::terminalDim),
            RobotBuildTask.CODEC.listOf().optionalFieldOf("tasks", List.of()).forGetter(ConstructorRobotData::tasks),
            ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("cargo", List.of()).forGetter(ConstructorRobotData::cargo),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("power_cell").forGetter(ConstructorRobotData::powerCell),
            BlockPos.CODEC.optionalFieldOf("charge_pad_pos").forGetter(ConstructorRobotData::chargePadPos),
            Codec.STRING.optionalFieldOf("charge_pad_dim").forGetter(ConstructorRobotData::chargePadDim)
    ).apply(instance, ConstructorRobotData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ConstructorRobotData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public ConstructorRobotData decode(RegistryFriendlyByteBuf buf) {
            int energy = buf.readVarInt();
            Optional<BlockPos> terminalPos = buf.readBoolean() ? Optional.of(buf.readBlockPos()) : Optional.empty();
            Optional<String> terminalDim = buf.readBoolean() ? Optional.of(buf.readUtf(128)) : Optional.empty();
            int taskCount = buf.readVarInt();
            List<RobotBuildTask> tasks = new ArrayList<>(taskCount);
            for (int i = 0; i < taskCount; i++) {
                tasks.add(RobotBuildTask.STREAM_CODEC.decode(buf));
            }
            int cargoCount = buf.readVarInt();
            List<ItemStack> cargo = new ArrayList<>(cargoCount);
            for (int i = 0; i < cargoCount; i++) {
                cargo.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
            }
            Optional<ItemStack> powerCell = buf.readBoolean() ? Optional.of(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf)) : Optional.empty();
            Optional<BlockPos> chargePadPos = buf.readBoolean() ? Optional.of(buf.readBlockPos()) : Optional.empty();
            Optional<String> chargePadDim = buf.readBoolean() ? Optional.of(buf.readUtf(128)) : Optional.empty();
            return new ConstructorRobotData(energy, terminalPos, terminalDim, tasks, cargo, powerCell, chargePadPos, chargePadDim);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, ConstructorRobotData value) {
            buf.writeVarInt(value.energy());
            buf.writeBoolean(value.terminalPos().isPresent());
            value.terminalPos().ifPresent(buf::writeBlockPos);
            buf.writeBoolean(value.terminalDim().isPresent());
            value.terminalDim().ifPresent(s -> buf.writeUtf(s, 128));
            buf.writeVarInt(value.tasks().size());
            for (RobotBuildTask t : value.tasks()) {
                RobotBuildTask.STREAM_CODEC.encode(buf, t);
            }
            buf.writeVarInt(value.cargo().size());
            for (ItemStack s : value.cargo()) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, s);
            }
            buf.writeBoolean(value.powerCell().isPresent());
            value.powerCell().ifPresent(s -> ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, s));
            buf.writeBoolean(value.chargePadPos().isPresent());
            value.chargePadPos().ifPresent(buf::writeBlockPos);
            buf.writeBoolean(value.chargePadDim().isPresent());
            value.chargePadDim().ifPresent(s -> buf.writeUtf(s, 128));
        }
    };

    public ConstructorRobotData withTerminal(BlockPos pos, String dim) {
        return new ConstructorRobotData(energy, Optional.of(pos.immutable()), Optional.of(dim), tasks, cargo, powerCell, chargePadPos, chargePadDim);
    }

    public ConstructorRobotData withChargePad(BlockPos pos, String dim) {
        return new ConstructorRobotData(energy, terminalPos, terminalDim, tasks, cargo, powerCell, Optional.of(pos.immutable()), Optional.of(dim));
    }
}
