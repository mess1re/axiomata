package me.mss1r.axiomata.ballistics;

import me.mss1r.axiomata.ballistics.impact.LayeredImpact;
import me.mss1r.axiomata.ballistics.impact.DirectDamage;
import me.mss1r.axiomata.ballistics.profile.ProjectilePhysicsProfile;
import me.mss1r.axiomata.ballistics.impact.ShieldContact;
import me.mss1r.axiomata.ballistics.profile.ArmorImpactProfile;
import me.mss1r.axiomata.ballistics.profile.ImpactMaterialProfile;
import me.mss1r.axiomata.ballistics.profile.ImpactProfiles;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

// One source per hurt call. A nested hit from another mod must not inherit this shield contact.
public final class DirectImpactSource extends DamageSource {
    private static final ArmorImpactProfile DEFAULT_SHIELD =
            new ArmorImpactProfile(ImpactMaterialProfile.WOOD, .5, .04);
    private final LivingEntity target;
    private final LayeredImpact.Shot shot;
    private final Vec3 velocity;
    private final double piercing;
    private final boolean disablesShield;
    private ItemStack shield = ItemStack.EMPTY;
    private ShieldContact contact;
    private ImpactMaterialProfile shieldMaterial;
    private float armorDamageScale = 1;

    ImpactMaterialProfile shieldMaterial() { return shieldMaterial; }

    void armorDamageScale(float scale) { armorDamageScale = scale; }
    private float beforeArmor;

    DirectImpactSource(DamageSource original, LivingEntity target, LayeredImpact.Shot shot,
                       Vec3 velocity, ProjectilePhysicsProfile.DirectHit direct) {
        super(original.typeHolder(), original.getDirectEntity(), original.getEntity());
        this.target = target;
        this.shot = shot;
        this.velocity = velocity;
        piercing = target instanceof StructuralImpactTarget ? 0 : direct.armorPiercing();
        disablesShield = direct.disablesShield();
    }

    public void beforeArmor(LivingEntity victim, float amount) {
        if (victim == target) beforeArmor = amount;
    }

    public float afterArmor(LivingEntity victim, float remaining) {
        if (victim != target) return remaining;
        return DirectDamage.afterArmor(beforeArmor, remaining, piercing) * (contact == null ? armorDamageScale : 1);
    }

    public float remainingDamage(float incoming) {
        return contact == null ? incoming : incoming * (float) (1 - contact.absorbed());
    }

    // Only called after vanilla or the loader accepted a block. Keep partial blocks from other mods.
    public float blockedAmount(LivingEntity victim, float blocked) {
        if (victim != target || blocked <= 0 || !target.isBlocking() || velocity.lengthSqr() == 0) return blocked;
        if (contact == null) {
            shield = target.getUseItem();
            var id = BuiltInRegistries.ITEM.getKey(shield.getItem());
            var profile = ImpactProfiles.ARMOR.snapshot().getOrDefault(id, DEFAULT_SHIELD);
            Vec3 direction = velocity.normalize();
            shieldMaterial = profile.material();
            contact = ShieldContact.resolve(shot, velocity.length(), target.getDeltaMovement().dot(direction) * 20,
                    profile.facing(Math.abs(direction.dot(target.getViewVector(1)))));
        }
        return blocked * (float) contact.absorbed();
    }

    ShieldContact contact() { return contact; }

    void finishBlock() {
        if (contact == null || !disablesShield || shield.isEmpty() || target.getUseItem() != shield) return;
        if (target instanceof Player player) player.getCooldowns().addCooldown(shield.getItem(), 100);
        target.stopUsingItem();
        target.level().broadcastEntityEvent(target, (byte) 30);
    }
}
