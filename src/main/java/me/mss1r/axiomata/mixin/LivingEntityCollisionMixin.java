package me.mss1r.axiomata.mixin;

import me.mss1r.axiomata.collision.system.StructureClimbingSystem;
import me.mss1r.axiomata.collision.system.StructureMotionSystem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityCollisionMixin {
    @Shadow
    protected boolean jumping;

    @Unique
    private Vec3 axiomata$takeoffDrift = Vec3.ZERO;

    @Inject(method = "jumpFromGround", at = @At("TAIL"))
    private void axiomata$inheritDeckMotion(CallbackInfo callbackInfo) {
        LivingEntity entity = (LivingEntity) (Object) this;
        axiomata$takeoffDrift = entity.getDeltaMovement().y > 0
                ? StructureMotionSystem.takeoffMotion(entity) : Vec3.ZERO;
    }

    @Inject(method = "travel", at = @At("HEAD"))
    private void axiomata$moveWithTakeoffMomentum(Vec3 input, CallbackInfo callbackInfo) {
        if (axiomata$takeoffDrift.lengthSqr() == 0) return;
        LivingEntity entity = (LivingEntity) (Object) this;
        if ((entity.onGround() && entity.getDeltaMovement().y <= 0) || entity.isPassenger()
                || entity.isInWater() || entity.isInLava() || entity.onClimbable()
                || entity instanceof Player player && player.getAbilities().flying) {
            axiomata$takeoffDrift = Vec3.ZERO;
            return;
        }
        // Vanilla friction acts on walking input. Keep the deck's takeoff speed independent
        // so a vertical jump returns to the same spot on a deck sailing at constant speed.
        Vec3 drift = axiomata$takeoffDrift;
        Vec3 allowed = StructureMotionSystem.allowedTakeoffDrift(entity, drift);
        entity.setPos(entity.getX() + allowed.x, entity.getY() + allowed.y, entity.getZ() + allowed.z);
        axiomata$takeoffDrift = new Vec3(Math.abs(drift.x - allowed.x) < 1.0E-7 ? drift.x : 0, 0,
                Math.abs(drift.z - allowed.z) < 1.0E-7 ? drift.z : 0);
    }

    @Inject(method = "handleOnClimbable", at = @At("HEAD"), cancellable = true)
    private void axiomata$climbStructures(Vec3 movement, CallbackInfoReturnable<Vec3> callbackInfo) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (!StructureClimbingSystem.isOnClimbable(entity)) {
            return;
        }

        Vec3 adjusted = entity instanceof Player player
                ? StructureClimbingSystem.applyPlayerClimbableVelocity(player, movement, jumping)
                : StructureClimbingSystem.applyClimbableVelocity(entity, movement);
        callbackInfo.setReturnValue(adjusted);
    }
}
