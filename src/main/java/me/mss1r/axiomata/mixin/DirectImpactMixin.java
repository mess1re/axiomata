package me.mss1r.axiomata.mixin;

import me.mss1r.axiomata.ballistics.DirectImpactSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class DirectImpactMixin {
    @Inject(method = "getDamageAfterArmorAbsorb", at = @At("HEAD"))
    private void axiomata$beforeArmor(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
        if (source instanceof DirectImpactSource hit) hit.beforeArmor((LivingEntity) (Object) this, amount);
    }

    // At this point wear has already been charged. Enchantments and absorption still run afterwards.
    @Inject(method = "getDamageAfterArmorAbsorb", at = @At("RETURN"), cancellable = true)
    private void axiomata$armor(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
        if (source instanceof DirectImpactSource hit) {
            cir.setReturnValue(hit.afterArmor((LivingEntity) (Object) this, cir.getReturnValue()));
        }
    }
}
