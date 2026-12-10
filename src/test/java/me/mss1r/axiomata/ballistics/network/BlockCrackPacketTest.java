package me.mss1r.axiomata.ballistics.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;
import me.mss1r.axiomata.ResourceIds;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BlockCrackPacketTest {
    @Test void preservesDimensionPositionAndDisplayOrClearOperations() {
        for (int stage : new int[]{0, 9, -1, -2}) {
            var packet = new BlockCrackS2CPacket(ResourceIds.id("test", "dimension"), new BlockPos(-40, 100, 800), stage);
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                BlockCrackS2CPacket.encode(packet, buffer);
                assertEquals(packet, BlockCrackS2CPacket.decode(buffer));
                assertEquals(0, buffer.readableBytes());
            } finally { buffer.release(); }
        }
    }
}
