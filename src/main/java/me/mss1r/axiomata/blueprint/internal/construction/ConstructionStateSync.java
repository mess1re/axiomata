package me.mss1r.axiomata.blueprint.internal.construction;

import com.google.common.collect.MapMaker;
import me.mss1r.axiomata.blueprint.api.construction.ConstructionStatus;
import me.mss1r.axiomata.blueprint.api.construction.UnderConstruction;
import me.mss1r.axiomata.blueprint.network.NetworkHandler;
import me.mss1r.axiomata.blueprint.network.S2CConstructionStatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Keeps clients' view of every build current, so a result only stores its {@link
 * me.mss1r.axiomata.blueprint.api.construction.BuildProgress}. Players receive the state when the entity comes into
 * view and again on every change.
 */
public final class ConstructionStateSync {
    // Only the server knows which allies and integrations grant a player access to a build.
    private static final int ACCESS_CHECK_TICKS = 10;
    private static final Map<Entity, Map<ServerPlayer, Boolean>> VIEWERS = new MapMaker().weakKeys().makeMap();
    private static final Map<Entity, S2CConstructionStatePacket> RECEIVED = new MapMaker().weakKeys().makeMap();

    private ConstructionStateSync() {
    }

    public static void changed(UnderConstruction machine) {
        if (machine instanceof Entity entity && !entity.level().isClientSide()) {
            var viewers = VIEWERS.get(entity);
            if (viewers == null) return;
            var status = ConstructionStatus.of(machine.buildProgress());
            viewers.replaceAll((player, previous) -> {
                boolean allowed = !status.complete() && machine.mayWork(player);
                send(player, entity, status, allowed);
                return allowed;
            });
        }
    }

    public static void onStartTracking(ServerPlayer player, Entity target) {
        if (target instanceof UnderConstruction machine) {
            var status = ConstructionStatus.of(machine.buildProgress());
            boolean allowed = !status.complete() && machine.mayWork(player);
            VIEWERS.computeIfAbsent(target, ignored -> new WeakHashMap<>()).put(player, allowed);
            send(player, target, status, allowed);
        }
    }

    public static void onStopTracking(ServerPlayer player, Entity target) {
        if (!(target instanceof UnderConstruction)) return;
        var viewers = VIEWERS.get(target);
        if (viewers != null && viewers.remove(player) != null && viewers.isEmpty()) VIEWERS.remove(target);
    }

    // Teams, claims and operator status can change without anyone hitting the machine.
    public static void refreshAccess(MinecraftServer server) {
        if (server.getTickCount() % ACCESS_CHECK_TICKS != 0) return;
        VIEWERS.forEach((entity, viewers) -> {
            if (entity.isRemoved() || entity.getServer() != server) return;
            var machine = (UnderConstruction) entity;
            if (machine.buildProgress().complete()) return;
            viewers.replaceAll((player, previous) -> {
                boolean allowed = machine.mayWork(player);
                if (allowed != previous) {
                    send(player, entity, ConstructionStatus.of(machine.buildProgress()), allowed);
                }
                return allowed;
            });
        });
    }

    private static void send(ServerPlayer player, Entity target, ConstructionStatus status, boolean allowed) {
        NetworkHandler.sendToPlayer(player, new S2CConstructionStatePacket(target.getId(), status, allowed));
    }

    /** The server's own state, or what this client last received. */
    public static ConstructionStatus status(UnderConstruction machine) {
        if (machine instanceof Entity entity && entity.level().isClientSide()) {
            var packet = RECEIVED.get(entity);
            return packet == null ? ConstructionStatus.FINISHED : packet.status();
        }
        return ConstructionStatus.of(machine.buildProgress());
    }

    public static void receive(Entity entity, S2CConstructionStatePacket packet) {
        if (entity instanceof UnderConstruction) RECEIVED.put(entity, packet);
    }

    public static boolean mayShowPlan(Entity entity) {
        var packet = RECEIVED.get(entity);
        return packet != null && packet.mayWork();
    }
}
