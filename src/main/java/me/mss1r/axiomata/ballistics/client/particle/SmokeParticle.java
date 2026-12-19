package me.mss1r.axiomata.ballistics.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

// Trails can spawn several of these per tick. One sprite is enough for each sample.
public final class SmokeParticle extends TextureSheetParticle {
    private final float spin;
    private final float opacity;

    private SmokeParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
                      SpriteSet sprites, boolean heavy) {
        super(level, x, y, z);
        pickSprite(sprites);
        xd = dx;
        yd = dy + (heavy ? .028 : .005);
        zd = dz;
        gravity = heavy ? -.025f : -.008f;
        friction = .94f;
        lifetime = heavy ? 42 + random.nextInt(23) : 11 + random.nextInt(8);
        quadSize = heavy ? .72f + random.nextFloat() * .52f : .16f + random.nextFloat() * .10f;
        opacity = heavy ? .76f : .56f;
        float shade = (heavy ? .56f : .75f) + random.nextFloat() * .18f;
        setColor(shade * .97f, shade * .98f, shade);
        roll = oRoll = random.nextFloat() * Mth.TWO_PI;
        spin = (random.nextFloat() - .5f) * .065f;
        alpha = opacity * .45f;
    }

    @Override
    public void tick() {
        super.tick();
        oRoll = roll;
        roll += spin;
        float t = Math.min(1, (float) age / lifetime);
        alpha = opacity * Math.min(1, .45f + t * 5) * (1 - t * t);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float t = (age + partialTick) / lifetime;
        return quadSize * (.28f + 1.24f * t / (.32f + t) + .42f * t);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public SmokeParticle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                        double dx, double dy, double dz) {
            return new SmokeParticle(level, x, y, z, dx, dy, dz, sprites, false);
        }
    }

    public record Burst(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public SmokeParticle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                            double count, double spread, double speed) {
            FlashEvents.BURST.invoker().onBurst(level, x, y, z);
            var engine = Minecraft.getInstance().particleEngine;
            var random = level.random;
            for (int i = 0; i < Mth.clamp((int) count, 1, 16); i++) {
                engine.add(new SmokeParticle(level,
                        x + random.nextGaussian() * spread, y + random.nextGaussian() * spread * .5,
                        z + random.nextGaussian() * spread, random.nextGaussian() * speed,
                        random.nextGaussian() * speed, random.nextGaussian() * speed, sprites, true));
            }
            return null;
        }
    }
}
