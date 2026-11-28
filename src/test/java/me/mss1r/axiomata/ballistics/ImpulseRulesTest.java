package me.mss1r.axiomata.ballistics;

import me.mss1r.axiomata.ballistics.profile.ImpulseRules;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ImpulseRulesTest {
    private final ImpulseRules rules = ImpulseRules.DEFAULT;

    @Test void lightAndSlowShotsDoNotProduceASurfaceWave() {
        assertEquals(0, rules.surfaceRadius(.5 * .03 * 400 * 400, .03 * 400));
        assertEquals(0, rules.surfaceRadius(.5 * 8 * 10 * 10, 8 * 10));
        assertTrue(rules.surfaceRadius(.5 * 8 * 220 * 220, 8 * 220) > 2);
    }

    @Test void crowdedImpactsShareOneEnergyBudget() {
        double energy = 1000, mass = 70, weight = .8;
        double speed = rules.velocityChange(energy, weight, 20 * weight, mass);
        assertTrue(20 * .5 * mass * speed * speed <= energy + 1e-8);
        assertTrue(speed < rules.velocityChange(energy, weight, weight, mass));
    }

    @Test void massExposureAndCapsLimitMotion() {
        assertTrue(rules.velocityChange(1000, .5, 1, 35) > rules.velocityChange(1000, .5, 1, 140));
        assertEquals(0, rules.velocityChange(1000, 0, 1, 70));
        assertEquals(rules.maximumVelocityChangeMps(), rules.velocityChange(1e12, 1, 1, 1));
        assertEquals(rules.maximumRadiusM(), rules.radius(1e12));
    }
}
