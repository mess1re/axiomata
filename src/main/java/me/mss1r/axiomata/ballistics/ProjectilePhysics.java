package me.mss1r.axiomata.ballistics;

import me.mss1r.axiomata.ballistics.profile.EntityMaterials;
import me.mss1r.axiomata.ballistics.impact.BackedImpact;
import me.mss1r.axiomata.ballistics.impact.LayeredImpact;
import me.mss1r.axiomata.ballistics.profile.ArmorImpactProfile;
import me.mss1r.axiomata.ballistics.profile.ImpactMaterialProfile;
import me.mss1r.axiomata.ballistics.profile.ImpactProfiles;
import me.mss1r.axiomata.collision.CollidableStructure;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Passage and impulse are physical; work-to-HP here is used only for secondary fragments and pressure. */
public final class ProjectilePhysics {
    private ProjectilePhysics() {}
    public static Vec3 ricochet(Vec3 movement, Vec3 normal, double grazing, double slide, double rebound) {
        double inward = -movement.dot(normal);
        // Ignore tiny hops so a spent shot doesn't buzz along the ground.
        if (inward * rebound < .045 || inward > movement.length() * grazing) return Vec3.ZERO;
        Vec3 result = movement.scale(slide).add(normal.scale(inward * (slide + rebound)));
        return result.lengthSqr() < .04 ? Vec3.ZERO : result;
    }

    public record Hit(double exitSpeedMps, boolean passedThrough, double workJ,
                      Vec3 targetVelocityMps, Vec3 exitPosition, boolean embedded, boolean stoppedAtArmor) {
        public Hit(double speed, boolean passed, double work, Vec3 motion, Vec3 exit, boolean embedded) {
            this(speed, passed, work, motion, exit, embedded, false);
        }
        public Hit(double speed, boolean passed, double work, Vec3 motion, Vec3 exit) {
            this(speed, passed, work, motion, exit, false);
        }
    }

    public static Hit resolve(LayeredImpact.Shot shot, Vec3 velocityMps, Vec3 contact, LivingEntity target) {
        return resolve(shot, velocityMps, contact, target, target);
    }

    public static Hit resolve(LayeredImpact.Shot shot, Vec3 velocityMps, Vec3 contact, LivingEntity target, Entity struckGeometry) {
        return prepare(velocityMps.normalize(), contact, target, struckGeometry).resolve(shot, velocityMps.length());
    }

    static Contact prepare(Vec3 direction, Vec3 contact, LivingEntity target, Entity struckGeometry) {
        var rules = ImpactProfiles.rules();
        double boxVolume = target.getBbWidth() * target.getBbWidth() * target.getBbHeight();
        StructuralImpactTarget structure = target instanceof StructuralImpactTarget value ? value : null;
        List<Span> spans = spans(struckGeometry, contact, direction);
        var material = EntityMaterials.resolve(target, spans.isEmpty() ? "" : spans.get(0).group(), contact);
        if (material == null) material = rules.bodyMaterial();
        double mass = structure == null ? rules.bodyReferenceMassKg() * boxVolume / rules.bodyReferenceBoxVolumeM3()
                : structure.impactMassKg(contact);
        mass = Math.max(1e-6, mass);
        double length = spans.stream().mapToDouble(span -> span.end() - span.start()).sum();
        Vec3 initialTargetVelocity = target.getDeltaMovement().scale(20);
        var armor = structure == null ? armorAt(target, contact) : null;
        // The entity sweep is padded. Its first point can be closer to a different face than the one crossed.
        Vec3 entry = spans.isEmpty() ? contact : contact.add(direction.scale(spans.get(0).start()));
        Vec3 normal = armor == null ? Vec3.ZERO : entryNormal(target.getBoundingBox(), entry);
        var facing = armor == null ? null : armor.facing(Math.abs(direction.dot(normal)));
        Vec3 exit = spans.isEmpty() ? contact : contact.add(direction.scale(spans.get(spans.size() - 1).end() + 1e-4));
        return new Contact(direction, initialTargetVelocity, mass, length, material, facing, armor, normal, contact, exit);
    }

    record Contact(Vec3 direction, Vec3 initialTargetVelocity, double mass, double length,
                   ImpactMaterialProfile material, BackedImpact.Facing armor, ArmorImpactProfile equipment, Vec3 normal, Vec3 contact, Vec3 exit) {
        Hit resolve(LayeredImpact.Shot shot, double speed) {
            if (!(speed > 0)) return new Hit(0, false, 0, initialTargetVelocity, contact);
            if (!(length > 0)) return new Hit(speed, true, 0, initialTargetVelocity, contact);
            double targetSpeed = initialTargetVelocity.dot(direction);
            var body = new LayeredImpact.Layer(length, material.resistance());
            double bodyWork, kept, bodySpeed;
            boolean passed, embedded, stoppedAtArmor = false;
            if (armor != null) {
                var result = BackedImpact.resolve(shot, speed, armor, mass, targetSpeed, body);
                embedded = result.embedded();
                stoppedAtArmor = result.retainedProjectileMassKg() > shot.massKg();
                bodyWork = result.bodyWorkJ();
                kept = result.projectileVelocityMps();
                bodySpeed = result.bodyVelocityMps();
                passed = result.passedThrough();
            } else {
                var result = LayeredImpact.resolve(shot, speed, mass, targetSpeed, List.of(body));
                embedded = result.embedded(shot);
                bodyWork = result.workJ();
                kept = result.projectileVelocityMps();
                bodySpeed = result.targetVelocityMps();
                passed = result.passedThrough();
            }
            return new Hit(Math.max(0, kept), passed, bodyWork,
                    initialTargetVelocity.add(direction.scale(bodySpeed - targetSpeed)), exit, embedded, stoppedAtArmor);
        }
    }

    public static double secondaryDamageForWork(LivingEntity target, Vec3 at, double workJ) {
        return ImpactProfiles.rules().secondaryDamage().damage(workJ);
    }

    private static ArmorImpactProfile armorAt(LivingEntity target, Vec3 contact) {
        double height = (contact.y - target.getY()) / Math.max(1e-6, target.getBbHeight());
        EquipmentSlot slot = height > 0.75 ? EquipmentSlot.HEAD : height > 0.4 ? EquipmentSlot.CHEST
                : height > 0.1 ? EquipmentSlot.LEGS : EquipmentSlot.FEET;
        var stack = target.getItemBySlot(slot);
        var known = ImpactProfiles.ARMOR.snapshot().get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (known != null) return known;
        // Modded equipment and innate armor have no SI geometry. This explicit global fallback is replaceable by data.
        int equippedDefense = 0;
        for (var equipped : target.getArmorSlots()) if (equipped.getItem() instanceof ArmorItem item) equippedDefense += item.getDefense();
        int innateDefense = Math.max(0, target.getArmorValue() - equippedDefense);
        int defense = stack.getItem() instanceof ArmorItem item ? item.getDefense() + innateDefense : innateDefense;
        if (defense <= 0) return null;
        double area = target.getBbWidth() * target.getBbHeight() * (slot == EquipmentSlot.CHEST ? 0.4 : 0.2);
        return new ArmorImpactProfile(ImpactMaterialProfile.IRON, Math.max(1e-6, area),
                defense * ImpactProfiles.rules().fallbackArmorThicknessPerPointM());
    }

    private record Span(double start, double end, String group) {}

    /** Solid ray intervals are merged, so overlapping authored cubes do not spend resistance work twice. */
    private static List<Span> spans(Entity target, Vec3 contact, Vec3 direction) {
        var spans = new ArrayList<Span>();
        if (target instanceof CollidableStructure structure) {
            Vec3 origin = structure.collisionTransform().toLocal(contact);
            Vec3 end = structure.collisionTransform().toLocal(contact.add(direction));
            for (var group : structure.collisionGroups()) for (var part : group.parts()) {
                Vec3 local = group.toPart(part, origin);
                Span span = interval(part.box(), local, group.toPart(part, end).subtract(local), group.name());
                if (span != null) spans.add(span);
            }
        } else {
            Span span = interval(target.getBoundingBox(), contact, direction, "");
            if (span != null) spans.add(span);
        }
        spans.sort(Comparator.comparingDouble(Span::start));
        var merged = new ArrayList<Span>();
        for (Span span : spans) {
            if (merged.isEmpty() || span.start() > merged.get(merged.size() - 1).end()) merged.add(span);
            else {
                Span previous = merged.remove(merged.size() - 1);
                merged.add(new Span(previous.start(), Math.max(previous.end(), span.end()), previous.group()));
            }
        }
        return merged;
    }

    private static Span interval(AABB box, Vec3 origin, Vec3 direction, String group) {
        double near = 0, far = Double.POSITIVE_INFINITY;
        double[] p = {origin.x, origin.y, origin.z}, d = {direction.x, direction.y, direction.z};
        double[] min = {box.minX, box.minY, box.minZ}, max = {box.maxX, box.maxY, box.maxZ};
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1e-12) { if (p[i] < min[i] || p[i] > max[i]) return null; }
            else {
                double a = (min[i] - p[i]) / d[i], b = (max[i] - p[i]) / d[i];
                near = Math.max(near, Math.min(a, b));
                far = Math.min(far, Math.max(a, b));
            }
        }
        return far > near && Double.isFinite(far) ? new Span(near, far, group) : null;
    }

    static Vec3 entryNormal(AABB box, Vec3 at) {
        double[] distances = {Math.abs(at.x - box.minX), Math.abs(at.x - box.maxX), Math.abs(at.y - box.minY),
                Math.abs(at.y - box.maxY), Math.abs(at.z - box.minZ), Math.abs(at.z - box.maxZ)};
        int index = 0;
        for (int i = 1; i < distances.length; i++) if (distances[i] < distances[index]) index = i;
        return switch (index) {
            case 0 -> new Vec3(-1, 0, 0); case 1 -> new Vec3(1, 0, 0); case 2 -> new Vec3(0, -1, 0);
            case 3 -> new Vec3(0, 1, 0); case 4 -> new Vec3(0, 0, -1); default -> new Vec3(0, 0, 1);
        };
    }
}
