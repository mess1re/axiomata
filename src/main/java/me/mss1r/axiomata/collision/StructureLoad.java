package me.mss1r.axiomata.collision;

import com.mojang.serialization.Codec;
import dev.architectury.event.events.common.LifecycleEvent;
import dev.architectury.registry.ReloadListenerRegistry;
import me.mss1r.axiomata.ResourceIds;
import me.mss1r.axiomata.data.profile.JsonProfileReloadListener;
import me.mss1r.axiomata.data.profile.ProfileCatalog;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.entity.Entity;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Optional;

/** Server-side static load, in kg. Each reachable load counts once, including mounted cargo. */
public final class StructureLoad {
    private static final ProfileCatalog<Double> MASSES = new ProfileCatalog<>(0.0);

    private StructureLoad() {}

    public static void initialize() {
        ReloadListenerRegistry.register(PackType.SERVER_DATA, new JsonProfileReloadListener<>(
                "definitions/entity_masses", "entity masses", Codec.DOUBLE.fieldOf("mass_kg").codec(),
                kg -> Double.isFinite(kg) && kg >= 0 ? Optional.empty() : Optional.of("Invalid mass_kg"),
                MASSES), ResourceIds.id("axiomata", "entity_masses"));
        LifecycleEvent.SERVER_STOPPED.register(server -> MASSES.reset());
    }

    public static <T extends Entity & CollidableStructure> double supportedMassKg(T root) {
        var seen = new HashSet<Entity>();
        var queue = new ArrayDeque<Entity>();
        seen.add(root);
        queue.add(root);
        double total = 0;
        while (!queue.isEmpty()) {
            Entity parent = queue.remove();
            if (parent != root) total += MASSES.forEntity(parent.getType());
            for (Entity passenger : parent.getPassengers()) {
                if (passenger.isAlive() && seen.add(passenger)) queue.add(passenger);
            }
            if (!(parent instanceof CollidableStructure structure)) continue;
            var solid = StructureGeometry.solid(structure);
            var bounds = StructureCollisionResolver.worldBounds(structure, solid);
            if (bounds == null) continue;
            for (var candidate : StructureCollisionRegistry.structuresNear(parent, bounds.inflate(.03), .03)) {
                if (!(candidate instanceof Entity load) || seen.contains(load) || !load.isAlive()
                        || load.isPassenger() || load.noPhysics) continue;
                if (StructureCollisionResolver.supportingGroup(structure.collisionTransform(), solid,
                        candidate.collisionTransform(), StructureGeometry.supportContact(candidate), .03) != null) {
                    seen.add(load);
                    queue.add(load);
                }
            }
        }
        return total;
    }
}
