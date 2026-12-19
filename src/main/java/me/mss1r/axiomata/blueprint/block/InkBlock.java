package me.mss1r.axiomata.blueprint.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.BlockGetter;

public class InkBlock extends Block {
    private static final VoxelShape SHAPE =
            Shapes.or(Inkwell.SHAPE, Block.box(7, 2.5, 7, 9, 3.25, 9));

    public InkBlock() {
        super(Properties.of().strength(1.5F, 6.0F).mapColor(MapColor.COLOR_BLACK));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
