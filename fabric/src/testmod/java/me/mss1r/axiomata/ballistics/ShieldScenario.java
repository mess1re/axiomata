package me.mss1r.axiomata.ballistics;

import java.util.Optional;
import me.mss1r.axiomata.ballistics.impact.LayeredImpact;
import me.mss1r.axiomata.ballistics.profile.ProjectilePhysicsProfile.DirectHit;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class ShieldScenario {
    public static void check(GameTestHelper helper) {
        check(helper, .01, false);
        check(helper, .001, false);
        check(helper, .001, true);
        helper.succeed();
    }

    private static void check(GameTestHelper helper, double area, boolean rear) {
        var player = new Player(helper.getLevel(), net.minecraft.core.BlockPos.ZERO, 0,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "ShieldTest")) {
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isCreative() { return false; }
        };
        var stack = new ItemStack(Items.SHIELD);
        player.setItemInHand(InteractionHand.OFF_HAND, stack);
        player.startUsingItem(InteractionHand.OFF_HAND);
        helper.assertTrue(!player.isBlocking(), "Raised shield too early");
        for (int tick = 0; tick < 6; tick++) player.tick();
        helper.assertTrue(player.isBlocking(), "Shield never raised");
        var arrow = new Arrow(EntityType.ARROW, helper.getLevel());
        var view = player.getViewVector(1);
        arrow.setPos(player.position().add(view.scale(rear ? -2 : 2)));
        var direct = new DirectHit(Optional.empty(), 0, DirectHit.DEFAULT.damageType(), Optional.empty(), true);
        var source = new DirectImpactSource(player.damageSources().arrow(arrow, null), player,
                new LayeredImpact.Shot(1, area), view.scale(rear ? 200 : -200), direct);
        float start = player.getHealth();
        player.hurt(source, 10);
        if (rear) {
            helper.assertTrue(source.contact() == null && player.getHealth() < start && stack.getDamageValue() == 0,
                    "Back hit wore the shield or lost its damage");
            return;
        }
        helper.assertTrue(source.contact() != null, "Missed shield contact");
        helper.assertTrue(stack.getDamageValue() == 11, "Shield wear: " + stack.getDamageValue());
        float lost = start - player.getHealth();
        if (area == .01) {
            helper.assertTrue(source.contact().exitSpeed() == 0 && lost == 0, "Full block leaked damage");
        } else {
            helper.assertTrue(lost > 0 && lost < 10 && Math.abs(lost - source.remainingDamage(10)) < .001,
                    "Expected " + source.remainingDamage(10) + ", got " + lost);
        }
        source.finishBlock();
        helper.assertTrue(player.getCooldowns().isOnCooldown(Items.SHIELD), "No cooldown");
    }
}
