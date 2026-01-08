package com.ldgd2.masterbridge.client.mixin;

import com.ldgd2.masterbridge.client.cinematic.ClientCinematicController;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to apply camera roll (Z-axis rotation) during cinematics.
 * This creates the "Dutch angle" effect.
 */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
    
    /**
     * Inject right after the camera transformation is set up
     * to add roll rotation.
     */
    @Inject(method = "renderWorld", at = @At(
        value = "INVOKE",
        target = "Lnet/minecraft/client/render/GameRenderer;tiltViewWhenHurt(Lnet/minecraft/client/util/math/MatrixStack;F)V",
        shift = At.Shift.AFTER
    ))
    private void applyRollRotation(net.minecraft.client.render.RenderTickCounter tickCounter, CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local MatrixStack matrices) {
        
        ClientCinematicController controller = ClientCinematicController.getInstance();
        
        if (!controller.hasActiveCinematic()) {
            return;
        }
        
        var cinematic = controller.getActiveCinematic();
        if (cinematic == null) {
            return;
        }
        
        var cameraState = cinematic.getCurrentCameraState();
        float roll = cameraState.roll();
        
        // Only apply roll if it's non-zero
        if (Math.abs(roll) > 0.01f) {
            // Apply roll rotation around Z-axis
            matrices.multiply(new Quaternionf().rotationZ((float) Math.toRadians(roll)));
        }
        }

    @Inject(method = "render", at = @At("RETURN"))
    private void renderCinematicShader(net.minecraft.client.render.RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        var controller = ClientCinematicController.getInstance();
        if (controller.hasActiveCinematic()) {
             com.ldgd2.masterbridge.client.rendering.ShaderRenderer.getInstance().render(tickCounter.getTickDelta(true));
        }
    }
}
