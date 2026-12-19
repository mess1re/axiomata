package me.mss1r.axiomata.ballistics.particle;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

public enum ImpactSurface {
    STONE(1f, 78), WOOD(.72f, 52), SOIL(1.05f, 72), SAND(1.2f, 96),
    METAL(.26f, 18), SNOW(.95f, 48), GLASS(.32f, 22);

    public final float spread;
    public final int duration;

    ImpactSurface(float spread, int duration) {
        this.spread = spread;
        this.duration = duration;
    }
    public static ImpactSurface of(BlockState block) {
        SoundType sound = block.getSoundType();
        if (sound == SoundType.GLASS) return ImpactSurface.GLASS;
        if (sound == SoundType.SNOW || sound == SoundType.POWDER_SNOW) return ImpactSurface.SNOW;
        if (sound == SoundType.SAND || block.is(BlockTags.SAND)) return ImpactSurface.SAND;
        if (sound == SoundType.METAL || sound == SoundType.COPPER || sound == SoundType.ANVIL
                || sound == SoundType.NETHERITE_BLOCK) return ImpactSurface.METAL;
        if (sound == SoundType.GRAVEL || sound == SoundType.GRASS || sound == SoundType.MUD
                || sound == SoundType.ROOTED_DIRT || block.is(BlockTags.DIRT)) return ImpactSurface.SOIL;
        if (sound == SoundType.WOOD || sound == SoundType.CHERRY_WOOD || sound == SoundType.BAMBOO_WOOD
                || block.is(BlockTags.PLANKS) || block.is(BlockTags.LOGS)) return ImpactSurface.WOOD;
        // Some modded soils supply their own sound and only tag the harvesting tool.
        if (block.is(BlockTags.MINEABLE_WITH_SHOVEL)) return ImpactSurface.SOIL;
        return ImpactSurface.STONE;
    }
}
