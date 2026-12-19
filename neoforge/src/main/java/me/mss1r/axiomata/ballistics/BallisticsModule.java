package me.mss1r.axiomata.ballistics;
import net.neoforged.bus.api.IEventBus;
/** Loader-facing entry point retained for integrating mods. */
public final class BallisticsModule {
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
