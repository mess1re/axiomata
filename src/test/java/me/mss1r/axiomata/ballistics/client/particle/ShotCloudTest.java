package me.mss1r.axiomata.ballistics.client.particle;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShotCloudTest {
    @Test
    void batteryDepth() {
        var view = new Vector3f(0, 0, 1);
        var offset = new Vector3f(5, 0, 2);
        var group = new ShotCloud(view, 1, 21, 2, false);
        var side = new Vector3f(-1, 0, 0);
        var single = new ShotCloud(side, 2, 42, 2, false);
        var second = new ShotCloud(side, 2, 42, 2, false);
        // Keep the original pairs. Sorting by depth can swap two nearly coplanar wisps.
        var reference = single.parts.clone();
        var added = second.parts.clone();
        assertTrue(group.appendGun(second, offset, 6));
        for (int tick : new int[]{1, 20, 120}) {
            group.sample(tick + 6, view);
            single.sample(tick, view);
            float depth = Float.POSITIVE_INFINITY;
            for (var puff : group.parts) {
                if (puff.alpha <= 0) continue;
                assertTrue(puff.depth <= depth);
                depth = puff.depth;
            }
            for (int i = 0; i < reference.length; i++) {
                assertEquals(reference[i].alpha, added[i].alpha, .00001f);
                if (reference[i].alpha > 0) {
                    var position = new Vector3f(reference[i].position).add(offset);
                    assertTrue(position.equals(added[i].position, .0001f));
                }
            }
        }
    }

    @Test
    void volleyFade() {
        var cloud = new ShotCloud(new Vector3f(0, .6f, .8f), 1, 21, 2, true);
        var view = new Vector3f(1, 0, 0);
        cloud.sample(0, view);
        for (var p : cloud.parts) assertEquals(p.glow, p.alpha > 0);
        cloud.sample(15, view);
        for (var p : cloud.parts) assertEquals(!p.glow, p.alpha > .2f);
        cloud.sample(cloud.lifetime, view);
        for (var p : cloud.parts) assertEquals(0f, p.alpha);
    }

    @Test
    void volleyDepth() {
        var axis = new Vector3f(0, .6f, .8f);
        var cloud = new ShotCloud(axis, 1, 21, 2, true);
        for (int tick = 2; tick < 140; tick += 2) {
            cloud.appendVolley(new ShotCloud(axis, 1, tick, 2, true), new Vector3f(1, 0, 0), tick);
            for (float side : new float[]{1, -1}) {
                cloud.sample(tick, new Vector3f(side, 0, 0));
                float far = Float.POSITIVE_INFINITY;
                int flashes = 0;
                for (var p : cloud.parts) {
                    if (p.alpha <= .1f) continue;
                    float depth = side * p.position.x;
                    assertTrue(depth <= far);
                    far = depth;
                    if (p.glow) {
                        flashes++;
                        if (p.delay == tick) assertEquals(1f, p.position.x);
                    }
                }
                assertTrue(flashes >= 2);
            }
            cloud.sample(tick + 1.8f, new Vector3f(1, 0, 0));
            for (var p : cloud.parts) {
                if (p.glow) assertTrue(p.alpha < .1f);
            }
            assertTrue(cloud.parts.length <= 112);
        }
        cloud.sample(140 + cloud.lifetime, axis);
        for (var p : cloud.parts) assertEquals(0, p.alpha);
    }

    @Test
    void afterFlash() {
        var view = new Vector3f(0, 0, -1);
        for (int quality = 0; quality <= 2; quality++) {
            for (float scale : new float[]{.24f, .9f, 2f}) {
                var cloud = new ShotCloud(new Vector3f(0, 1, 0), scale, 42, quality, false);
                cloud.sample(0, view);
                boolean flash = false;
                for (var p : cloud.parts) {
                    if (p.glow && p.alpha > 0) flash = true;
                }
                assertTrue(flash);

                cloud.sample(12, view);
                boolean smoke = false;
                for (var p : cloud.parts) {
                    if (p.alpha < .08f) continue;
                    assertFalse(p.glow);
                    assertTrue(p.position.isFinite());
                    smoke = true;
                }
                assertTrue(smoke);

                cloud.sample(cloud.lifetime, view);
                for (var p : cloud.parts) assertEquals(0f, p.alpha);
            }
        }
    }

    @Test void lingeringSmoke() {
        var view = new Vector3f(0, 0, -1);
        for (float scale : new float[]{.24f, .31f, .9f, 2f}) {
            var cloud = new ShotCloud(new Vector3f(1, 0, 0), scale, 42, 2, false);
            cloud.sample(scale < .5f ? 70 : 110, view);
            boolean visible = false;
            for (var puff : cloud.parts) {
                if (puff.alpha < .08f) continue;
                assertFalse(puff.glow);
                assertTrue(puff.alpha < .35f);
                visible = true;
            }
            assertTrue(visible);
        }
    }
}
