package me.mss1r.axiomata.ballistics;

import dev.architectury.event.events.common.TickEvent;
import me.mss1r.axiomata.ballistics.damage.StructuralDamageSystem;
import me.mss1r.axiomata.ballistics.particle.BallisticParticles;

public final class BallisticsCommon {
    private BallisticsCommon() {}

    public static void initialize() {
        me.mss1r.axiomata.ballistics.network.BlockCrackS2CPacket.register();
        me.mss1r.axiomata.ballistics.profile.ImpactProfiles.initialize();
        me.mss1r.axiomata.collision.StructureLoad.initialize();
        BallisticParticles.register();
        TickEvent.SERVER_POST.register(server -> {
            for (var level : server.getAllLevels()) {
                StructuralDamageSystem.tick(level);
                FragmentFlight.tick(level);
            }
            DistantFlight.tick(server);
        });
        dev.architectury.event.events.common.LifecycleEvent.SERVER_STOPPED.register(server -> FragmentFlight.clear());
    }
}
