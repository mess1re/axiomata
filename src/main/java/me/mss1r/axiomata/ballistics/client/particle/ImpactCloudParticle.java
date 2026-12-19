package me.mss1r.axiomata.ballistics.client.particle;

import me.mss1r.axiomata.ballistics.particle.ImpactSurface;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class ImpactCloudParticle extends SpriteCloudParticle {
    private final ImpactCloud cloud;
    private final SpriteSet sprites;
    private final Vector3f dust, chip;

    private ImpactCloudParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites,
                                ImpactCloud cloud, int rgb) {
        super(level, x, y, z);
        this.cloud = cloud;
        this.sprites = sprites;
        lifetime = cloud.lifetime;
        setBoundingBox(getBoundingBox().inflate(10).expandTowards(0, 14, 0));
        chip = new Vector3f((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255).div(255f);
        dust = new Vector3f(chip).lerp(new Vector3f(1, .97f, .90f), cloud.whitening);
    }

    // Keep chips and sparks tied to the impact. Smoke uses Particle.tick() so wind mods can move it.
    @Override
    public void tick() {
        if (++age >= lifetime) remove();
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        Vec3 eye = camera.getPosition();
        float dx = (float) (x - eye.x), dy = (float) (y - eye.y), dz = (float) (z - eye.z);
        faceCamera(camera);
        cloud.sample(age + partialTick, forward);
        int light = getLightColor(partialTick);
        for (ImpactCloud.Part p : cloud.parts) {
            if (p.alpha < .08f) continue;
            center.set(dx, dy, dz).add(p.position);
            float near = Mth.clamp((center.dot(forward) - .08f) / (.15f + p.radius * .42f), 0, 1);
            if (near <= 0) continue;
            float radius = p.radius;
            float width = radius;
            float angle = p.rotation;
            Vector3f tint = dust;
            if (p.texture >= ImpactCloud.CHIP) {
                tint = chip;
                if (p.spark) {
                    angle = (float) Math.atan2(p.motion.dot(up) - p.verticalDrop * up.y,
                            p.motion.dot(right) - p.verticalDrop * right.y);
                    radius *= 1.65f;
                    width *= .32f;
                } else if (cloud.material == ImpactSurface.WOOD || cloud.material == ImpactSurface.GLASS) {
                    radius *= 1.8f;
                    width *= .56f;
                } else {
                    width *= .73f;
                }
            }
            float shade = p.shade;
            float r = p.spark ? 1 : Math.min(1, tint.x * shade);
            float g = p.spark ? .34f + .56f * p.alpha : Math.min(1, tint.y * shade);
            float b = p.spark ? .08f + .36f * p.alpha : Math.min(1, tint.z * shade);
            int packed = p.spark ? LightTexture.FULL_BRIGHT : light;
            TextureAtlasSprite sprite = sprites.get(p.texture, ImpactCloud.SPARK);
            float alpha = near * p.alpha;
            quad(buffer, sprite, angle, radius, width, r, g, b, alpha, packed);
        }
    }

    public record Provider(SpriteSet sprites, boolean ricochet) implements ParticleProvider<BlockParticleOption> {
        @Override
        public Particle createParticle(BlockParticleOption option, ClientLevel level, double x, double y, double z,
                                       double xd, double yd, double zd) {
            var client = Minecraft.getInstance();
            int quality = qualityAt(client, x, y, z);
            BlockState block = option.getState();
            ImpactSurface material = ImpactSurface.of(block);
            // Grass uses the green top face for its map color, even when the dust comes from below.
            BlockState tint = block.is(Blocks.GRASS_BLOCK) ? Blocks.DIRT.defaultBlockState() : block;
            int rgb = tint.getMapColor(level, BlockPos.containing(x, y, z)).col;
            if (rgb == 0) rgb = material == ImpactSurface.GLASS ? 0xb7dbe4 : 0x91877c;
            Vector3f axis = new Vector3f((float) xd, (float) yd, (float) zd);
            float scale = axis.length();
            if (!Float.isFinite(scale)) return null;
            if (scale < .001f) axis.set(0, 1, 0);
            else axis.div(scale);
            var cloud = new ImpactCloud(material, axis, Mth.clamp(scale, .08f, 2.4f),
                    ricochet, level.random.nextLong(), quality);
            return new ImpactCloudParticle(level, x, y, z, sprites, cloud, rgb);
        }
    }
}
