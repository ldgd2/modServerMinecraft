package com.ldgd2.masterbridge.client.cinematic;

import com.ldgd2.masterbridge.client.cinematic.data.CinematicPath;
import com.ldgd2.masterbridge.client.cinematic.data.Keyframe;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;

/**
 * Main client-side cinematic controller.
 * Manages active cinematics and coordinates camera, shaders, and effects.
 */
public class ClientCinematicController {
    private static ClientCinematicController INSTANCE;
    
    private ActiveClientCinematic activeCinematic;
    private final CinematicCamera camera;
    private boolean inCinematic;
    
    private ClientCinematicController() {
        this.camera = new CinematicCamera();
        this.inCinematic = false;
    }
    
    /**
     * Initializes the controller
     */
    public static void init() {
        INSTANCE = new ClientCinematicController();
        System.out.println("[MasterBridge Client] Cinematic Controller initialized");
    }
    
    /**
     * Gets the singleton instance
     */
    public static ClientCinematicController getInstance() {
        return INSTANCE;
    }
    
    /**
     * Starts a cinematic from a received path
     */
    public void startCinematic(CinematicPath path) {
        if (activeCinematic != null) {
            stopCinematic();
        }
        
        activeCinematic = new ActiveClientCinematic(path, System.currentTimeMillis());
        inCinematic = true;
        
        System.out.println("[MasterBridge Client] Started cinematic: " + path.name() + 
                         " (" + path.getTotalDurationSeconds() + "s)");
    }
    
    /**
     * Stops the active cinematic
     */
    public void stopCinematic() {
        if (activeCinematic != null) {
            System.out.println("[MasterBridge Client] Stopping cinematic");
            
            // Restore camera control
            camera.restoreControl();
            
            // Clear shader if any
            com.ldgd2.masterbridge.client.rendering.ShaderRenderer.getInstance().removeShader();
            
            activeCinematic = null;
            inCinematic = false;
        }
    }
    
    /**
     * Called every client tick to update cinematic
     */
    public void tick(MinecraftClient client) {
        if (!inCinematic || activeCinematic == null) {
            return;
        }
        
        // Check if cinematic is complete
        if (activeCinematic.isComplete()) {
            stopCinematic();
            return;
        }
        
        // Update camera state
        var cameraState = activeCinematic.getCurrentCameraState();
        camera.applyCameraState(cameraState);
        
        // Update shader if changed
        var currentShader = activeCinematic.getCurrentShader();
        if (currentShader != null) {
            com.ldgd2.masterbridge.client.rendering.ShaderRenderer.getInstance().applyShader(currentShader);
        }
    }
    
    /**
     * Gets the active cinematic camera
     */
    public CinematicCamera getCamera() {
        return camera;
    }
    
    /**
     * Checks if currently in cinematic mode
     */
    public boolean isInCinematic() {
        return inCinematic;
    }

    /**
     * Checks if there is an active cinematic playing
     */
    public boolean hasActiveCinematic() {
        return inCinematic && activeCinematic != null;
    }

    /**
     * Gets the currently active cinematic
     */
    public ActiveClientCinematic getActiveCinematic() {
        return activeCinematic;
    }
}
