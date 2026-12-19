package me.mss1r.axiomata.ballistics.client;

import me.mss1r.axiomata.ballistics.particle.BallisticParticles;
import me.mss1r.axiomata.ballistics.client.particle.FragmentParticle;
import me.mss1r.axiomata.ballistics.client.particle.ImpactCloudParticle;
import me.mss1r.axiomata.ballistics.client.particle.ShotParticle;
import me.mss1r.axiomata.ballistics.client.particle.SmokeParticle;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

public final class ParticleProviders {
    private ParticleProviders() {}

    public static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(BallisticParticles.SMOKE.get(),
                SmokeParticle.Provider::new);
        event.registerSpriteSet(BallisticParticles.SMOKE_BURST.get(),
                SmokeParticle.Burst::new);
        event.registerSpecial(BallisticParticles.FRAGMENT.get(), new FragmentParticle.Provider());
        event.registerSpriteSet(BallisticParticles.MUZZLE_PLUME.get(), sprites -> new ShotParticle.Provider(sprites, false));
        event.registerSpriteSet(BallisticParticles.VOLLEY_SMOKE.get(), sprites -> new ShotParticle.Provider(sprites, true));
        event.registerSpriteSet(BallisticParticles.IMPACT_DUST.get(), sprites -> new ImpactCloudParticle.Provider(sprites, false));
        event.registerSpriteSet(BallisticParticles.RICOCHET_DUST.get(), sprites -> new ImpactCloudParticle.Provider(sprites, true));
    }
}
