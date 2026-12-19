package me.mss1r.axiomata.ballistics.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.joml.Vector3f;
import net.minecraft.util.Mth;

abstract class SpriteCloudParticle extends Particle {
    final Vector3f right = new Vector3f(), up = new Vector3f(), forward = new Vector3f();
    final Vector3f u = new Vector3f(), v = new Vector3f(), center = new Vector3f();

    SpriteCloudParticle(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
        hasPhysics = false;
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }

    static int qualityAt(Minecraft client, double x, double y, double z) {
        double distanceSqr = client.gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z);
        if (distanceSqr > 72 * 72) return 0;
        return switch (client.options.particles().get()) {
            case ALL -> distanceSqr > 32 * 32 ? 1 : 2;
            case DECREASED -> 1;
            default -> 0;
        };
    }

    final void faceCamera(Camera camera) {
        // Camera rotation uses opposite local Z conventions in 1.20 and 1.21.
        forward.set(camera.getLookVector());
        up.set(camera.getUpVector());
        right.set(forward).cross(up);
    }

    final void quad(VertexConsumer buffer, TextureAtlasSprite sprite, float angle, float radius, float width,
                    float r, float g, float b, float alpha, int packed) {
        float cos = Mth.cos(angle), sin = Mth.sin(angle);
        u.set(right).mul(cos).fma(sin, up).mul(radius);
        v.set(up).mul(cos).fma(-sin, right).mul(width);
        vertex(buffer, 1, -1, sprite.getU1(), sprite.getV1(), r, g, b, alpha, packed);
        vertex(buffer, 1, 1, sprite.getU1(), sprite.getV0(), r, g, b, alpha, packed);
        vertex(buffer, -1, 1, sprite.getU0(), sprite.getV0(), r, g, b, alpha, packed);
        vertex(buffer, -1, -1, sprite.getU0(), sprite.getV1(), r, g, b, alpha, packed);
    }

    private void vertex(VertexConsumer buffer, float a, float b, float s, float t,
                        float red, float green, float blue, float alpha, int light) {
        float x = center.x + a * u.x + b * v.x;
        float y = center.y + a * u.y + b * v.y;
        float z = center.z + a * u.z + b * v.z;
        //? if <1.21 {
        /*buffer.vertex(x, y, z).uv(s, t).color(red, green, blue, alpha).uv2(light).endVertex();
        *///?} else {
        buffer.addVertex(x, y, z).setUv(s, t).setColor(red, green, blue, alpha).setLight(light);
        //?}
    }

}
