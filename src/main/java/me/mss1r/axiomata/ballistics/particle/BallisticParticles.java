package me.mss1r.axiomata.ballistics.particle;

import me.mss1r.axiomata.Axiomata;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
//? if <1.21 {
/*import com.mojang.serialization.Codec;
*///?} else {
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
//?}
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;

public final class BallisticParticles {
    private static final DeferredRegister<ParticleType<?>> TYPES =
            DeferredRegister.create(Axiomata.MOD_ID, Registries.PARTICLE_TYPE);

    public static final RegistrySupplier<SimpleParticleType> SMOKE = simple("smoke");
    public static final RegistrySupplier<SimpleParticleType> SMOKE_BURST = simple("smoke_burst");
    public static final RegistrySupplier<SimpleParticleType> MUZZLE_PLUME = simple("muzzle_plume");
    public static final RegistrySupplier<SimpleParticleType> VOLLEY_SMOKE = simple("volley_smoke");
    public static final RegistrySupplier<ParticleType<BlockParticleOption>> FRAGMENT =
            TYPES.register("fragment", BallisticParticles::blockParticle);
    public static final RegistrySupplier<ParticleType<BlockParticleOption>> IMPACT_DUST =
            TYPES.register("impact_dust", BallisticParticles::blockParticle);
    public static final RegistrySupplier<ParticleType<BlockParticleOption>> RICOCHET_DUST =
            TYPES.register("ricochet_dust", BallisticParticles::blockParticle);

    private BallisticParticles() {}

    private static RegistrySupplier<SimpleParticleType> simple(String name) {
        return TYPES.register(name, () -> new SimpleParticleType(false) {});
    }

    private static ParticleType<BlockParticleOption> blockParticle() {
        //? if <1.21 {
        /*return new BlockOptionType();
        *///?} else {
        return new ParticleType<BlockParticleOption>(false) {
            @Override
            public MapCodec<BlockParticleOption> codec() {
                return BlockParticleOption.codec(this);
            }

            @Override
            public StreamCodec<? super RegistryFriendlyByteBuf, BlockParticleOption> streamCodec() {
                return BlockParticleOption.streamCodec(this);
            }
        };
        //?}
    }

    //? if <1.21 {
    /*private static final class BlockOptionType extends ParticleType<BlockParticleOption> {
        private BlockOptionType() {
            super(false, BlockParticleOption.DESERIALIZER);
        }

        @Override
        public Codec<BlockParticleOption> codec() {
            return BlockParticleOption.codec(this);
        }
    }
    *///?}

    public static void register() {
        TYPES.register();
    }
}
