package com.example.nuclearmod.solver;

public final class DelayedNeutronData {

    public static final double U235_BETA = PointKinetics.BETA;
    public static final double PU239_BETA = 0.0021;
    public static final double PU241_BETA = 0.0052;
    public static final double U238_BETA = 0.0156;
    public static final double OTHER_BETA = 0.0021;

    private DelayedNeutronData() {
    }

    public static double effectiveBeta(FuelChain.State state) {
        double totalEnergy = state.energyJoules();
        if (totalEnergy <= 0.0) {
            return U235_BETA;
        }
        double u235 = state.energyJoulesByGroup(0);
        double plutonium = state.energyJoulesByGroup(1);
        double u238 = state.energyJoulesByGroup(2);
        double other = state.energyJoulesByGroup(3);
        double puBeta = plutoniumBeta(state);
        return (u235 * U235_BETA + plutonium * puBeta
                + u238 * U238_BETA + other * OTHER_BETA) / totalEnergy;
    }

    public static double[] groupFractions(double beta) {
        double scale = beta / U235_BETA;
        double[] fractions = new double[PointKinetics.DELAYED_FRACTION.length];
        for (int i = 0; i < fractions.length; i++) {
            fractions[i] = PointKinetics.DELAYED_FRACTION[i] * scale;
        }
        return fractions;
    }

    public static double[] groupFractions(FuelChain.State state) {
        return groupFractions(effectiveBeta(state));
    }

    private static double plutoniumBeta(FuelChain.State state) {
        double weight238 = state.atom("Pu238") * 18.2;
        double weight239 = state.atom("Pu239") * 748.0;
        double weight240 = state.atom("Pu240") * 0.06;
        double weight241 = state.atom("Pu241") * 1011.0;
        double weight242 = state.atom("Pu242");
        double total = weight238 + weight239 + weight240 + weight241 + weight242;
        if (total <= 0.0) {
            return PU239_BETA;
        }
        return (weight238 * 0.0026 + weight239 * PU239_BETA
                + weight240 * OTHER_BETA + weight241 * PU241_BETA
                + weight242 * OTHER_BETA) / total;
    }
}
