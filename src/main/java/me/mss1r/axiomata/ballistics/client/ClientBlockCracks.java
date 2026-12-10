package me.mss1r.axiomata.ballistics.client;

import dev.architectury.event.events.client.ClientTickEvent;
import dev.architectury.event.events.client.ClientPlayerEvent;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps;
import java.util.SortedSet;
import java.util.TreeSet;
import me.mss1r.axiomata.config.AxiomataClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.BlockDestructionProgress;

/** Own overlays never enter vanilla's breaker-id map, so hiding them cannot hide player mining. */
public final class ClientBlockCracks {
    public static final int CLEAR_ALL = -2;
    private static final long EXPIRY_TICKS = 400;
    private static final Long2ObjectMap<Crack> CRACKS = new Long2ObjectOpenHashMap<>();
    private static ClientLevel level;

    public record Crack(SortedSet<BlockDestructionProgress> progress, long updated) {}
    private ClientBlockCracks() {}

    public static void register() {
        ClientTickEvent.CLIENT_POST.register(client -> tick(client.level));
        ClientPlayerEvent.CLIENT_PLAYER_QUIT.register(player -> clear());
    }
    public static void receive(ResourceLocation dimension, BlockPos pos, int stage) {
        ClientLevel current = Minecraft.getInstance().level;
        if (current == null || !current.dimension().location().equals(dimension)) return;
        if (level != current) { clear(); level = current; }
        if (stage == CLEAR_ALL) { CRACKS.clear(); return; }
        if (stage == -1) { CRACKS.remove(pos.asLong()); return; }
        if (stage < 0 || stage > 9) return;
        BlockDestructionProgress overlay = new BlockDestructionProgress(0, pos.immutable());
        overlay.setProgress(stage);
        SortedSet<BlockDestructionProgress> progress = new TreeSet<>();
        progress.add(overlay);
        CRACKS.put(pos.asLong(), new Crack(progress, current.getGameTime()));
    }
    static void tick(ClientLevel current) {
        if (level != current) { clear(); return; }
        if (current == null) return;
        long now = current.getGameTime();
        CRACKS.values().removeIf(crack -> now - crack.updated() > EXPIRY_TICKS);
    }
    public static Long2ObjectMap<Crack> visibleProgress() {
        return level == Minecraft.getInstance().level && AxiomataClientConfig.showBlockDamage()
                ? CRACKS : Long2ObjectMaps.emptyMap();
    }
    static void clear() { CRACKS.clear(); level = null; }
}
