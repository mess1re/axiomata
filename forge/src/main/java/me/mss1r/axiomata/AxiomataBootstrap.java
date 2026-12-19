package me.mss1r.axiomata;

import me.mss1r.axiomata.blueprint.BlueprintModule;
import me.mss1r.axiomata.ballistics.BallisticsModule;
import me.mss1r.axiomata.collision.CollisionModule;
import me.mss1r.axiomata.config.AxiomataClientConfig;
import me.mss1r.axiomata.client.UpdateNotifier;
import dev.architectury.utils.Env;
import dev.architectury.utils.EnvExecutor;
import dev.architectury.platform.forge.EventBuses;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Axiomata.MOD_ID)
public final class AxiomataBootstrap {
    public AxiomataBootstrap() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        EventBuses.registerModEventBus(Axiomata.MOD_ID, modEventBus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, AxiomataClientConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER,
                me.mss1r.axiomata.config.BallisticsServerConfig.SPEC, "axiomata-ballistics-server.toml");
        BlueprintModule.initialize(modEventBus, net.minecraftforge.common.MinecraftForge.EVENT_BUS);
        CollisionModule.initialize();
        BallisticsModule.initialize(modEventBus, net.minecraftforge.common.MinecraftForge.EVENT_BUS);
        initializeUpdateNotices();
    }

    private static void initializeUpdateNotices() {
        EnvExecutor.runInEnv(Env.CLIENT, () -> () -> UpdateNotifier.register(Axiomata.MOD_ID, 1713796, AxiomataClientConfig::showUpdateNotice));
    }
}

