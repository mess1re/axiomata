package me.mss1r.axiomata.ballistics.api;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** A permission query, not a notification. A block can be checked more than once per impact. */
public final class BlockDamagePolicy {
    private BlockDamagePolicy() {}

    /**
     * DEFAULT keeps the configured terrain rule. DENY wins over any ALLOW.
     * ALLOW skips the hand-break check, but cannot override NEVER or cancel a placement veto.
     */
    public enum Decision { DEFAULT, ALLOW, DENY }
    /** Player includes offline profiles. A direct contact can have a machine but no projectile. */
    public record Context(ServerLevel level, BlockPos pos, BlockState state, @Nullable Player player,
                          @Nullable Entity direct, @Nullable Entity operator, @Nullable Entity machine) {}
    @FunctionalInterface
    public interface Rule { Decision check(Context context); }

    private static final List<Rule> rules = new CopyOnWriteArrayList<>();

    public static void register(Rule rule) { rules.add(java.util.Objects.requireNonNull(rule)); }

    public static boolean hasRules() { return !rules.isEmpty(); }

    public static Decision query(Context context) {
        Decision result = Decision.DEFAULT;
        for (var rule : rules) {
            var next = rule.check(context);
            if (next == Decision.DENY) return next;
            if (next == Decision.ALLOW) result = next;
        }
        return result;
    }
}
