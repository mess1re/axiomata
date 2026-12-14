package me.mss1r.axiomata.ballistics;
import net.neoforged.bus.api.IEventBus;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.particles.SimpleParticleType;
import me.mss1r.axiomata.ballistics.particle.ParticleSet;
/** Loader-facing entry point retained for integrating mods. */
public final class BallisticsModule {
    public static final ParticleSet PARTICLES = BallisticsCommon.PARTICLES;
    public static final RegistrySupplier<SimpleParticleType> MUZZLE_CORE = BallisticsCommon.MUZZLE_CORE;
    private BallisticsModule() {}
    public static void initialize(IEventBus modBus, IEventBus gameBus) {
        BallisticsCommon.initialize();
        me.mss1r.axiomata.neoforge.AxiomataEvents.registerBallistics(modBus, gameBus);
        gameBus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, BallisticsModule::shieldBlock);
    }

    private static void shieldBlock(net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent event) {
        if (event.isCanceled() || !(event.getDamageSource() instanceof DirectImpactSource hit)) return;
        if (!event.getBlocked()) return;
        float wear = event.shieldDamage();
        event.setBlockedDamage(hit.blockedAmount(event.getEntity(), event.getBlockedDamage()));
        event.setShieldDamage(wear);
    }
}
