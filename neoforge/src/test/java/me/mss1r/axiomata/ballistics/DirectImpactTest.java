package me.mss1r.axiomata.ballistics;

import java.util.Optional;
import me.mss1r.axiomata.ballistics.impact.LayeredImpact;
import me.mss1r.axiomata.ballistics.profile.ProjectilePhysicsProfile.DirectHit;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DirectImpactTest {
    private static class Victim extends Zombie {
        Victim() { super(EntityType.ZOMBIE, mock(ServerLevel.class)); }
        float wear;
        @Override protected void hurtArmor(DamageSource source, float amount) { wear = amount; }
        float armor(DamageSource source) { return getDamageAfterArmorAbsorb(source, 10); }
    }

    @Test void realBlockEventKeepsWearAndOnlyDisablesTheActiveStack() {
        var victim = mock(net.minecraft.world.entity.LivingEntity.class);
        var shield = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHIELD);
        when(victim.isBlocking()).thenReturn(true);
        when(victim.getUseItem()).thenReturn(shield);
        when(victim.getDeltaMovement()).thenReturn(Vec3.ZERO);
        when(victim.getViewVector(1)).thenReturn(new Vec3(0, 0, 1));
        when(victim.level()).thenReturn(mock(ServerLevel.class));
        var profile = new DirectHit(Optional.empty(), 0, DirectHit.DEFAULT.damageType(), Optional.empty(), true);
        var source = new DirectImpactSource(new DamageSource(Holder.direct(new DamageType("test", 0))),
                victim, new LayeredImpact.Shot(1, .01), new Vec3(0, 0, -10), profile);
        var container = new net.neoforged.neoforge.common.damagesource.DamageContainer(source, 12);
        var event = new net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent(victim, container, true);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event);
        assertNotNull(source.contact());
        assertEquals(12, event.shieldDamage());
        assertEquals(12, event.getBlockedDamage());
        source.finishBlock();
        verify(victim).stopUsingItem();
        assertEquals(0, shield.getDamageValue());
        assertEquals(1, shield.getCount());
    }

    @Test void piercingReturnsOnlyTheArmorReductionAndDoesNotInflateWear() {
        var victim = new Victim();
        victim.getAttribute(Attributes.ARMOR).setBaseValue(20);
        var vanilla = new DamageSource(Holder.direct(new DamageType("test", 0)));
        float base = victim.armor(vanilla);
        assertTrue(base < 10);
        var profile = new DirectHit(Optional.empty(), .5, DirectHit.DEFAULT.damageType(), Optional.empty());
        var source = new DirectImpactSource(vanilla, victim, new LayeredImpact.Shot(1, .01), Vec3.ZERO, profile);
        assertEquals((10 + base) / 2, victim.armor(source), .0001);
        assertEquals(10, victim.wear);
    }
}
