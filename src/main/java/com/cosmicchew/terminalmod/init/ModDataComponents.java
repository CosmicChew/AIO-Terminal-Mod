package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.item.CargoPodData;
import com.cosmicchew.terminalmod.item.ConstructorRobotData;
import com.cosmicchew.terminalmod.item.MekFollowerData;
import com.cosmicchew.terminalmod.item.MekSuitUpgradeData;
import com.cosmicchew.terminalmod.item.MekSwordModuleData;
import com.cosmicchew.terminalmod.item.MindChipData;
import com.cosmicchew.terminalmod.item.SecurityDroneData;
import com.cosmicchew.terminalmod.item.StructureBlueprintData;
import com.cosmicchew.terminalmod.item.SuitChargeModule;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TerminalMod.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STORED_ENERGY =
            DATA_COMPONENTS.registerComponentType("stored_energy", builder ->
                    builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> STORED_ENERGY_LONG =
            DATA_COMPONENTS.registerComponentType("stored_energy_long", builder ->
                    builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<FluidStack>> STORED_FLUID =
            DATA_COMPONENTS.registerComponentType("stored_fluid", builder ->
                    builder.persistent(FluidStack.CODEC)
                            .networkSynchronized(FluidStack.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CANISTER_DAMAGE =
            DATA_COMPONENTS.registerComponentType("canister_damage", builder ->
                    builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> DRILL_AOE_MODE =
            DATA_COMPONENTS.registerComponentType("drill_aoe_mode", builder ->
                    builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SuitChargeModule>> SUIT_CHARGE_MODULE =
            DATA_COMPONENTS.registerComponentType("suit_charge_module", builder ->
                    builder.persistent(SuitChargeModule.CODEC)
                            .networkSynchronized(SuitChargeModule.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MekSuitUpgradeData>> MEK_SUIT_UPGRADES =
            DATA_COMPONENTS.registerComponentType("mek_suit_upgrades", builder ->
                    builder.persistent(MekSuitUpgradeData.CODEC)
                            .networkSynchronized(MekSuitUpgradeData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MekSwordModuleData>> MEK_SWORD_MODULES =
            DATA_COMPONENTS.registerComponentType("mek_sword_modules", builder ->
                    builder.persistent(MekSwordModuleData.CODEC)
                            .networkSynchronized(MekSwordModuleData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ConstructorRobotData>> CONSTRUCTOR_ROBOT_DATA =
            DATA_COMPONENTS.registerComponentType("constructor_robot_data", builder ->
                    builder.persistent(ConstructorRobotData.CODEC)
                            .networkSynchronized(ConstructorRobotData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<StructureBlueprintData>> STRUCTURE_BLUEPRINT =
            DATA_COMPONENTS.registerComponentType("structure_blueprint", builder ->
                    builder.persistent(StructureBlueprintData.CODEC)
                            .networkSynchronized(StructureBlueprintData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> SCANNER_CORNER_1 =
            DATA_COMPONENTS.registerComponentType("scanner_corner_1", builder ->
                    builder.persistent(BlockPos.CODEC).networkSynchronized(BlockPos.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> SCANNER_CORNER_2 =
            DATA_COMPONENTS.registerComponentType("scanner_corner_2", builder ->
                    builder.persistent(BlockPos.CODEC).networkSynchronized(BlockPos.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SCANNER_MODE =
            DATA_COMPONENTS.registerComponentType("scanner_mode", builder ->
                    builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SCANNER_MATCHED_SPEC =
            DATA_COMPONENTS.registerComponentType("scanner_matched_spec", builder ->
                    builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CargoPodData>> CARGO_POD_DATA =
            DATA_COMPONENTS.registerComponentType("cargo_pod_data", builder ->
                    builder.persistent(CargoPodData.CODEC).networkSynchronized(CargoPodData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> LINKED_POS =
            DATA_COMPONENTS.registerComponentType("linked_pos", builder ->
                    builder.persistent(BlockPos.CODEC).networkSynchronized(BlockPos.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SecurityDroneData>> SECURITY_DRONE_DATA =
            DATA_COMPONENTS.registerComponentType("security_drone_data", builder ->
                    builder.persistent(SecurityDroneData.CODEC).networkSynchronized(SecurityDroneData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MekFollowerData>> MEK_FOLLOWER_DATA =
            DATA_COMPONENTS.registerComponentType("mek_follower_data", builder ->
                    builder.persistent(MekFollowerData.CODEC).networkSynchronized(MekFollowerData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MindChipData>> MIND_CHIP_DATA =
            DATA_COMPONENTS.registerComponentType("mind_chip_data", builder ->
                    builder.persistent(MindChipData.CODEC).networkSynchronized(MindChipData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> BOUND_ENTITY_TYPE =
            DATA_COMPONENTS.registerComponentType("bound_entity_type", builder ->
                    builder.persistent(Identifier.CODEC).networkSynchronized(Identifier.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.cosmicchew.terminalmod.item.BodycamLinkData>> BODYCAM_LINK_DATA =
            DATA_COMPONENTS.registerComponentType("bodycam_link_data", builder ->
                    builder.persistent(com.cosmicchew.terminalmod.item.BodycamLinkData.CODEC)
                            .networkSynchronized(com.cosmicchew.terminalmod.item.BodycamLinkData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.cosmicchew.terminalmod.item.SurveillanceSnapshotData>> SURVEILLANCE_SNAPSHOTS =
            DATA_COMPONENTS.registerComponentType("surveillance_snapshots", builder ->
                    builder.persistent(com.cosmicchew.terminalmod.item.SurveillanceSnapshotData.CODEC)
                            .networkSynchronized(com.cosmicchew.terminalmod.item.SurveillanceSnapshotData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> TACTICAL_TABLET_OWNER =
            DATA_COMPONENTS.registerComponentType("tactical_tablet_owner", builder ->
                    builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8)
            );
}
