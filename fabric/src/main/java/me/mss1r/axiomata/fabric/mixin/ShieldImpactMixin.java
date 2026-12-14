package me.mss1r.axiomata.fabric.mixin;

import me.mss1r.axiomata.ballistics.DirectImpactSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
abstract class ShieldImpactMixin {
    @Shadow protected abstract void hurtCurrentlyUsedShield(float damage);

    // A partial block skips vanilla's all-or-nothing branch. Wear still uses the original amount.
    @ModifyVariable(method = "hurt", argsOnly = true, ordinal = 0, at = @At(value = "FIELD",
            target = "Lnet/minecraft/tags/DamageTypeTags;IS_FREEZING:Lnet/minecraft/tags/TagKey;"))
    private float axiomata$remaining(float damage, DamageSource source, float amount) {
        return source instanceof DirectImpactSource hit ? hit.remainingDamage(damage) : damage;
    }

    @Redirect(method = "hurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;isDamageSourceBlocked(Lnet/minecraft/world/damagesource/DamageSource;)Z"))
    private boolean axiomata$shield(LivingEntity victim, DamageSource source, DamageSource incoming, float amount) {
        if (!victim.isDamageSourceBlocked(source)) return false;
        if (!(source instanceof DirectImpactSource hit)) return true;
        if (hit.blockedAmount(victim, amount) >= amount) return true;
        hurtCurrentlyUsedShield(amount);
        return false;
    }
}
