package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.network.DeployedUnitCountSyncPayload;

/**
 * Client-only cache of the server-authoritative deployed/max counts for
 * AIO Mek Followers and AIO Security & Repair Drones.
 */
public final class DeployedUnitClientStore {
    private static volatile boolean synced = false;
    private static volatile int mekDeployed = 0;
    private static volatile int mekMax = 3;
    private static volatile int droneDeployed = 0;
    private static volatile int droneMax = 4;

    private DeployedUnitClientStore() {}

    public static void onSyncReceived(DeployedUnitCountSyncPayload payload) {
        mekDeployed = Math.max(0, payload.mekDeployed());
        mekMax = Math.max(1, payload.mekMax());
        droneDeployed = Math.max(0, payload.droneDeployed());
        droneMax = Math.max(1, payload.droneMax());
        synced = true;
    }

    public static void reset() {
        synced = false;
        mekDeployed = 0;
        mekMax = 3;
        droneDeployed = 0;
        droneMax = 4;
    }

    public static boolean isSynced() { return synced; }
    public static int getMekDeployed() { return mekDeployed; }
    public static int getMekMax() { return mekMax; }
    public static int getDroneDeployed() { return droneDeployed; }
    public static int getDroneMax() { return droneMax; }
}
