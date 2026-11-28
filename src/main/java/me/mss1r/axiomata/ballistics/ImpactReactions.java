package me.mss1r.axiomata.ballistics;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

/** Optional reactions to physical motion; handlers must not inflict additional damage. */
public final class ImpactReactions {
    public enum Kind { DIRECT, FRAGMENT, SURFACE, BLAST }
    public enum Result { PASS, POSE, MOTION }
    public record Impact(ServerLevel level, LivingEntity target, Vec3 position, Vec3 velocityChangeMps,
                         Kind kind, ImpactSource source) {}
    @FunctionalInterface public interface Handler {
        /** POSE keeps normal entity motion; MOTION replaces it, for example with a simulated ragdoll body. */
        Result react(Impact impact);
    }
    private static final Map<ResourceLocation, Handler> HANDLERS = new LinkedHashMap<>();
    private static volatile List<Handler> handlers = List.of();
    private ImpactReactions() {}

    public static synchronized void register(ResourceLocation id, Handler handler) {
        if (HANDLERS.putIfAbsent(java.util.Objects.requireNonNull(id), java.util.Objects.requireNonNull(handler)) != null)
            throw new IllegalArgumentException("Duplicate impact reaction " + id);
        handlers = List.copyOf(HANDLERS.values());
    }

    /** Velocity changes are metres/second; Minecraft motion is blocks/tick. No hurt or explosion event is fabricated. */
    public static void apply(Impact impact) {
        LivingEntity target = impact.target;
        Vec3 change = impact.velocityChangeMps;
        if (!target.isAlive() || target.isSpectator()
                || target instanceof net.minecraft.world.entity.player.Player p && p.isCreative()
                || !Double.isFinite(change.lengthSqr()) || change.lengthSqr() < 1e-12) return;
        boolean owned = false;
        if (!(target instanceof StructuralImpactTarget)
                && change.length() >= me.mss1r.axiomata.ballistics.profile.ImpactProfiles.rules().impulse().reactionThresholdMps()) {
            for (Handler handler : handlers) {
                Result result = handler.react(impact);
                if (result != Result.PASS) { owned = result == Result.MOTION; break; }
            }
        }
        if (!owned) {
            target.setDeltaMovement(target.getDeltaMovement().add(change.scale(1.0 / 20)));
            target.hurtMarked = true;
            target.hasImpulse = true;
        }
    }
}
