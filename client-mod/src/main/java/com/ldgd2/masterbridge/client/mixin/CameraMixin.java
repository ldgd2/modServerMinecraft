package com.ldgd2.masterbridge.client.mixin;

import com.ldgd2.masterbridge.client.cinematic.ActiveClientCinematic;
import com.ldgd2.masterbridge.client.cinematic.ClientCinematicController;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to override camera position and rotation during cinematics.
 * This is the core of the cinematic system - it hijacks the vanilla camera.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    
    @Shadow protected abstract void setPos(double x, double y, double z);

    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Shadow public abstract float getYaw();

    @Shadow public abstract float getPitch();

    @Unique
    private float masterbridge$originalYaw;
    
    @Unique
    private float masterbridge$originalPitch;
    
    @Unique
    private float masterbridge$originalRoll = 0f;
    
    /**
     * Inject at the end of camera update to override position and rotation
     * if a cinematic is active.
     */
    @Inject(method = "update", at = @At("TAIL"))
    private void onCameraUpdate(BlockView area, Entity focusedEntity, boolean thirdPerson, 
                               boolean inverseView, float tickDelta, CallbackInfo ci) {
        
        ClientCinematicController controller = ClientCinematicController.getInstance();
        
        if (!controller.hasActiveCinematic()) {
            return; // No active cinematic, don't touch camera
        }
        
        ActiveClientCinematic cinematic = controller.getActiveCinematic();
        if (cinematic == null) {
            return;
        }
        
        // Get interpolated camera state for current tick
        var cameraState = cinematic.getCurrentCameraState(tickDelta);
        
        // Override position
        this.setPos(cameraState.x(), cameraState.y(), cameraState.z());
        
        // Store original rotation for restoration
        masterbridge$originalYaw = this.getYaw();
        masterbridge$originalPitch = this.getPitch();
        
        // Override rotation
        this.setRotation(cameraState.yaw(), cameraState.pitch());
        
        // Store roll for GameRendererMixin to use
        masterbridge$originalRoll = cameraState.roll();
    }
    
    /**
     * Getter for roll value (used by GameRendererMixin)
     */
    @Unique
    public float masterbridge$getRoll() {
        return masterbridge$originalRoll;
    }
}
