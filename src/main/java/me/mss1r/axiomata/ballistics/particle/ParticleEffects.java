package me.mss1r.axiomata.ballistics.particle;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class ParticleEffects {
    private ParticleEffects() {}

    public static void muzzleBlast(ServerLevel level, Vec3 origin, Vec3 direction, double scale, double range) {
        sendVelocity(level, BallisticParticles.MUZZLE_PLUME.get(), origin, direction.normalize().scale(scale), range);
    }

    public static void rocketLaunch(ServerLevel level, Vec3 origin, Vec3 direction) {
        sendVelocity(level, BallisticParticles.VOLLEY_SMOKE.get(), origin, direction.normalize(), 96);
    }

    public static void impactDust(ServerLevel level, Vec3 point, Vec3 axis, BlockState state, float size, boolean bounce) {
        if (state.isAir() || state.liquid() || size <= 0) return;
        var type = bounce ? BallisticParticles.RICOCHET_DUST : BallisticParticles.IMPACT_DUST;
        double range = bounce || size < .7f ? 72 : size > 1.7f ? 240 : 160;
        Vec3 normal = axis.lengthSqr() > 1e-8 ? axis.normalize() : new Vec3(0, 1, 0);
        // Sampling light on the face can put the cloud inside the struck block.
        sendVelocity(level, new BlockParticleOption(type.get(), state), point.add(normal.scale(.045)),
                normal.scale(size), range);
    }

    public static void rocketExplosion(ServerLevel level, Vec3 center) {
        burst(level, center, ParticleTypes.FLAME, 9, .18, .07, 150);
        burst(level, center, ParticleTypes.SMALL_FLAME, 7, .23, .12, 150);
        smokeBurst(level, center, 4, .2, .034, 150);
    }

    public static void potShatter(ServerLevel level, Vec3 center, BlockState pot) {
        burst(level, center, new BlockParticleOption(ParticleTypes.BLOCK, pot), 40, .25, .2, 220);
    }

    public static void incendiaryImpact(ServerLevel level, Vec3 center, int fireRadius) {
        double size = Math.min(1.6, Math.max(.8, fireRadius / 5.0));
        Vec3 above = center.add(0, .18, 0);
        burst(level, above, ParticleTypes.FLAME, 32, .75 * size, .11, 220);
        burst(level, above, ParticleTypes.SMALL_FLAME, 16, .45 * size, .18, 220);
        smokeBurst(level, above, 7, .55 * size, .038, 220);
    }

    // Send one origin for the flash. The client scatters the smoke around it.
    private static void smokeBurst(ServerLevel level, Vec3 at, int count, double spread, double speed, double range) {
        sendVelocity(level, BallisticParticles.SMOKE_BURST.get(), at, new Vec3(count, spread, speed), range);
    }

    private static void burst(ServerLevel level, Vec3 at, ParticleOptions type, int count,
                              double spread, double speed, double range) {
        sendLongRange(level, type, at, count, new Vec3(spread, spread * .5, spread), speed, range);
    }

    private static <T extends ParticleOptions> void sendVelocity(ServerLevel level, T particle,
                                                                  Vec3 position, Vec3 velocity, double range) {
        sendLongRange(level, particle, position, 0, velocity, 1.0D, range);
    }

    private static <T extends ParticleOptions> void sendLongRange(ServerLevel level, T particle,
                                                                   Vec3 position, int count, Vec3 spread,
                                                                   double speed, double range) {
        double rangeSqr = range * range;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(position.x, position.y, position.z) <= rangeSqr) {
                level.sendParticles(player, particle, true,
                        position.x, position.y, position.z,
                        count, spread.x, spread.y, spread.z, speed);
            }
        }
    }
}
