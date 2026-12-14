package me.mss1r.axiomata.ballistics.damage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import me.mss1r.axiomata.ballistics.network.BlockCrackS2CPacket;
import me.mss1r.axiomata.config.BallisticsServerConfig;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StructuralCrackVisibilityTest {
    @BeforeAll static void bootstrap() { SharedConstants.tryDetectVersion(); Bootstrap.bootStrap(); }
    @Test void serverSwitchClearsOverlaysWithoutErasingDamageOrChangingBreakThreshold() {
        var level = mock(ServerLevel.class);
        var storage = mock(DimensionDataStorage.class);
        var player = mock(ServerPlayer.class);
        when(player.blockPosition()).thenReturn(BlockPos.ZERO);
        when(level.players()).thenReturn(java.util.List.of(player));
        when(level.dimension()).thenReturn(Level.OVERWORLD);
        when(level.getDataStorage()).thenReturn(storage);
        when(level.getBlockState(any(BlockPos.class))).thenReturn(Blocks.STONE.defaultBlockState());
        when(level.isLoaded(any(BlockPos.class))).thenReturn(true);
        var saved = new HashMap<String, SavedData>();
        //? if <1.21 {
        /*when(storage.computeIfAbsent(any(), any(), anyString())).thenAnswer(call ->
                saved.computeIfAbsent(call.getArgument(2), key -> call.<java.util.function.Supplier<SavedData>>getArgument(1).get()));
        *///?} else {
        when(storage.computeIfAbsent(any(SavedData.Factory.class), anyString())).thenAnswer(call ->
                saved.computeIfAbsent(call.getArgument(1), key -> ((SavedData.Factory<?>) call.getArgument(0)).constructor().get()));
        //?}
        var enabled = new AtomicBoolean(false);
        var sent = new ArrayList<BlockCrackS2CPacket>();
        try (var config = mockStatic(BallisticsServerConfig.class); var network = mockStatic(BlockCrackS2CPacket.class)) {
            config.when(BallisticsServerConfig::showBlockDamage).thenAnswer(call -> enabled.get());
            network.when(() -> BlockCrackS2CPacket.send(eq(player), any(BlockCrackS2CPacket.class))).thenAnswer(call -> {
                sent.add((BlockCrackS2CPacket) call.getArgument(1)); return null;
            });
            var pos = BlockPos.ZERO;
            assertEquals(StructuralDamageSystem.ImpactResult.ACCUMULATED, StructuralDamageSystem.applyImpact(level, pos, .25F, 1));
            assertTrue(sent.isEmpty());
            StructuralDamageSystem.tick(level);
            assertEquals(java.util.List.of(-2), sent.stream().map(BlockCrackS2CPacket::stage).toList());
            sent.clear();
            StructuralDamageSystem.applyImpact(level, pos, .25F, 1);
            StructuralDamageSystem.tick(level);
            assertTrue(sent.isEmpty());
            assertEquals(.5F, StructuralDamageSystem.progress(level, pos, Blocks.STONE.defaultBlockState()));
            enabled.set(true);
            StructuralDamageSystem.tick(level);
            assertEquals(java.util.List.of(-2, 5), sent.stream().map(BlockCrackS2CPacket::stage).toList());
            sent.clear();
            enabled.set(false);
            StructuralDamageSystem.tick(level);
            assertEquals(java.util.List.of(-2), sent.stream().map(BlockCrackS2CPacket::stage).toList());
            sent.clear();
            assertEquals(StructuralDamageSystem.ImpactResult.BREAK_BLOCK, StructuralDamageSystem.applyImpact(level, pos, .5F, 1));
            assertTrue(sent.isEmpty());
        }
    }
}
