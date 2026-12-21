package me.mss1r.axiomata.mixin.client;

import dev.architectury.platform.Platform;
import me.mss1r.axiomata.blueprint.block.DrawingTableBlock;
import net.minecraft.client.renderer.block.model.multipart.Selector;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

@Mixin(Selector.class)
abstract class DrawingTableModelMixin {
    @Inject(method = "getPredicate", at = @At("RETURN"), cancellable = true)
    private void axiomata$deskSupplies(StateDefinition<Block, BlockState> states,
                                        CallbackInfoReturnable<Predicate<BlockState>> cir) {
        if (!(states.getOwner() instanceof DrawingTableBlock) || Platform.isModLoaded("diegesis")) return;

        // Only Diegesis can move the roll. Other clients see both the spare roll and the open sheet.
        var part = cir.getReturnValue();
        cir.setReturnValue(state -> {
            var desk = state.setValue(DrawingTableBlock.INK, true);
            return part.test(desk.setValue(DrawingTableBlock.PAPER, DrawingTableBlock.Paper.FLAT))
                    || part.test(desk.setValue(DrawingTableBlock.PAPER, DrawingTableBlock.Paper.ROLLED));
        });
    }
}
