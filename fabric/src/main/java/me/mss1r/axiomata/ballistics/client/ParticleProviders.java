package me.mss1r.axiomata.ballistics.client;

import me.mss1r.axiomata.ballistics.particle.BallisticParticles;
import me.mss1r.axiomata.ballistics.client.particle.FragmentParticle;
import me.mss1r.axiomata.ballistics.client.particle.ImpactCloudParticle;
import me.mss1r.axiomata.ballistics.client.particle.ShotParticle;
import me.mss1r.axiomata.ballistics.client.particle.SmokeParticle;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;

/** Register client providers for a mod's particle IDs on Fabric. */
public final class ParticleProviders {
    private ParticleProviders() {}
    public static void register() {
        var registry = ParticleFactoryRegistry.getInstance();
        registry.register(BallisticParticles.SMOKE.get(), SmokeParticle.Provider::new);
        registry.register(BallisticParticles.SMOKE_BURST.get(), SmokeParticle.Burst::new);
        registry.register(BallisticParticles.FRAGMENT.get(), new FragmentParticle.Provider());
        registry.register(BallisticParticles.MUZZLE_PLUME.get(), sprites -> new ShotParticle.Provider(sprites, false));
        registry.register(BallisticParticles.VOLLEY_SMOKE.get(), sprites -> new ShotParticle.Provider(sprites, true));
        registry.register(BallisticParticles.IMPACT_DUST.get(), sprites -> new ImpactCloudParticle.Provider(sprites, false));
        registry.register(BallisticParticles.RICOCHET_DUST.get(), sprites -> new ImpactCloudParticle.Provider(sprites, true));
    }
}
