package com.cosmicchew.terminalmod.sync;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.TerminalMenu;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public class TerminalSyncTask {
    private static final Set<TerminalMenu> ACTIVE_MENUS = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final ScheduledExecutorService SCHEDULER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "aioterminalmod-MetadataSanityAuditThread");
        thread.setDaemon(true);
        return thread;
    });

    private static final AtomicLong AUDITS_PERFORMED = new AtomicLong(0);
    private static final AtomicLong DESYNCS_CORRECTED = new AtomicLong(0);
    private static volatile long lastAuditTimestamp = 0;

    public static void start() {
        SCHEDULER.scheduleWithFixedDelay(TerminalSyncTask::performAuditCycle, 500, 250, TimeUnit.MILLISECONDS);
        TerminalMod.LOGGER.info("[TerminalMod] Background metadata sanity and synchronization engine started.");
    }

    public static void shutdown() {
        SCHEDULER.shutdown();
    }

    public static void register(TerminalMenu menu) {
        ACTIVE_MENUS.add(menu);
    }

    public static void unregister(TerminalMenu menu) {
        ACTIVE_MENUS.remove(menu);
    }

    public static long getAuditsPerformed() {
        return AUDITS_PERFORMED.get();
    }

    public static long getDesyncsCorrected() {
        return DESYNCS_CORRECTED.get();
    }

    public static long getLastAuditTimestamp() {
        return lastAuditTimestamp;
    }

    private static void performAuditCycle() {
        try {
            lastAuditTimestamp = System.currentTimeMillis();
            AUDITS_PERFORMED.incrementAndGet();

            for (TerminalMenu menu : ACTIVE_MENUS) {
                if (menu == null || !menu.isMenuOpen()) {
                    ACTIVE_MENUS.remove(menu);
                    continue;
                }

                synchronized (menu.getSyncLock()) {
                    boolean modified = false;

                    // Audit active entries list
                    for (int i = menu.getActiveEntries().size() - 1; i >= 0; i--) {
                        TerminalMenu.StoredEntry entry = menu.getActiveEntries().get(i);
                        if (entry == null || entry.count <= 0 || (!entry.isFluid && entry.itemPrototype.isEmpty())) {
                            menu.getActiveEntries().remove(i);
                            modified = true;
                            DESYNCS_CORRECTED.incrementAndGet();
                        }
                    }

                    if (modified) {
                        menu.saveAllDrives();
                        menu.broadcastFullSync();
                    }
                }
            }
        } catch (Throwable t) {
            TerminalMod.LOGGER.error("[TerminalMod] Error during metadata sanity audit cycle", t);
        }
    }
}
