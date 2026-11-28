package me.mss1r.axiomata.ballistics;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;

/** Direct contact damage for a non-living structure with its own damage zones. */
public interface ProjectileContactTarget {
    boolean hurtAtContact(DamageSource source, float amount, Vec3 contact);
}
