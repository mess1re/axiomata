package me.mss1r.axiomata.ballistics.client;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicBoolean;
import me.mss1r.axiomata.config.AxiomataClientConfig;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.BlockDestructionProgress;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClientBlockCracksTest {
    @BeforeAll static void bootstrap() { SharedConstants.tryDetectVersion(); Bootstrap.bootStrap(); }
    @AfterEach void clear() { ClientBlockCracks.clear(); }

    @Test void hidingStructuralCracksPreservesMiningAtTheSameBlockAndCanBeReversed() {
        var client = mock(Minecraft.class);
        var level = mock(ClientLevel.class);
        client.level = level;
        when(level.dimension()).thenReturn(Level.OVERWORLD);
        var visible = new AtomicBoolean(true);
        try (var minecraft = mockStatic(Minecraft.class); var config = mockStatic(AxiomataClientConfig.class)) {
            minecraft.when(Minecraft::getInstance).thenReturn(client);
            config.when(AxiomataClientConfig::showBlockDamage).thenAnswer(call -> visible.get());
            BlockPos pos = new BlockPos(12, 64, -8);
            var mining = new BlockDestructionProgress(123, pos);
            mining.setProgress(3);
            SortedSet<BlockDestructionProgress> miningStages = new TreeSet<>();
            miningStages.add(mining);
            var vanilla = new Long2ObjectOpenHashMap<SortedSet<BlockDestructionProgress>>();
            vanilla.put(pos.asLong(), miningStages);
            ClientBlockCracks.receive(Level.OVERWORLD.location(), pos, 8);
            var cache = new CrackRenderCache();
            assertEquals(8, cache.prepare(vanilla, null, net.minecraft.world.phys.Vec3.ZERO)
                    .get(pos.asLong()).last().getProgress());
            assertEquals(3, vanilla.get(pos.asLong()).last().getProgress());
            visible.set(false);
            assertSame(miningStages, cache.prepare(vanilla, null, net.minecraft.world.phys.Vec3.ZERO).get(pos.asLong()));
            visible.set(true);
            assertEquals(8, cache.prepare(vanilla, null, net.minecraft.world.phys.Vec3.ZERO)
                    .get(pos.asLong()).last().getProgress());
            ClientBlockCracks.receive(Level.OVERWORLD.location(), BlockPos.ZERO, -2);
            assertSame(miningStages, cache.prepare(vanilla, null, net.minecraft.world.phys.Vec3.ZERO).get(pos.asLong()));
            assertEquals(123, miningStages.first().getId());
        }
    }

    @Test void rendersWithoutAnyVanillaMiningAndClearsOnWorldChangeOrTimeout() {
        var client = mock(Minecraft.class);
        var level = mock(ClientLevel.class);
        client.level = level;
        when(level.dimension()).thenReturn(Level.OVERWORLD);
        try (var minecraft = mockStatic(Minecraft.class); var config = mockStatic(AxiomataClientConfig.class)) {
            minecraft.when(Minecraft::getInstance).thenReturn(client);
            config.when(AxiomataClientConfig::showBlockDamage).thenReturn(true);
            ClientBlockCracks.receive(Level.NETHER.location(), BlockPos.ZERO, 7);
            assertTrue(ClientBlockCracks.visibleProgress().isEmpty());
            ClientBlockCracks.receive(Level.OVERWORLD.location(), BlockPos.ZERO, 5);
            var cache = new CrackRenderCache();
            assertEquals(5, cache.prepare(new Long2ObjectOpenHashMap<>(), null, net.minecraft.world.phys.Vec3.ZERO)
                    .get(0L).last().getProgress());
            when(level.getGameTime()).thenReturn(401L);
            ClientBlockCracks.tick(level);
            assertTrue(ClientBlockCracks.visibleProgress().isEmpty());
            ClientBlockCracks.receive(Level.OVERWORLD.location(), BlockPos.ZERO, 5);
            ClientBlockCracks.tick(mock(ClientLevel.class));
            assertTrue(ClientBlockCracks.visibleProgress().isEmpty());
            ClientBlockCracks.tick(null);
        }
    }
}
