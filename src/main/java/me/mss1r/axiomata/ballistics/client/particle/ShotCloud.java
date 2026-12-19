package me.mss1r.axiomata.ballistics.client.particle;

import org.joml.Vector3f;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Random;

final class ShotCloud {
    static final int SPARK = 6;
    private static final Comparator<Puff> BACK_FIRST = Comparator.comparingDouble(p -> -p.depth);
    private static final int MAX_BATTERY_PARTS = 256;
    private static final int MAX_VOLLEY_PARTS = 112;
    private static final Comparator<Puff> NEWEST_FIRST = Comparator.comparingDouble(p -> -p.delay);
    Puff[] parts;
    private int lastVolleyTick;
    final int lifetime;
    private final boolean volley;

    ShotCloud(Vector3f axis, float scale, long seed, int quality, boolean volley) {
        this.volley = volley;
        boolean cannon = !volley && scale >= .5f;
        lifetime = volley ? 81 : Math.round(110 + 98 * scale);
        Random random = new Random(seed);
        if (volley) {
            // Each arrow feeds the existing haze. Stagger the wisps so there's no visible two-tick beat.
            int smoke = quality == 2 ? 2 : 1;
            parts = new Puff[smoke + 2];
            for (int i = 0; i < smoke; i++) {
                Puff p = parts[i] = new Puff();
                p.low = smoke == 1 ? random.nextBoolean() : i == 0;
                p.texture = random.nextInt(SPARK);
                p.spin = random.nextFloat() * 2 - 1;
                p.delay = i * 1.15f + random.nextFloat();
                p.life = 46 + random.nextFloat() * 24;
                p.shade = .87f + .11f * random.nextFloat();
                p.size = 1.23f + random.nextFloat() * .76f;
                float travel = p.low ? -1.35f - 1.65f * random.nextFloat() : -.35f + 1.6f * random.nextFloat();
                p.motion.set(axis).mul(travel);
                p.motion.add(random.nextFloat() - .5f, 0, random.nextFloat() - .5f);
                if (p.low) p.motion.y = Math.max(-1.1f, p.motion.y - .22f);
            }
            // The hot core travels out of the smoke. The broader amber glow stays behind.
            for (int i = 0; i < 2; i++) {
                Puff p = parts[smoke + i] = new Puff();
                p.glow = true;
                p.texture = random.nextInt(4);
                p.spin = random.nextFloat() * 2 - 1;
                p.shade = i;
                p.motion.set(axis).mul(i == 0 ? 2.8f : -.55f);
                p.life = i == 0 ? 2.15f : 2.75f;
                p.size = i == 0 ? .38f : 1.04f;
            }
            return;
        }
        Vector3f reach = new Vector3f(axis).mul(5f * scale / (.6f + .4f * scale));
        Vector3f right = new Vector3f(axis).cross(Math.abs(axis.y) > .95f
                ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).normalize();
        Vector3f up = new Vector3f(right).cross(axis);
        int smoke = cannon ? 10 + quality * 12 : 5 + quality * 3;
        int flames = cannon ? 3 + quality : 3 + quality * 2;
        parts = new Puff[smoke + flames + (cannon ? 0 : quality * 4)];
        for (int i = 0; i < parts.length; i++) {
            Puff p = parts[i] = new Puff();
            float angle = i * 2.4f + random.nextFloat();
            p.spin = random.nextFloat() * 2 - 1;
            p.texture = random.nextInt(SPARK);
            p.motion.set(right).mul((float) Math.cos(angle)).fma((float) Math.sin(angle), up);
            if (i < smoke) {
                float d = (i + random.nextFloat()) / smoke;
                p.front = d;
                if (cannon && i % 5 == 0) {
                    // The first wisp fills the gap left by recoil. The rest drift past the wheels.
                    p.fringe = true;
                    float side = (i % 2 == 0 ? 1 : -1) * (.35f + random.nextFloat());
                    p.motion.set(right).mul(side * d).fma(-.45f - 2.8f * d, axis).mul(scale);
                    p.motion.y = .18f + .36f * p.spin;
                    p.size = scale * (.94f + .52f * random.nextFloat());
                    p.delay = d * 2;
                    p.life = lifetime * (.56f + .32f * random.nextFloat());
                    p.shade = .83f + .14f * random.nextFloat();
                    continue;
                }

                // Keep motion perpendicular to the bore. The whole cloud shares the forward impulse.
                p.reach = reach;
                p.scale = scale;
                p.low = p.motion.y < -.35f;
                p.delay = (1 - d) * .8f;
                p.size = scale * (.68f + d + .48f * random.nextFloat()) * (p.low ? .8f : 1);
                p.life = (lifetime - p.delay) * (.58f + .21f * d + .2f * random.nextFloat());
                p.shade = (p.low ? .8f : .87f) + .13f * random.nextFloat();
            } else if (i < smoke + flames) {
                float d = (float) (i - smoke) / flames;
                p.glow = true;
                p.motion.mul(.13f * d).fma(.15f + 2.1f * d, axis).mul(scale);
                p.size = scale * (.26f + .16f * (float) Math.sin(Math.PI * d));
                p.life = 1.6f + random.nextFloat() * 1.2f;
                p.shade = d;
                if (cannon) {
                    p.life = 2.4f - d * .8f;
                    p.size *= .86f;
                }
            } else {
                p.texture = SPARK;
                p.glow = true;
                p.motion.mul(.12f + .21f * random.nextFloat()).fma(.45f + .65f * random.nextFloat(), axis).mul(scale);
                p.size = scale * (.14f + .14f * random.nextFloat());
                p.life = 4 + random.nextFloat() * 7;
            }
        }
    }

    // Sort overlapping guns together. Otherwise the first cloud writes depth through the next one.
    boolean appendGun(ShotCloud shot, Vector3f offset, int tick) {
        if (parts.length + shot.parts.length > MAX_BATTERY_PARTS) return false;
        append(shot, offset, tick, parts.length);
        return true;
    }

    void appendVolley(ShotCloud shot, Vector3f offset, int tick) {
        // Translucent particles write depth. Sort all overlapping smoke together, including older shots.
        int live = 0;
        for (Puff p : parts) {
            if (tick < p.delay + p.life) parts[live++] = p;
        }
        if (live + shot.parts.length > MAX_VOLLEY_PARTS) {
            Arrays.sort(parts, 0, live, NEWEST_FIRST);
            live = MAX_VOLLEY_PARTS - shot.parts.length;
        }
        append(shot, offset, tick, live);
        lastVolleyTick = tick;
    }

    private void append(ShotCloud shot, Vector3f offset, int tick, int live) {
        parts = Arrays.copyOf(parts, live + shot.parts.length);
        for (Puff p : shot.parts) {
            p.delay += tick;
            p.origin = offset;
            parts[live++] = p;
        }
    }

    int lastSprite() {
        return volley ? SPARK - 1 : SPARK;
    }

    void sample(float tick, Vector3f view) {
        // Each shot lights up the existing smoke without changing its opacity.
        float heat = volley ? Math.max(0, 1 - (tick - lastVolleyTick) / 2f) : 0;
        for (Puff p : parts) {
            float age = tick - p.delay;
            float t = age / p.life;
            if (t >= 1 || t < 0) {
                p.alpha = 0;
                continue;
            }
            if (volley && p.glow) {
                float fade = 1 - t;
                p.position.set(p.motion).mul(.08f + .92f * t);
                p.radius = p.size * (.65f + .75f * t);
                p.rotation = p.spin * (.7f + t);
                p.alpha = (p.shade == 0 ? .98f : .52f) * fade * fade;
                p.r = 1;
                p.g = .93f - .32f * p.shade - .31f * t;
                p.b = .6f - .41f * p.shade - .16f * t;
            } else if (volley || p.fringe) {
                float drift = age / (age + (volley ? 8 + 3 * p.spin : 4 + 2 * p.spin));
                p.position.set(p.motion).mul(drift);
                p.position.y += (p.low ? .65f : 1.65f + .52f * p.spin) * t;
                if (volley) {
                    p.radius = p.size * (.37f + .58f * drift + .84f * t);
                    float fadeIn = Math.min(1, age / (7 + 2 * p.spin));
                    float fadeOut = 1 - t * t;
                    p.alpha = fadeIn * fadeIn * (3 - 2 * fadeIn) * .32f * fadeOut * fadeOut;
                } else {
                    p.radius = p.size * (.32f + .66f * drift + .58f * t);
                    p.alpha = Math.min(1, age / (2 + 2 * p.front)) * .56f * density(t);
                }
                p.rotation = p.spin * (.7f + t);
                p.r = p.shade * .95f;
                p.g = p.shade * .98f;
                p.b = p.shade;
            } else if (!p.glow) {
                disperse(p, age, t);
            } else if (p.texture == SPARK) {
                p.position.set(p.motion).mul(tick / (1 + .11f * tick));
                p.position.y -= .008f * tick * tick;
                p.radius = p.size * (1 - .7f * t);
                p.alpha = Math.min(tick, 1) * (1 - t * t);
                p.r = 1;
                p.g = .86f - .5f * t;
                p.b = .22f;
            } else {
                p.position.set(p.motion).mul(.78f + .44f * t);
                p.radius = p.size * (1 - .18f * t);
                p.alpha = 1 - t * t;
                p.rotation = p.spin * t;
                p.r = 1;
                p.g = 1f - .48f * p.shade - .31f * t;
                p.b = .1f + .68f * (1 - p.shade) * (1 - t);
            }
            if (p.origin != null) p.position.add(p.origin);
            if (heat > 0 && !p.glow) {
                float warmth = heat * Math.max(0, 1 - p.position.lengthSquared() / 4) * .68f;
                p.r += (1 - p.r) * warmth;
                p.g *= 1 - .24f * warmth;
                p.b *= 1 - .59f * warmth;
            }
            p.depth = view.dot(p.position);
        }
        Arrays.sort(parts, BACK_FIRST);
    }

    private void disperse(Puff p, float age, float t) {
        float burst = age / (age + 1.15f);
        // Let the jet stretch before the sides start to billow.
        float turn = 8 + 3 * p.spin;
        float roll = age * age / (age * age + turn * turn);
        float rise = t * (2 - t);
        float spread = t * (1.5f - .5f * t);

        // The leading edge peels outwards and rolls back while the middle catches up.
        float front = p.front;
        float along = burst * (front - .36f * front * front * roll);
        float out = p.scale * (.18f + front) * (.14f * burst + 1.25f * roll + spread);
        p.position.set(p.motion).mul(out).fma(along, p.reach);
        if (p.low && p.position.y < 0) p.position.y *= .4f;
        p.position.y += p.scale * rise * (p.low ? .5f : 2.2f + 1.15f * p.spin);
        p.radius = p.size * (.11f + .34f * burst + .56f * roll + spread * (.55f + .22f * p.spin));
        p.alpha = Math.min(1, age * .55f) * (.4f + .34f * burst) * density(t);
        p.rotation = p.spin * (.8f * roll + t);
        p.r = p.shade * .96f;
        p.g = p.shade * .98f;
        p.b = p.shade;
    }

    private static float density(float t) {
        float remaining = 1 - t;
        return remaining * (.47f + .53f * remaining * remaining);
    }

    static final class Puff {
        final Vector3f motion = new Vector3f(), position = new Vector3f();
        Vector3f origin, reach;
        int texture;
        boolean glow, low, fringe;
        float scale, front, size, life, delay, shade, spin, depth, rotation, alpha, radius, r, g, b;
    }
}
