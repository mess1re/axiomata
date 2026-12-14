package me.mss1r.axiomata.ballistics.impact;

import java.util.List;

public record ShieldContact(double exitSpeed, double impulse, double absorbed, boolean embedded) {
    public static ShieldContact resolve(LayeredImpact.Shot shot, double speed, double targetSpeed,
                                        BackedImpact.Facing shield) {
        var result = LayeredImpact.resolve(shot, speed, shield.massKg(), targetSpeed, List.of(shield.layer()));
        double exit = result.passedThrough() ? Math.max(0, result.projectileVelocityMps()) : 0;
        double ratio = speed > 0 ? Math.min(1, exit / speed) : 0;
        return new ShieldContact(exit, result.impulseNs(), 1 - ratio * ratio, result.embedded(shot));
    }
}
