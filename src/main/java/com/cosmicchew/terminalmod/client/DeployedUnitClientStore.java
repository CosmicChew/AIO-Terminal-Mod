package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.network.DeployedUnitCountSyncPayload;

/**
 * Client-only cache of the server-authoritative deployed/max counts for
 * AIO Mek Followers and AIO Security & Repair Drones.
 */
public final class DeployedUnitClientStore {
    private static volatile boolean synced = false;
    private static volatile int mekDeployed = 0;
    private static volatile int mekMax = 5;
    private static volatile int droneDeployed = 0;
    private static volatile int droneMax = 2;
    private static volatile int robotDeployed = 0;
    private static volatile int robotMax = 2;

    private DeployedUnitClientStore() {}

    public static void onSyncReceived(DeployedUnitCountSyncPayload payload) {
        mekDeployed = Math.max(0, payload.mekDeployed());
        mekMax = Math.max(0, payload.mekMax());
        droneDeployed = Math.max(0, payload.droneDeployed());
        droneMax = Math.max(0, payload.droneMax());
        robotDeployed = Math.max(0, payload.robotDeployed());
        robotMax = Math.max(0, payload.robotMax());
        synced = true;
    }

    public static void reset() {
        synced = false;
        mekDeployed = 0;
        mekMax = 5;
        droneDeployed = 0;
        droneMax = 2;
        robotDeployed = 0;
        robotMax = 2;
    }

    public static boolean isSynced() { return synced; }
    public static int getMekDeployed() { return mekDeployed; }
    public static int getMekMax() { return mekMax; }
    public static int getDroneDeployed() { return droneDeployed; }
    public static int getDroneMax() { return droneMax; }
    public static int getRobotDeployed() { return robotDeployed; }
    public static int getRobotMax() { return robotMax; }
}
