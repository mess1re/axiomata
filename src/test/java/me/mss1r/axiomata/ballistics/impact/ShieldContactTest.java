package me.mss1r.axiomata.ballistics.impact;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShieldContactTest {
    @Test void armorOnlyReturnsWhatItAbsorbed() {
        assertEquals(10, DirectDamage.afterArmor(30, 10, 0));
        assertEquals(20, DirectDamage.afterArmor(30, 10, .5));
        assertEquals(30, DirectDamage.afterArmor(30, 10, 1));
        assertEquals(31, DirectDamage.afterArmor(30, 31, 1));
    }

    @Test void sameShotCanStopLodgeOrExit() {
        var shot = new LayeredImpact.Shot(1, .01);
        var shield = new BackedImpact.Facing(10, 1, new LayeredImpact.Layer(1, new Penetration.Material(10000, 1)));
        var shallow = ShieldContact.resolve(shot, 1, 0, shield);
        assertFalse(shallow.embedded());
        assertEquals(1, shallow.absorbed());
        assertTrue(ShieldContact.resolve(shot, 6, 0, shield).embedded());
        var through = ShieldContact.resolve(shot, 30, 0, shield);
        assertTrue(through.exitSpeed() > 0 && through.exitSpeed() < 30);
        assertEquals(1 - Math.pow(through.exitSpeed() / 30, 2), through.absorbed(), 1e-6);
    }
}
