package com.example.nuclearmod.solver;

public final class DecayHeat {
    private static final int GROUPS = 8;
    private static final double[] RATE = new double[GROUPS];
    private static final double[] SHARE = new double[GROUPS];
    private static final double GAMMA_OF_FIFTH = 4.590843712;
    static final double TOTAL;

    static {
        double sum = 0;
        for (int g = 0; g < GROUPS; g++) {
            RATE[g] = Math.pow(10, -1 - g);
            SHARE[g] = 0.066 / GAMMA_OF_FIFTH * Math.pow(RATE[g], 0.2) * Math.log(10);
            sum += SHARE[g];
        }
        TOTAL = sum;
    }

    private final double[] heat = new double[GROUPS];

    public DecayHeat(double watts) {
        for (int g = 0; g < GROUPS; g++) {
            heat[g] = SHARE[g] * watts;
        }
    }

    public void step(double fissionWatts, double seconds) {
        for (int g = 0; g < GROUPS; g++) {
            double aim = SHARE[g] * fissionWatts;
            heat[g] = aim + (heat[g] - aim) * Math.exp(-RATE[g] * seconds);
        }
    }

    public double watts() {
        return java.util.Arrays.stream(heat).sum();
    }
}
