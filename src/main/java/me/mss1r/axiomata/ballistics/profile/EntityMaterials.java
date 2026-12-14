package me.mss1r.axiomata.ballistics.profile;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import me.mss1r.axiomata.collision.CollidableStructure;
import me.mss1r.axiomata.ballistics.StructuralImpactTarget;
import me.mss1r.axiomata.data.profile.ProfileCatalog;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class EntityMaterials {
    private EntityMaterials() {}

    record Rule(Optional<ResourceLocation> entity, Optional<ResourceLocation> tag, int priority,
                ImpactMaterialProfile material, Map<String, ImpactMaterialProfile> groups) {
        static final Codec<Rule> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.optionalFieldOf("entity").forGetter(Rule::entity),
                ResourceLocation.CODEC.optionalFieldOf("tag").forGetter(Rule::tag),
                Codec.INT.optionalFieldOf("priority", 0).forGetter(Rule::priority),
                ImpactMaterialProfile.CODEC.fieldOf("material").forGetter(Rule::material),
                Codec.unboundedMap(Codec.STRING, ImpactMaterialProfile.CODEC).optionalFieldOf("groups", Map.of())
                        .forGetter(Rule::groups)).apply(i, Rule::new));

        Optional<String> validate() {
            if (entity.isPresent() == tag.isPresent()) return Optional.of("Specify exactly one entity or tag");
            for (var group : groups.values()) {
                var error = group.validationError();
                if (error.isPresent()) return error;
            }
            return material.validationError();
        }
    }

    private record Tagged(TagKey<EntityType<?>> tag, Rule rule) {}
    private record Index(Map<ResourceLocation, Rule> exact, List<Tagged> tags) {}
    private static volatile Index index = new Index(Map.of(), List.of());
    static final ProfileCatalog<Rule> RULES = new ProfileCatalog<>(
            new Rule(Optional.empty(), Optional.empty(), 0, ImpactMaterialProfile.WOOD, Map.of()));
    static {
        RULES.onPublish(EntityMaterials::rebuild);
    }

    static void rebuild() {
        var exact = new HashMap<ResourceLocation, Rule>();
        var tags = new ArrayList<Tagged>();
        RULES.snapshot().entrySet().stream()
                .sorted(Comparator.<Map.Entry<ResourceLocation, Rule>>comparingInt(e -> e.getValue().priority())
                        .reversed().thenComparing(e -> e.getKey().toString()))
                .map(Map.Entry::getValue).forEach(rule -> {
                    rule.entity().ifPresent(id -> exact.putIfAbsent(id, rule));
                    rule.tag().ifPresent(id -> tags.add(new Tagged(TagKey.create(Registries.ENTITY_TYPE, id), rule)));
                });
        index = new Index(Map.copyOf(exact), List.copyOf(tags));
    }

    /** Tags are bound separately by the loader. Never cache their membership across reloads. */
    @Nullable
    public static ImpactMaterialProfile assigned(Entity target, String group) {
        var current = index;
        var type = target.getType();
        var rule = current.exact.get(EntityType.getKey(type));
        if (rule == null) {
            for (var candidate : current.tags) {
                if (type.is(candidate.tag)) {
                    rule = candidate.rule;
                    break;
                }
            }
        }
        return rule == null ? null : rule.groups.getOrDefault(group, rule.material);
    }

    @Nullable
    public static ImpactMaterialProfile resolve(Entity target, String group, Vec3 point) {
        var override = assigned(target, group);
        if (override != null) return override;
        if (target instanceof StructuralImpactTarget structure) return structure.impactMaterial(group, point);
        if (target instanceof CollidableStructure) return ImpactProfiles.wood();
        return null;
    }
}
