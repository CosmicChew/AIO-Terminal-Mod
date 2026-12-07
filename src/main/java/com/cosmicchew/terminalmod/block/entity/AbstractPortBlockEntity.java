package com.cosmicchew.terminalmod.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

/**
 * Base class for multiblock I/O port block entities that persist a reference
 * to their parent controller block entity.
 */
public abstract class AbstractPortBlockEntity<T extends BlockEntity> extends BlockEntity {
    @Nullable
    private BlockPos controllerPos;

    protected AbstractPortBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public void setControllerPos(@Nullable BlockPos pos) {
        this.controllerPos = pos;
        setChanged();
    }

    @Nullable
    public BlockPos getControllerPos() {
        return controllerPos;
    }

    @Nullable
    protected T getController(Class<T> controllerClass) {
        if (level == null || controllerPos == null || !level.isLoaded(controllerPos)) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(controllerPos);
        return controllerClass.isInstance(be) ? controllerClass.cast(be) : null;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (controllerPos != null) {
            output.putLong("ControllerPos", controllerPos.asLong());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        long raw = input.getLongOr("ControllerPos", Long.MIN_VALUE);
        this.controllerPos = (raw != Long.MIN_VALUE) ? BlockPos.of(raw) : null;
    }
}
