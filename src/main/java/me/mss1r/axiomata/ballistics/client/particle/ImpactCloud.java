package me.mss1r.axiomata.ballistics.client.particle;

import me.mss1r.axiomata.ballistics.particle.ImpactSurface;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Random;

/** One local simulation per contact. Coordinates are relative to the hit point, time is in game ticks. */
final class ImpactCloud {
    static final int CHIP = 6, SPLINTER = 7, SPARK = 8;
    private static final Comparator<Part> BACK_TO_FRONT = Comparator.comparingDouble(p -> -p.depth);
    final ImpactSurface material;
    final int lifetime;
    final float whitening;
    final Part[] parts;
    private final boolean floor;
    private final float scale;

    ImpactCloud(ImpactSurface material, Vector3f direction, float scale, boolean bounce, long seed, int quality) {
        this.material = material;
        floor = !bounce && direction.y > .9f;
        // Keep small contacts readable up close without scaling a whole volley like a single heavy hit.
        if (!bounce && scale > .7f) scale *= 1 + .55f * Math.min(1, (scale - .7f) / .65f);
        this.scale = scale;
        float plume = bounce || direction.y < -.5f ? 0 : Math.min(1, Math.max(0, (scale - .7f) / .55f));
        plume *= switch (material) {
            case STONE -> 1f;
            case SAND, SOIL -> .8f;
            case WOOD, SNOW -> .45f;
            default -> 0;
        };
        whitening = switch (material) {
            case STONE -> .41f + .46f * plume;
            case WOOD -> .24f + .25f * plume;
            case SAND -> .41f + .25f * plume;
            default -> .41f;
        };
        Random rng = new Random(seed);
        Vector3f side = new Vector3f(direction).cross(Math.abs(direction.y) > .95f
                ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).normalize();
        Vector3f up = new Vector3f(side).cross(direction);
        int puffs = Math.max(3, Math.round((bounce ? 7 : 18) * material.spread * quality / 2f));
        if (plume > 0) puffs = Math.max(puffs, quality == 0 ? 8 : 14);
        int chips = quality == 0 ? 0 : (material == ImpactSurface.WOOD || material == ImpactSurface.METAL ? 9 : 5) * quality;
        if (bounce || scale < .7f) chips = (chips + 1) / 2;
        if (scale < .7f) puffs = Math.max(3, puffs / 2);
        // A whole volley can land on the same block in a single tick.
        boolean small = scale < .45f;
        boolean fine = scale < .2f;
        if (small) {
            puffs = Math.min(fine ? 3 : 4, puffs);
            chips = Math.min(3, chips);
        }
        int streaks = quality == 2 && !bounce && scale > .8f && material.spread >= .7f ? 5 : 0;
        boolean spray = plume > 0 && (material == ImpactSurface.SOIL || material == ImpactSurface.SAND || material == ImpactSurface.STONE);
        if (spray) {
            chips += streaks * 2;
            puffs += streaks;
            streaks = 0;
        }
        parts = new Part[puffs + chips + streaks * 3];
        lifetime = Math.max(12, Math.round(material.duration * (fine ? .22f : small ? .4f : bounce ? .46f : 1 + .45f * plume)));
        if (spray) {
            spray(direction, side, up, rng, puffs, plume);
            return;
        }
        for (int i = 0; i < puffs + chips; i++) {
            boolean chip = i >= puffs;
            float angle = i * 2.4f + rng.nextFloat() * .8f;
            float rim = chip ? rng.nextFloat() : (float) Math.sqrt((float) i / puffs);
            Vector3f radial = new Vector3f(side).mul((float) Math.cos(angle)).fma((float) Math.sin(angle), up);
            Part p = new Part();
            parts[i] = p;
            p.spin = rng.nextFloat() * 2 - 1;
            p.angle = angle;
            p.shade = .75f + .38f * rng.nextFloat();
            if (chip) {
                p.spark = material == ImpactSurface.METAL;
                p.texture = p.spark ? SPARK : material == ImpactSurface.WOOD ? SPLINTER : CHIP;
                p.life = Math.min(lifetime, (p.spark ? 5 : 9) + rng.nextFloat() * (p.spark ? 8 : 12));
                p.size = (.026f + rng.nextFloat() * .061f) * scale;
                if (p.spark) p.size *= 1.4f;
                p.motion.set(direction).mul(.09f + rng.nextFloat() * (p.spark ? .44f : .24f))
                        .fma((bounce && !p.spark ? .075f : .25f) * rim, radial);
                p.motion.y += .035f + rng.nextFloat() * .13f;
                if (p.spark && bounce) p.motion.y -= .09f;
                if (fine && !p.spark) p.motion.mul(.55f);
            } else {
                p.texture = rng.nextInt(CHIP);
                float duration = .64f + rng.nextFloat() * .36f;
                p.delay = i < 3 ? 0 : rng.nextFloat() * (bounce ? 1.5f : 3.5f);
                p.life = (lifetime - p.delay) * duration;
                p.size = material.spread * scale * (1.24f - .54f * rim + .22f * rng.nextFloat());
                if (bounce) p.size *= .58f;
                if (material == ImpactSurface.METAL) p.size *= 1.55f;
                float outward = bounce ? .12f + rim * rim * 1.65f : .18f + rng.nextFloat() * .74f;
                float width = bounce ? .22f : material.spread * (1f + rng.nextFloat() * .42f);
                p.motion.set(direction).mul(outward).fma(rim * width, radial).mul(scale);
                p.shade += Math.min(.13f, p.motion.y * .1f);
                if (plume > 0) {
                    // The coarser dust settles at the contact while fine dust rolls up over it.
                    p.size *= 1 + .34f * plume;
                    p.motion.mul(1 + .28f * plume);
                    p.shade += .12f * plume;
                    if (i % 2 == 0 && rim < .93f) {
                        p.lift = plume * (.94f + .55f * p.spin);
                        p.motion.y = Math.max(0, p.motion.y) * .55f;
                        p.life = (lifetime - p.delay) * (.62f + .38f * duration);
                    }
                }
                if (floor && rim > .76f && p.lift == 0) {
                    // The outer edge rolls away from the contact along the ground.
                    p.motion.x *= 1.22f;
                    p.motion.z *= 1.22f;
                    p.motion.y *= .28f;
                    p.size *= .81f;
                }
            }
        }
        // Short fingers of dust break up the round edge during the first few ticks.
        for (int i = 0; i < streaks; i++) {
            float angle = (i + rng.nextFloat() * .75f) * 6.283185f / streaks;
            var ray = new Vector3f(side).mul((float) Math.cos(angle)).fma((float) Math.sin(angle), up)
                    .fma(.3f + .7f * rng.nextFloat(), direction).mul(scale * (.75f + .45f * rng.nextFloat()));
            for (int j = 0; j < 3; j++) {
                Part p = new Part();
                parts[puffs + chips + i * 3 + j] = p;
                p.texture = rng.nextInt(CHIP);
                p.size = scale * (.49f - j * .12f);
                p.motion.set(ray).mul(.81f + j * .36f);
                p.life = 11 + rng.nextFloat() * 8;
                p.spin = rng.nextFloat() * 2 - 1;
                p.shade = 1.1f;
            }
        }
    }

    private void spray(Vector3f normal, Vector3f side, Vector3f up, Random rng, int puffs, float strength) {
        float spread = scale * (.65f + .45f * strength);
        boolean soil = floor && material != ImpactSurface.STONE;
        float offset = rng.nextFloat() * 6.283185f;
        boolean stone = material == ImpactSurface.STONE;
        // Keep the dust and loose pieces in the same handful of uneven fans.
        for (int i = 0; i < parts.length; i++) {
            Part p = parts[i] = new Part();
            int fan = i % 5;
            float angle = offset + fan * 1.257f + (rng.nextFloat() - .5f) * .68f;
            float reach = .65f + .35f * (float) Math.cos(fan * 2.4f);
            float extent = .6f + .55f * rng.nextFloat();
            p.spin = rng.nextFloat() * 2 - 1;
            p.angle = angle;
            p.motion.set(side).mul((float) Math.cos(angle)).fma((float) Math.sin(angle), up);
            if (i >= puffs) {
                p.texture = CHIP;
                p.shade = .64f + .40f * rng.nextFloat();
                p.size = (.032f + .075f * rng.nextFloat()) * scale;
                if (!stone) {
                    p.size *= 1.35f;
                    p.shade *= .68f;
                }
                p.motion.mul(.27f * extent).fma(.19f + .26f * reach, normal);
                p.motion.y += .045f * extent;
                if (soil) {
                    float speed = .31f + .28f * rng.nextFloat();
                    p.motion.y = speed * 1.17f;
                    p.motion.x *= speed * 2.85f;
                    p.motion.z *= speed * 2.85f;
                    p.size *= 1.55f;
                } else if (floor) p.motion.mul(1.25f, 1.1f, 1.25f);
                p.life = 17 + 12 * rng.nextFloat();
                continue;
            }

            if (soil) {
                // Keep some fine dust between the falling clods and the rising cap.
                float height = (i + .5f) / puffs;
                float y = .23f + 4.4f * height;
                float radius = y * (.21f + .10f * extent);
                p.motion.mul(radius).fma(y * (1 + .11f * p.spin), normal).mul(spread);
                p.texture = rng.nextInt(CHIP);
                p.size = spread * (.17f + y * .32f);
                p.shade = .34f + .69f * height + .09f * p.spin;
                boolean settles = height < .48f && i % 2 == 0;
                p.life = settles ? 10 + height * 20 : lifetime * (.4f + .55f * height);
                p.lift = settles ? 0 : spread * height * .8f;
                p.spray = true;
                continue;
            }

            boolean fine = i % 3 != 1;
            p.texture = rng.nextInt(CHIP);
            p.delay = i < 3 ? 0 : rng.nextFloat() * 2;
            p.life = fine ? lifetime * (.62f + .33f * reach) : 10 + 9 * rng.nextFloat();
            p.size = spread * (fine ? 1.05f : .75f) * extent;
            p.shade = (fine ? .91f : stone ? .75f : .51f) + .18f * rng.nextFloat();
            p.motion.mul(extent * (floor ? 1.62f : .48f + 1.6f * rng.nextFloat()))
                    .fma(floor ? (.92f + 2.45f * reach) * extent : .3f + .64f * reach, normal)
                    .mul(spread * (fine ? 1 : .61f));
            p.lift = fine ? spread * (.35f + .7f * reach) : 0;
            p.spray = true;
        }
    }

    void sample(float tick, Vector3f forward) {
        for (Part p : parts) {
            float age = tick - p.delay;
            float t = age / p.life;
            if (age < 0 || t >= 1) {
                p.alpha = 0;
                continue;
            }
            if (p.texture >= CHIP) {
                p.position.set(p.motion).mul(age / (1 + age * .023f));
                p.position.y -= .012f * age * age;
                p.radius = p.size * (1 - t * t);
                p.alpha = p.spark ? 1 - t * t : 1;
                if (p.spark) p.verticalDrop = .024f * age * (1 + age * .023f) * (1 + age * .023f);
                p.rotation = p.angle + age * p.spin * .55f;
            } else if (p.spray) {
                float burst = age / (age + 1.85f);
                p.position.set(p.motion).mul(burst);
                if (p.lift > 0) {
                    p.position.y += p.lift * t;
                    p.position.x += scale * t * (.45f + .55f * p.spin);
                    p.radius = p.size * (.11f + .72f * burst + 1.4f * t);
                    p.alpha = (1 - t) * (1 - t * t);
                } else {
                    p.position.y -= .009f * age * age;
                    p.radius = p.size * (.22f + burst);
                    p.alpha = 1 - t * t;
                }
                if (floor) p.position.y = Math.max(.02f, p.position.y);
                p.rotation = p.angle + p.spin * t;
            } else {
                float burst = age / (age + 3.2f);
                float drift = t * t;
                p.position.set(p.motion).mul(burst + t * .24f);
                p.position.y += scale * (.11f * burst - .67f * drift);
                p.position.x += scale * drift * p.spin * .45f;
                if (p.lift > 0) {
                    float rise = age / (age + 18f);
                    p.position.y += scale * p.lift * (1.45f * rise + .86f * t);
                    p.position.x += scale * p.spin * rise * .57f;
                }
                // Keep the settling skirt on the exposed side of the floor.
                if (floor) p.position.y = Math.max(.02f, p.position.y);
                p.radius = p.size * (.16f + .74f * burst + .47f * t);
                p.alpha = (.94f - .44f * t) * (1 - t * t * (3 - 2 * t));
                if (p.lift > 0) {
                    p.radius *= 1 + .38f * t;
                    float fade = 1 - t * t;
                    p.alpha = fade * fade;
                }
                p.rotation = p.spin * (.22f + burst * .4f + t * .5f);
            }
            p.depth = forward.dot(p.position);
        }
        // The particle engine only sorts render types. Overlapping translucent lobes need their own order.
        Arrays.sort(parts, BACK_TO_FRONT);
    }

    static final class Part {
        final Vector3f motion = new Vector3f();
        final Vector3f position = new Vector3f();
        int texture;
        boolean spark, spray;
        float angle, spin, life, delay, size, shade, lift;
        float radius, alpha, rotation, depth, verticalDrop;
    }
}
