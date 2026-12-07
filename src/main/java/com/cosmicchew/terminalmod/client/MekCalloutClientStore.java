package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.config.ClientConfig;
import com.cosmicchew.terminalmod.network.MekCalloutPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

/**
 * Client-side session log (last 50 entries) and HUD banner queue for {@link MekCalloutPayload}.
 */
public final class MekCalloutClientStore {
    public record HudBanner(MekCalloutPayload payload, long receivedMs, long expireMs) {}

    private static final int MAX_LOG_ENTRIES = 50;
    private static final Deque<MekCalloutPayload> LOG = new ArrayDeque<>(MAX_LOG_ENTRIES);
    private static final List<HudBanner> HUD_BANNERS = new ArrayList<>();
    private static int lastCalloutEntityId = -1;

    private MekCalloutClientStore() {}

    public static void onCalloutReceived(MekCalloutPayload payload) {
        while (LOG.size() >= MAX_LOG_ENTRIES) {
            LOG.removeLast();
        }
        LOG.addFirst(payload);
        lastCalloutEntityId = payload.followerEntityId();

        Minecraft mc = Minecraft.getInstance();
        MekCalloutPayload.Severity sev = payload.severity();
        ClientConfig.CalloutVerbosity verb = ClientConfig.getMekHudCalloutVerbosity();
        boolean showHud = switch (verb) {
            case OFF -> false;
            case CRITICAL_ONLY -> sev == MekCalloutPayload.Severity.CRITICAL;
            case WARNINGS_AND_CRITICAL -> sev != MekCalloutPayload.Severity.ROUTINE;
            case ALL_TACTICAL -> true;
        };

        if (showHud) {
            long now = System.currentTimeMillis();
            long durMs = ClientConfig.getMekHudCalloutDurationSeconds() * 1000L;
            HUD_BANNERS.add(0, new HudBanner(payload, now, now + durMs));
            while (HUD_BANNERS.size() > 4) {
                HUD_BANNERS.remove(HUD_BANNERS.size() - 1);
            }
        }

        if (ClientConfig.isMekCalloutSoundEffects() && mc.getSoundManager() != null && showHud) {
            var sound = sev == MekCalloutPayload.Severity.CRITICAL
                    ? SoundEvents.NOTE_BLOCK_PLING.value()
                    : SoundEvents.EXPERIENCE_ORB_PICKUP;
            float pitch = sev == MekCalloutPayload.Severity.CRITICAL ? 0.65F : 1.35F;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, 0.35F));
        }

        if (ClientConfig.isMekMirrorCalloutsToChat() && mc.player != null) {
            ChatFormatting fmt = switch (sev) {
                case CRITICAL -> ChatFormatting.RED;
                case WARNING -> ChatFormatting.YELLOW;
                default -> ChatFormatting.AQUA;
            };
            mc.player.sendSystemMessage(
                    Component.literal("[" + payload.followerName() + "] " + payload.message()).withStyle(fmt)
            );
        }
    }

    public static List<MekCalloutPayload> getLogEntries() {
        return new ArrayList<>(LOG);
    }

    public static List<HudBanner> getActiveHudBanners() {
        long now = System.currentTimeMillis();
        Iterator<HudBanner> it = HUD_BANNERS.iterator();
        while (it.hasNext()) {
            if (now >= it.next().expireMs()) it.remove();
        }
        return HUD_BANNERS;
    }

    public static int getLastCalloutEntityId() {
        return lastCalloutEntityId;
    }

    public static void clear() {
        LOG.clear();
        HUD_BANNERS.clear();
        lastCalloutEntityId = -1;
    }
}
