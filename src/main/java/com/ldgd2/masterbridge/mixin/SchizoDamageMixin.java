package com.ldgd2.masterbridge.mixin;

import com.ldgd2.masterbridge.troll.TrollManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class SchizoDamageMixin {

    @Inject(method = "damage", at = @At("HEAD"), cancellable = true)
    private void onDamage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        
        // Check 1: Is this entity a Schizo Mob taking damage?
        if (TrollManager.getInstance().isSchizoMob(self)) {
            // Cancel if attacker is NOT the target
            if (TrollManager.getInstance().shouldCancelDamage(self, source)) {
                cir.setReturnValue(false); 
                return;
            }
        }
        
        // Check 2: Is this entity a Player taking damage FROM a Schizo Mob?
        Entity attacker = source.getAttacker();
        if (attacker != null && TrollManager.getInstance().isSchizoMob(attacker)) {
            // If it's attacking the wrong person, cancel (Safety)
             if (TrollManager.getInstance().shouldCancelDamage(self, source)) {
                cir.setReturnValue(false);
                return;
            }
            // If it IS attacking the target (Correct Person), we want 0 damage but knockback.
            // LivingEntity.damage logic applies damage.
            // We can modify 'amount' here? No, primitive args are immutable in local scope effectively unless modified via specialized mixin.
            // We can just set amount to 0? 
            // In @At("HEAD") with args, we can modify args using @ModifyVariable, but that's complex.
            // Simpler: Let it run, but if we want 0 damage, can we rely on Invulnerability?
            // If we set Invulnerable, no knockback.
            
            // Hack: We can't easily change `amount` to 0 in a simple @Inject without `args` modification support (which varies).
            // Alternative: Return true (processed) but Manually apply knockback?
            
            // Let's rely on standard damage for now, user did say "si mata al jugador no pasa nada" or "no hace daño"?
            // "no hace daño y desaparece" -> "no hace daño" implies 0 damage.
            
            // To achieve 0 damage but knockback:
            // We could cancel here, and manually call `self.takeKnockback(...)`.
            
            /*
            double x = attacker.getX() - self.getX();
            double z = attacker.getZ() - self.getZ();
            self.takeKnockback(0.4F, x, z);
            cir.setReturnValue(true); // "Damage handled"
            */
            
            // However, to keep it simple and compile-safe:
            // Just let the damage happen (1-2 hearts) or
            // If user strictly requested "no damage", we might need the knockback hack.
            // User: "si te ataca no te hace daño... para el afectado si existe... si se puede atacar".
            // Conflicting: "no te hace daño" vs "se puede atacar". 
            // Interpret: Target CAN attack Mob. Mob CAN attack Target (Knockback/Interaction) but 0 DMG.
            
            // Implementation: Cancel real damage, fake the hit.
            // self.animateDamage(yaw?) -> Client side.
            // We'll just Return False (Cancel) for now to be safe. "No hace daño".
            // Ideally we apply knockback.
            
            cir.setReturnValue(false); // Cancel damage completely.
        }
    }
}
