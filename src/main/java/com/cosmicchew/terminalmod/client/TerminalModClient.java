package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * Client-only mod entrypoint for registering NeoForge's built-in {@link ConfigurationScreen}.
 * Isolated to {@link Dist#CLIENT} so dedicated servers never load client screen classes.
 */
@Mod(value = TerminalMod.MODID, dist = Dist.CLIENT)
public class TerminalModClient {
    public TerminalModClient(ModContainer modContainer) {
        modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
