package com.pitchatent.client;

import net.minecraft.client.Minecraft;

/**
 * Isolated client-only bridge invoked via DistExecutor from CampingManualItem
 * so server classloading never touches Minecraft or Screen classes.
 */
public final class ClientManualOpener {
    private ClientManualOpener() {
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new CampingManualScreen());
    }
}
