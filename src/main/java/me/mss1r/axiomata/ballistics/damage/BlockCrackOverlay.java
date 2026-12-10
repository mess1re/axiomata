package me.mss1r.axiomata.ballistics.damage;

import net.minecraft.core.BlockPos;
import me.mss1r.axiomata.ballistics.network.BlockCrackS2CPacket;
import me.mss1r.axiomata.config.BallisticsServerConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Sends block crack overlays to nearby players. */
final class BlockCrackOverlay {
    private static final double RANGE = 64.0D;

    private BlockCrackOverlay() {
    }

    static void show(ServerLevel level, BlockPos pos, float progress) {
        if (BallisticsServerConfig.showBlockDamage()) send(level, pos, Math.min(9, (int) (progress * 10.0F)));
    }

    static void clear(ServerLevel level, BlockPos pos) {
        if (BallisticsServerConfig.showBlockDamage()) send(level, pos, -1);
    }

    static void reset(ServerLevel level) {
        var packet = new BlockCrackS2CPacket(level.dimension().location(), BlockPos.ZERO, -2);
        for (ServerPlayer player : level.players()) BlockCrackS2CPacket.send(player, packet);
    }

    private static void send(ServerLevel level, BlockPos pos, int stage) {
        var packet = new BlockCrackS2CPacket(level.dimension().location(), pos, stage);
        for (ServerPlayer player : level.players()) {
            if (player.blockPosition().closerThan(pos, RANGE)) {
                BlockCrackS2CPacket.send(player, packet);
            }
        }
    }
}
