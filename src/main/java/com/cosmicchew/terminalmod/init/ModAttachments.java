package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.DeployedUnitTracker;
import com.cosmicchew.terminalmod.entity.MekSquadManager;
import com.cosmicchew.terminalmod.radiation.ChunkRadiationSavedData;
import com.cosmicchew.terminalmod.security.BodycamConsentSavedData;
import com.mojang.serialization.Codec;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class ModAttachments {
    private ModAttachments() {}

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, TerminalMod.MODID);

    public static final Supplier<AttachmentType<Integer>> RADIATION_DOSE = ATTACHMENTS.register(
            "radiation_dose",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("dose_msv")).build()
    );

    public static final Supplier<AttachmentType<ChunkRadiationSavedData>> CHUNK_RADIATION = ATTACHMENTS.register(
            "chunk_radiation",
            () -> AttachmentType.builder(ChunkRadiationSavedData::new)
                    .serialize(ChunkRadiationSavedData.CODEC.fieldOf("chunks"))
                    .build()
    );

    public static final Supplier<AttachmentType<MekSquadManager.SquadData>> MEK_SQUAD_DATA = ATTACHMENTS.register(
            "mek_squad_data",
            () -> AttachmentType.builder(() -> MekSquadManager.SquadData.DEFAULT)
                    .serialize(MekSquadManager.SquadData.CODEC.fieldOf("squad"))
                    .copyOnDeath()
                    .build()
    );

    public static final Supplier<AttachmentType<DeployedUnitTracker>> DEPLOYED_UNIT_TRACKER = ATTACHMENTS.register(
            "deployed_unit_tracker",
            () -> AttachmentType.builder(DeployedUnitTracker::new)
                    .serialize(DeployedUnitTracker.CODEC.fieldOf("tracker"))
                    .build()
    );

    public static final Supplier<AttachmentType<BodycamConsentSavedData>> BODYCAM_CONSENT = ATTACHMENTS.register(
            "bodycam_consent",
            () -> AttachmentType.builder(BodycamConsentSavedData::new)
                    .serialize(BodycamConsentSavedData.CODEC.fieldOf("consent"))
                    .build()
    );
}
