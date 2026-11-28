package me.mss1r.axiomata.ballistics;

import me.mss1r.axiomata.ballistics.profile.ImpactProfiles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;

/** Bounded, shared energy budget for nearby bodies, independent of projectile damage and ragdoll mods. */
public final class ProjectileImpulses {
    private record Candidate(LivingEntity target, Vec3 direction, double weight, double mass) {}
    private ProjectileImpulses() {}

    public static void surface(ServerLevel level, Vec3 at, Vec3 outward, ImpactSource source,
                               double lostEnergyJ, double lostMomentumNs) {
        var rules = ImpactProfiles.rules().impulse();
        double radius = rules.surfaceRadius(lostEnergyJ, lostMomentumNs);
        if (radius > 0) radial(level, at.add(outward.scale(.03)), outward, source,
                lostEnergyJ * rules.surfaceEnergyShare(), radius, ImpactReactions.Kind.SURFACE);
    }

    public static void blast(ServerLevel level, Vec3 at, ImpactSource source, double energyJ, double specifiedRadius) {
        var rules = ImpactProfiles.rules().impulse();
        double radius = Math.min(rules.maximumRadiusM(), Math.max(specifiedRadius, rules.radius(energyJ)));
        if (radius > 0) radial(level, at, Vec3.ZERO, source, energyJ * rules.blastEnergyShare(), radius, ImpactReactions.Kind.BLAST);
    }

    private static void radial(ServerLevel level, Vec3 at, Vec3 outward, ImpactSource source,
                                double energyJ, double radius, ImpactReactions.Kind kind) {
        if (!(energyJ > 0) || !Double.isFinite(energyJ + radius)) return;
        var candidates = new ArrayList<Candidate>();
        var rules = ImpactProfiles.rules();
        double totalWeight = 0;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius),
                t -> t.isAlive() && !t.isSpectator() && !(t instanceof StructuralImpactTarget)
                        && !(t instanceof Player p && p.isCreative()) && source.mayHit().test(t))) {
            double distance = Math.sqrt(target.getBoundingBox().distanceToSqr(at));
            if (distance >= radius) continue;
            Vec3 away = target.getBoundingBox().getCenter().subtract(at).normalize();
            // A surface impact releases towards its exposed face, including when that face is broken by the impact.
            if (outward.lengthSqr() > 0 && away.dot(outward) < 0) continue;
            double exposure = Explosion.getSeenPercent(at, target);
            double weight = Math.pow(1 - distance / radius, 2) * exposure;
            if (!(weight > 0)) continue;
            double mass = rules.bodyReferenceMassKg() * target.getBbWidth() * target.getBbWidth() * target.getBbHeight()
                    / rules.bodyReferenceBoxVolumeM3();
            candidates.add(new Candidate(target, away, weight, Math.max(1, mass)));
            totalWeight += weight;
        }
        for (Candidate candidate : candidates) {
            double resistance = Math.max(0, Math.min(1, candidate.target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)));
            double speed = rules.impulse().velocityChange(energyJ, candidate.weight, totalWeight, candidate.mass) * (1 - resistance);
            Vec3 direction = candidate.direction.add(0, .15, 0).normalize();
            ImpactReactions.apply(new ImpactReactions.Impact(level, candidate.target, at, direction.scale(speed), kind, source));
        }
    }
}
