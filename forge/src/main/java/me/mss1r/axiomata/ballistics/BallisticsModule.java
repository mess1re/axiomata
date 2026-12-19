package me.mss1r.axiomata.ballistics;
import net.minecraftforge.eventbus.api.IEventBus;
/** Loader-facing entry point retained for integrating mods. */
public final class BallisticsModule {
    private BallisticsModule() {}
    public static void initialize(IEventBus modBus, IEventBus gameBus) {
        BallisticsCommon.initialize();
        me.mss1r.axiomata.forge.AxiomataEvents.registerBallistics(modBus, gameBus);
        gameBus.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, BallisticsModule::shieldBlock);
    }

    private static void shieldBlock(net.minecraftforge.event.entity.living.ShieldBlockEvent event) {
        if (event.isCanceled() || !(event.getDamageSource() instanceof DirectImpactSource hit)) return;
        event.setBlockedDamage(hit.blockedAmount(event.getEntity(), event.getBlockedDamage()));
    }
}
