package me.mss1r.axiomata.ballistics.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

public final class ShotParticle extends SpriteCloudParticle {
    private final ShotCloud cloud;
    private final SpriteSet sprites;

    private ShotParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, ShotCloud cloud, float scale) {
        super(level, x, y, z);
        this.cloud = cloud;
        this.sprites = sprites;
        lifetime = cloud.lifetime;
        double radius = 11 * scale;
        setBoundingBox(new AABB(x - radius, y - radius, z - radius, x + radius, y + radius, z + radius));
    }

    @Override
    protected void setLocationFromBoundingbox() {
        // Vanilla anchors particles at the bottom. Our bounds cover smoke below the origin too.
        super.setLocationFromBoundingbox();
        var box = getBoundingBox();
        y = (box.minY + box.maxY) * .5;
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        faceCamera(camera);
        var eye = camera.getPosition();
        float dx = (float) (Mth.lerp(partialTick, xo, x) - eye.x);
        float dy = (float) (Mth.lerp(partialTick, yo, y) - eye.y);
        float dz = (float) (Mth.lerp(partialTick, zo, z) - eye.z);
        cloud.sample(age + partialTick, forward);
        int light = getLightColor(partialTick);
        for (var p : cloud.parts) {
            if (p.alpha < .08f) continue;
            center.set(dx, dy, dz).add(p.position);
            float near = Mth.clamp((center.dot(forward) - .08f) / (.15f + p.radius * .48f), 0, 1);
            if (near <= 0) continue;
            boolean spark = p.texture == ShotCloud.SPARK;
            float angle = spark ? (float) Math.atan2(p.motion.dot(up), p.motion.dot(right)) : p.rotation;
            quad(buffer, sprites.get(p.texture, cloud.lastSprite()), angle, p.radius, spark ? p.radius * .24f : p.radius,
                    p.r, p.g, p.b, near * p.alpha, p.glow ? LightTexture.FULL_BRIGHT : light);
        }
    }

    private boolean append(ShotCloud shot, double x, double y, double z, boolean volley) {
        double dx = x - this.x, dy = y - this.y, dz = z - this.z;
        double distanceSqr = dx * dx + dy * dy + dz * dz;
        if (distanceSqr >= (volley ? 9 : 144)) return false;
        var offset = new Vector3f((float) dx, (float) dy, (float) dz);
        if (volley) {
            cloud.appendVolley(shot, offset, age);
        } else {
            if (!cloud.appendGun(shot, offset, age)) return false;
            // Keep the bounds centred on the first gun, which also anchors the offsets.
            double radius = Math.max(getBoundingBox().getXsize() / 2, Math.sqrt(distanceSqr) + 22);
            setBoundingBox(new AABB(this.x - radius, this.y - radius, this.z - radius,
                    this.x + radius, this.y + radius, this.z + radius));
        }
        lifetime = Math.max(lifetime, age + shot.lifetime);
        return true;
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        // The particle engine can evict a cloud without ticking it to the end of its life.
        private final List<WeakReference<ShotParticle>> groups = new ArrayList<>();
        private final boolean volley;

        public Provider(SpriteSet sprites, boolean volley) {
            this.volley = volley;
            this.sprites = sprites;
        }

        @Override
        public ShotParticle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                           double dx, double dy, double dz) {
            var axis = new Vector3f((float) dx, (float) dy, (float) dz);
            float length = axis.length();
            if (!Float.isFinite(length) || length < .001f) return null;
            var client = Minecraft.getInstance();
            int quality = qualityAt(client, x, y, z);
            float scale = Math.min(2, length);
            axis.div(length);
            FlashEvents.SHOT.invoker().onShot(level, x, y, z, axis.x, axis.y, axis.z, scale, volley);
            var cloud = new ShotCloud(axis, scale, level.random.nextLong(), quality, volley);
            if (volley) {
                return group(level, x, y, z, cloud, scale);
            }
            if (scale >= .5f) {
                // Spawn these once, even if the particle is drawn in several render passes.
                int count = 4 + 8 * quality;
                for (int i = 0; i < count; i++) {
                    double d = (i + level.random.nextDouble()) / count;
                    double along = scale * (.08 + d * 1.35);
                    double spread = scale * (.04 + d * .16);
                    var flame = client.particleEngine.createParticle(
                            i % 3 == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME,
                            x + axis.x * along + level.random.nextGaussian() * spread,
                            y + axis.y * along + level.random.nextGaussian() * spread,
                            z + axis.z * along + level.random.nextGaussian() * spread,
                            axis.x * .16, axis.y * .16, axis.z * .16);
                    if (flame != null) {
                        flame.setLifetime(3 + level.random.nextInt(3));
                        flame.scale(.95f * scale);
                    }
                }
                return group(level, x, y, z, cloud, scale);
            }
            return new ShotParticle(level, x, y, z, sprites, cloud, scale);
        }

        private ShotParticle group(ClientLevel level, double x, double y, double z, ShotCloud cloud, float scale) {
            for (int i = groups.size() - 1; i >= 0; i--) {
                ShotParticle existing = groups.get(i).get();
                if (existing == null || !existing.isAlive() || existing.level != level) {
                    groups.remove(i);
                } else if (existing.append(cloud, x, y, z, volley)) {
                    return null;
                }
            }
            var particle = new ShotParticle(level, x, y, z, sprites, cloud, scale);
            groups.add(new WeakReference<>(particle));
            return particle;
        }
    }
}
