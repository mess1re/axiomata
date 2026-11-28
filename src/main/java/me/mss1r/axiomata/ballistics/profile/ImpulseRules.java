package me.mss1r.axiomata.ballistics.profile;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;

/** Gameplay coupling of an impact's energy into nearby bodies. SI units, except dimensionless energy shares. */
public record ImpulseRules(double minimumSurfaceEnergyJ, double minimumSurfaceMomentumNs,
                           double surfaceEnergyShare, double blastEnergyShare,
                           double referenceEnergyJ, double referenceRadiusM, double maximumRadiusM,
                           double maximumVelocityChangeMps, double reactionThresholdMps) {
    public static final ImpulseRules DEFAULT = new ImpulseRules(10_000, 100, .01, .04,
            200_000, 3, 8, 12, 3);
    public static final Codec<ImpulseRules> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.optionalFieldOf("minimumSurfaceEnergyJ", DEFAULT.minimumSurfaceEnergyJ).forGetter(ImpulseRules::minimumSurfaceEnergyJ),
            Codec.DOUBLE.optionalFieldOf("minimumSurfaceMomentumNs", DEFAULT.minimumSurfaceMomentumNs).forGetter(ImpulseRules::minimumSurfaceMomentumNs),
            Codec.DOUBLE.optionalFieldOf("surfaceEnergyShare", DEFAULT.surfaceEnergyShare).forGetter(ImpulseRules::surfaceEnergyShare),
            Codec.DOUBLE.optionalFieldOf("blastEnergyShare", DEFAULT.blastEnergyShare).forGetter(ImpulseRules::blastEnergyShare),
            Codec.DOUBLE.optionalFieldOf("referenceEnergyJ", DEFAULT.referenceEnergyJ).forGetter(ImpulseRules::referenceEnergyJ),
            Codec.DOUBLE.optionalFieldOf("referenceRadiusM", DEFAULT.referenceRadiusM).forGetter(ImpulseRules::referenceRadiusM),
            Codec.DOUBLE.optionalFieldOf("maximumRadiusM", DEFAULT.maximumRadiusM).forGetter(ImpulseRules::maximumRadiusM),
            Codec.DOUBLE.optionalFieldOf("maximumVelocityChangeMps", DEFAULT.maximumVelocityChangeMps).forGetter(ImpulseRules::maximumVelocityChangeMps),
            Codec.DOUBLE.optionalFieldOf("reactionThresholdMps", DEFAULT.reactionThresholdMps).forGetter(ImpulseRules::reactionThresholdMps)
    ).apply(i, ImpulseRules::new));

    public Optional<String> validationError() {
        for (double v : new double[]{minimumSurfaceEnergyJ, minimumSurfaceMomentumNs, referenceEnergyJ,
                referenceRadiusM, maximumRadiusM, maximumVelocityChangeMps, reactionThresholdMps}) {
            if (!(v > 0) || !Double.isFinite(v)) return Optional.of("impulse scales must be finite and positive");
        }
        for (double share : new double[]{surfaceEnergyShare, blastEnergyShare})
            if (!Double.isFinite(share) || share < 0 || share > 1) return Optional.of("impulse energy shares must be from zero to one");
        return Optional.empty();
    }

    public double surfaceRadius(double energyJ, double momentumNs) {
        return energyJ >= minimumSurfaceEnergyJ && momentumNs >= minimumSurfaceMomentumNs
                ? radius(energyJ) : 0;
    }

    public double radius(double energyJ) {
        return energyJ > 0 && Double.isFinite(energyJ)
                ? Math.min(maximumRadiusM, referenceRadiusM * Math.cbrt(energyJ / referenceEnergyJ)) : 0;
    }

    /** A weight is a share of one finite energy budget, including exposure and distance falloff. */
    public double velocityChange(double energyJ, double weight, double totalWeight, double massKg) {
        if (!(energyJ > 0 && weight > 0 && massKg > 0) || !Double.isFinite(energyJ + weight + totalWeight + massKg)) return 0;
        return Math.min(maximumVelocityChangeMps, Math.sqrt(2 * energyJ * weight / Math.max(1, totalWeight) / massKg));
    }
}
