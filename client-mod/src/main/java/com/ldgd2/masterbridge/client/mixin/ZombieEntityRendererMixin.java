package com.ldgd2.masterbridge.client.mixin;

import com.ldgd2.masterbridge.client.skins.ClientSkinManager;
import net.minecraft.client.render.entity.ZombieEntityRenderer;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ZombieEntityRenderer.class)
public class ZombieEntityRendererMixin {

    @Inject(method = "getTexture", at = @At("HEAD"), cancellable = true)
    private void getCustomTexture(ZombieEntity zombieEntity, CallbackInfoReturnable<Identifier> cir) {
        Identifier customSkin = ClientSkinManager.getInstance().getSkin(zombieEntity.getUuid());
        if (customSkin != null) {
            cir.setReturnValue(customSkin);
        }
    }
}
