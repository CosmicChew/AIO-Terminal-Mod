package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.entity.AioDimensionalRiftEntity;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.entity.CargoPodEntity;
import com.cosmicchew.terminalmod.entity.HologramDecoyEntity;
import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import com.cosmicchew.terminalmod.entity.RazorSlashEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, TerminalMod.MODID);

    public static final ResourceKey<EntityType<?>> RAZOR_SLASH_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(TerminalMod.MODID, "razor_slash"));

    public static final DeferredHolder<EntityType<?>, EntityType<RazorSlashEntity>> RAZOR_SLASH =
            ENTITY_TYPES.register("razor_slash", () ->
                    EntityType.Builder.<RazorSlashEntity>of(RazorSlashEntity::new, MobCategory.MISC)
                            .sized(1.6F, 0.5F)
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .noLootTable()
                            .build(RAZOR_SLASH_KEY)
            );
    public static final ResourceKey<EntityType<?>> AIO_CONSTRUCTOR_ROBOT_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_constructor_robot"));

    public static final DeferredHolder<EntityType<?>, EntityType<AioConstructorRobotEntity>> AIO_CONSTRUCTOR_ROBOT =
            ENTITY_TYPES.register("aio_constructor_robot", () ->
                    EntityType.Builder.<AioConstructorRobotEntity>of(AioConstructorRobotEntity::new, MobCategory.MISC)
                            .sized(0.7F, 0.7F)
                            .clientTrackingRange(64)
                            .updateInterval(2)
                            .noLootTable()
                            .build(AIO_CONSTRUCTOR_ROBOT_KEY)
            );

    public static final ResourceKey<EntityType<?>> CARGO_POD_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(TerminalMod.MODID, "cargo_pod"));

    public static final DeferredHolder<EntityType<?>, EntityType<CargoPodEntity>> CARGO_POD =
            ENTITY_TYPES.register("cargo_pod", () ->
                    EntityType.Builder.<CargoPodEntity>of(CargoPodEntity::new, MobCategory.MISC)
                            .sized(0.75F, 0.75F)
                            .clientTrackingRange(128)
                            .updateInterval(1)
                            .noLootTable()
                            .build(CARGO_POD_KEY)
            );

    public static final ResourceKey<EntityType<?>> HOLOGRAM_DECOY_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(TerminalMod.MODID, "hologram_decoy"));

    public static final DeferredHolder<EntityType<?>, EntityType<HologramDecoyEntity>> HOLOGRAM_DECOY =
            ENTITY_TYPES.register("hologram_decoy", () ->
                    EntityType.Builder.<HologramDecoyEntity>of(HologramDecoyEntity::new, MobCategory.MISC)
                            .sized(0.6F, 1.8F)
                            .clientTrackingRange(48)
                            .updateInterval(2)
                            .noLootTable()
                            .build(HOLOGRAM_DECOY_KEY)
            );

    public static final ResourceKey<EntityType<?>> AIO_SECURITY_DRONE_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_security_drone"));

    public static final DeferredHolder<EntityType<?>, EntityType<AioSecurityDroneEntity>> AIO_SECURITY_DRONE =
            ENTITY_TYPES.register("aio_security_drone", () ->
                    EntityType.Builder.<AioSecurityDroneEntity>of(AioSecurityDroneEntity::new, MobCategory.MISC)
                            .sized(0.6F, 0.6F)
                            .clientTrackingRange(64)
                            .updateInterval(2)
                            .noLootTable()
                            .build(AIO_SECURITY_DRONE_KEY)
            );

    public static final ResourceKey<EntityType<?>> AIO_DIMENSIONAL_RIFT_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_dimensional_rift"));

    public static final DeferredHolder<EntityType<?>, EntityType<AioDimensionalRiftEntity>> AIO_DIMENSIONAL_RIFT =
            ENTITY_TYPES.register("aio_dimensional_rift", () ->
                    EntityType.Builder.<AioDimensionalRiftEntity>of(AioDimensionalRiftEntity::new, MobCategory.MISC)
                            .sized(1.6F, 2.8F)
                            .clientTrackingRange(64)
                            .updateInterval(2)
                            .noLootTable()
                            .build(AIO_DIMENSIONAL_RIFT_KEY)
            );

    public static final ResourceKey<EntityType<?>> MEK_FOLLOWER_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(TerminalMod.MODID, "mek_follower"));

    public static final DeferredHolder<EntityType<?>, EntityType<MekFollowerEntity>> MEK_FOLLOWER =
            ENTITY_TYPES.register("mek_follower", () ->
                    EntityType.Builder.<MekFollowerEntity>of(MekFollowerEntity::new, MobCategory.MISC)
                            .sized(0.6F, 1.9F)
                            .clientTrackingRange(64)
                            .updateInterval(2)
                            .noLootTable()
                            .build(MEK_FOLLOWER_KEY)
            );
}
