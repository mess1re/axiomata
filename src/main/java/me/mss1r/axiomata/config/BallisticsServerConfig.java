package me.mss1r.axiomata.config;

import me.mss1r.axiomata.Axiomata;
//? if <1.21 {
/*import net.minecraftforge.common.ForgeConfigSpec;
*///?} else {
import net.neoforged.neoforge.common.ModConfigSpec;
//?}

public final class BallisticsServerConfig {
    //? if <1.21 {
    /*public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.BooleanValue SHOW_BLOCK_DAMAGE;
    *///?} else {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue SHOW_BLOCK_DAMAGE;
    //?}
    static {
        //? if <1.21 {
        /*ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        *///?} else {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        //?}
        builder.defineInRange("configVersion", Axiomata.CONFIG_FORMAT_VERSION, 1, Integer.MAX_VALUE);
        builder.push("blockDamage");
        SHOW_BLOCK_DAMAGE = builder.comment("Send structural crack overlays to clients.",
                "Disabling clears existing overlays; damage still accumulates and blocks still break.",
                "Does not affect normal block mining. Clients can also hide these overlays locally.")
                .define("showBlockDamage", true);
        builder.pop();
        SPEC = builder.build();
    }
    private BallisticsServerConfig() {}
    public static boolean showBlockDamage() { return SHOW_BLOCK_DAMAGE.get(); }
}
