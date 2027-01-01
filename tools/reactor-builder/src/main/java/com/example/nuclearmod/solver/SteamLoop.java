package com.example.nuclearmod.solver;

public record SteamLoop(double efficiency, double pumpLoss, double returned) {
    public static final SteamLoop TIER_1 = new SteamLoop(0.20, 0.10, 0.50);
    public static final SteamLoop TIER_2 = new SteamLoop(1 / 3.0, 0.06, 0.80);
    public static final SteamLoop TIER_3 = new SteamLoop(0.40, 0.04, 0.95);

    public static final double JOULES_PER_LITRE = 2.59e6;
    public static final double WATTS_PER_SU = 6.1;
    public static final double STEAM_TEMPERATURE = 558.98;
    private static final double TICKS_PER_SECOND = 20;

    public SteamLoop {
        if (!(efficiency >= 0 && efficiency <= 1 && pumpLoss >= 0 && pumpLoss <= 1
                && returned >= 0 && returned <= 1)) {
            throw new IllegalArgumentException("Shares must be 0 to 1: " + efficiency + ", " + pumpLoss + ", " + returned);
        }
    }

    public static double litresPerSecond(double watts) {
        return watts / JOULES_PER_LITRE;
    }

    public static double millibucketsPerTick(double watts) {
        return litresPerSecond(watts) * 1000 / TICKS_PER_SECOND;
    }

    public double freshMillibucketsPerTick(double watts) {
        return (1 - returned) * millibucketsPerTick(watts);
    }

    public static boolean hotEnough(double inlet) {
        return inlet >= STEAM_TEMPERATURE;
    }

    public double stressUnits(double watts) {
        return watts * efficiency * (1 - pumpLoss) / WATTS_PER_SU;
    }
}
