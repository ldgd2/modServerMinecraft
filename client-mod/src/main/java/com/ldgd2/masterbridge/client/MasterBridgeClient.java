package com.ldgd2.masterbridge.client;

import net.fabricmc.api.ClientModInitializer;
import com.ldgd2.masterbridge.client.network.NetworkRegistry;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import com.ldgd2.masterbridge.client.cinematic.ClientCinematicController;

/**
 * Main client mod entry point for MasterBridge Cinematic Client.
 * Handles initialization of cinematic system, network handlers, and shaders.
 */
public class MasterBridgeClient implements ClientModInitializer {
	public static final String MOD_ID = "masterbridge-client";
	public static final String MOD_VERSION = "1.0.0";
	public static final int PROTOCOL_VERSION = 1;
	
	@Override
	public void onInitializeClient() {
		System.out.println("[MasterBridge Client] Initializing v" + MOD_VERSION);
		
		// Initialize network packet handlers
		NetworkRegistry.registerPackets();
		
		// Initialize cinematic controller
		ClientCinematicController.init();
		
		// Register client tick event for interpolation
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
		    ClientCinematicController.getInstance().tick(client);
		});
		
		System.out.println("[MasterBridge Client] Initialization complete");
	}
}
