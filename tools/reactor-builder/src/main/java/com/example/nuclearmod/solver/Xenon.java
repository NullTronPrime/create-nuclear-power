package com.example.nuclearmod.solver;

public final class Xenon {
    public static final double IODINE_YIELD = 0.0629;
    public static final double XENON_YIELD = 0.0024;
    public static final double IODINE_DECAY = Math.log(2) / (6.57 * 3600);
    public static final double XENON_DECAY = Math.log(2) / (9.14 * 3600);
    public static final double ABSORPTION = 2.0e-18;

    public record Amount(double iodine, double xenon) {
        public static final Amount NONE = new Amount(0, 0);

        public double absorption() {
            return xenon * ABSORPTION;
        }
    }

    private Xenon() {
    }

    public static Amount steady(double fissions, double slowFlux) {
        return new Amount(IODINE_YIELD * fissions / IODINE_DECAY,
                (IODINE_YIELD + XENON_YIELD) * fissions / (XENON_DECAY + ABSORPTION * slowFlux));
    }

    public static Amount after(Amount start, double fissions, double slowFlux, double seconds) {
        double loss = XENON_DECAY + ABSORPTION * slowFlux;
        double iodineSteady = IODINE_YIELD * fissions / IODINE_DECAY;
        double iodineLeft = Math.exp(-IODINE_DECAY * seconds);
        double xenonLeft = Math.exp(-loss * seconds);
        double extraIodine = start.iodine() - iodineSteady;
        double gap = loss - IODINE_DECAY;
        double passing = Math.abs(gap * seconds) < 1e-8 ? seconds * iodineLeft
                : iodineLeft * -Math.expm1(-gap * seconds) / gap;
        double xenonSteady = (IODINE_YIELD + XENON_YIELD) * fissions / loss;
        return new Amount(iodineSteady + extraIodine * iodineLeft,
                xenonSteady + (start.xenon() - xenonSteady) * xenonLeft + IODINE_DECAY * extraIodine * passing);
    }
}
