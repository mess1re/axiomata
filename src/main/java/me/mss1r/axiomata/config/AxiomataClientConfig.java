package me.mss1r.axiomata.config;

import me.mss1r.axiomata.Axiomata;
//? if <1.21 {
/*import net.minecraftforge.common.ForgeConfigSpec;
*///?} else {
import net.neoforged.neoforge.common.ModConfigSpec;
//?}

public final class AxiomataClientConfig {
    //? if <1.21 {
    /*public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.BooleanValue SHOW_UPDATE_NOTICE;
    private static final ForgeConfigSpec.BooleanValue SHOW_BLOCK_DAMAGE;
    *///?} else {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue SHOW_UPDATE_NOTICE;
    private static final ModConfigSpec.BooleanValue SHOW_BLOCK_DAMAGE;
    //?}

    static {
        //? if <1.21 {
        /*ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        *///?} else {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        //?}
        builder.comment("Config layout version, not the mod version. Leave this unchanged.",
                        "Adding settings does not change the layout version.")
                .defineInRange("configVersion", Axiomata.CONFIG_FORMAT_VERSION, 1, Integer.MAX_VALUE);
        builder.push("updates");
        SHOW_UPDATE_NOTICE = builder
                .comment("Show a download link in chat once per game launch when a newer version is available.",
                        "The loader checks for updates; this only controls the chat message.")
                .define("showNotice", true);
        builder.pop();
        builder.push("blockDamage");
        SHOW_BLOCK_DAMAGE = builder.comment("Show structural cracks from Axiomata impacts on this client.",
                "Does not hide normal block mining or change damage and destruction.",
                "The server can disable structural crack overlays for everyone.").define("showBlockDamage", true);
        builder.pop();
        SPEC = builder.build();
    }

    private AxiomataClientConfig() {
    }

    public static boolean showBlockDamage() {
        return SHOW_BLOCK_DAMAGE.get();
    }

    public static boolean showUpdateNotice() {
        return SHOW_UPDATE_NOTICE.get();
    }
}
