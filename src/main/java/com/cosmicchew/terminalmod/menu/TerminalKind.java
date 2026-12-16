package com.cosmicchew.terminalmod.menu;

/**
 * Strictly separates the three AIO Terminal UI and storage backends:
 * <ul>
 *     <li>{@link #BLOCK}: Placed {@code TerminalBlock} / {@code TerminalBlockEntity} network storage.</li>
 *     <li>{@link #HANDHELD}: Portable {@code TerminalItem} ItemStack storage &amp; Handheld Magnet Upgrade.</li>
 *     <li>{@link #MEK_SUIT}: Equipped {@code AioMekArmorItem} suit storage, Suit Magnet Upgrade &amp; SUIT MODS rail.</li>
 * </ul>
 */
public enum TerminalKind {
    BLOCK,
    HANDHELD,
    MEK_SUIT
}
