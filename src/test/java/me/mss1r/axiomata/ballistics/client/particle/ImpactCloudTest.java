package me.mss1r.axiomata.ballistics.client.particle;

import me.mss1r.axiomata.ballistics.particle.ImpactSurface;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ImpactCloudTest {
    @Test
    void smallImpacts() {
        for (var material : ImpactSurface.values()) {
            var cloud = new ImpactCloud(material, new Vector3f(0, 1, 0), .44f, false, 17, 2);
            assertTrue(cloud.parts.length <= 7);
            assertTrue(cloud.lifetime <= 40);
            cloud.sample(cloud.lifetime, new Vector3f(0, 0, 1));
            for (var part : cloud.parts) assertEquals(0f, part.alpha);
        }
    }

    @Test
    void floorBurst() {
        var cloud = new ImpactCloud(ImpactSurface.SAND, new Vector3f(0, 1, 0), 2f, false, 33, 2);
        var view = new Vector3f(1, -1, 0).normalize();
        for (int tick = 0; tick <= cloud.lifetime; tick++) {
            cloud.sample(tick, view);
            float last = Float.POSITIVE_INFINITY;
            for (var p : cloud.parts) {
                if (tick == cloud.lifetime) assertEquals(0f, p.alpha);
                if (p.alpha == 0) continue;
                assertTrue(p.depth <= last);
                last = p.depth;
                if (p.texture < ImpactCloud.CHIP) assertTrue(p.position.y >= 0);
            }
        }
    }

    @Test
    void settlingSoil() {
        var cloud = new ImpactCloud(ImpactSurface.SOIL, new Vector3f(0, 1, 0), 1.35f, false, 4219, 2);
        var view = new Vector3f(0, 0, -1);
        cloud.sample(6, view);
        boolean clods = false;
        for (var part : cloud.parts) {
            if (part.texture == ImpactCloud.CHIP && part.position.y > 0 && part.alpha > 0) clods = true;
        }
        assertTrue(clods);

        cloud.sample(32, view);
        boolean airborne = false;
        boolean lowDust = false;
        for (var part : cloud.parts) {
            if (part.alpha < .08f) continue;
            assertTrue(part.texture < ImpactCloud.CHIP);
            if (part.position.y > 5) airborne = true;
            if (part.position.y < 3 && part.alpha > .15f) lowDust = true;
        }
        assertTrue(airborne && lowDust);
    }

    @Test
    void glancingContact() {
        var cloud = new ImpactCloud(ImpactSurface.METAL, new Vector3f(1, 0, 0), 1f, true, 42, 2);
        cloud.sample(3, new Vector3f(0, 0, -1));
        int sparks = 0;
        for (var p : cloud.parts) {
            if (p.spark) {
                assertTrue(p.position.x > 0);
                sparks++;
            }
        }
        assertTrue(sparks > 0);
    }

    @Test void bulletDust() {
        var view = new Vector3f(0, 0, -1);
        for (var material : ImpactSurface.values()) {
            var cloud = new ImpactCloud(material, new Vector3f(0, 1, 0), .17f, false, 42, 2);
            assertTrue(cloud.lifetime <= 22);
            for (int tick = 0; tick < cloud.lifetime; tick++) {
                cloud.sample(tick, view);
                for (var p : cloud.parts) {
                    if (p.alpha >= .08f && p.texture < ImpactCloud.CHIP) assertTrue(p.radius < .36f);
                }
            }
        }
    }
}
