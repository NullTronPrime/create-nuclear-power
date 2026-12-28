package com.example.nuclearmod.solver;

public final class FuelComposition {

    public static final double U235_THERMAL_ABSORPTION_CM2 = 684.0e-24;
    public static final double U235_THERMAL_FISSION_CM2 = 585.0e-24;
    public static final double U238_THERMAL_ABSORPTION_CM2 = 2.68e-24;
    public static final double U235_NU = Material.DEFAULT_NU;
    public static final double U235_ATOMIC_MASS = 235.0439;
    public static final double U238_ATOMIC_MASS = 238.0508;

    private final double u235MassFraction;
    private final double u235AtomFraction;

    private FuelComposition(double u235MassFraction) {
        if (!Double.isFinite(u235MassFraction)
                || u235MassFraction < 0.0 || u235MassFraction > 1.0) {
            throw new IllegalArgumentException(
                    "U-235 mass fraction must be between 0 and 1: " + u235MassFraction);
        }
        this.u235MassFraction = u235MassFraction;
        double n5 = u235MassFraction / U235_ATOMIC_MASS;
        double n8 = (1.0 - u235MassFraction) / U238_ATOMIC_MASS;
        this.u235AtomFraction = n5 / (n5 + n8);
    }

    public static FuelComposition fromU235MassFraction(double fraction) {
        return new FuelComposition(fraction);
    }

    public static FuelComposition fromU235AtomFraction(double fraction) {
        if (!Double.isFinite(fraction) || fraction < 0.0 || fraction > 1.0) {
            throw new IllegalArgumentException(
                    "U-235 atom fraction must be between 0 and 1: " + fraction);
        }
        double mass5 = fraction * U235_ATOMIC_MASS;
        double mass8 = (1.0 - fraction) * U238_ATOMIC_MASS;
        return new FuelComposition(mass5 / (mass5 + mass8));
    }

    public static FuelComposition fromEnrichmentPercent(double percent) {
        return fromU235MassFraction(percent / 100.0);
    }

    public double u235MassFraction() {
        return u235MassFraction;
    }

    public double u238MassFraction() {
        return 1.0 - u235MassFraction;
    }

    public double u235AtomFraction() {
        return u235AtomFraction;
    }

    public double u238AtomFraction() {
        return 1.0 - u235AtomFraction;
    }
}
