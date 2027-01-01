package com.example.nuclearmod.solver;

public final class BlockFuel implements CrossSections {
    public static final double LOWEST = FuelCurves.LOWEST;
    public static final double HIGHEST = FuelCurves.HIGHEST;
    private static final int VALUES = FuelCurves.VALUES;
    private static final double TABLES_FROM = FuelCurves.MOST_BURNUP;
    private static final double TABLES_TO = 37.5;
    private static final double TABLE_LOW = 4.2;
    private static final double TABLE_HIGH = 4.5;
    private static final double SLOWER = 0.07;

    private final double enrichment;
    private final String name;
    private final FuelCurves curves;
    private final double tableShare;
    private final FuelTable low = FuelTable.fuel42();
    private final FuelTable high = FuelTable.fuel45();

    private BlockFuel(double enrichment) {
        this.enrichment = enrichment;
        name = "Uranium " + enrichment + "%";
        curves = new FuelCurves(enrichment);
        tableShare = (Math.clamp(enrichment, TABLE_LOW, TABLE_HIGH) - TABLE_LOW) / (TABLE_HIGH - TABLE_LOW);
    }

    public static BlockFuel of(double enrichment) {
        if (!(enrichment >= LOWEST && enrichment <= HIGHEST)) {
            throw new IllegalArgumentException("Fuel must be " + LOWEST + " to " + HIGHEST + "%: " + enrichment);
        }
        return new BlockFuel(enrichment);
    }

    public String name() {
        return name;
    }

    public double enrichment() {
        return enrichment;
    }

    private double[] tables(Condition c, double burnup) {
        Condition used = new Condition(c.fuelTemperature(), c.waterTemperature(), c.waterDensity(), c.boron(), burnup, 0);
        double[] a = values(low.at(used));
        double[] b = values(high.at(used));
        for (int n = 0; n < VALUES; n++) {
            a[n] += tableShare * (b[n] - a[n]);
        }
        return a;
    }

    private static double[] values(Material m) {
        double e = Solution.ENERGY_PER_FISSION;
        return new double[] {1 / (3 * m.d1()), m.sa1(), m.nsf1(), m.sf1() * e, m.s12(),
                1 / (3 * m.d2()), m.sa2(), m.nsf2(), m.sf2() * e, 0};
    }

    @Override
    public Material at(Condition c) {
        double[] v = curves.at(c, Math.min(c.burnup(), TABLES_FROM));
        double past = c.burnup() - TABLES_FROM;
        if (past > 0) {
            double[] from = tables(c, TABLES_FROM);
            double[] to = tables(c, TABLES_FROM + past * (1 - SLOWER * Math.max(0, TABLE_LOW - enrichment)));
            for (int n = 0; n < VALUES; n++) {
                v[n] += to[n] - from[n];
            }
        }
        for (int n = 0; n < VALUES; n++) {
            v[n] = Math.max(n % (VALUES / 2) == 0 ? 1e-2 : 0, v[n]);
        }
        double e = Solution.ENERGY_PER_FISSION;
        return new Material(name, 1 / (3 * v[0]), 1 / (3 * v[5]), v[4], v[1], v[6], v[2], v[7], v[3] / e, v[8] / e);
    }

    @Override
    public boolean covers(Condition c) {
        double density = c.waterDensity();
        if (!(c.boron() <= FuelCurves.MOST_BORON && c.fuelTemperature() <= FuelCurves.HOTTEST)) {
            return false;
        }
        if (c.burnup() > TABLES_FROM) {
            return density >= 0.66 && density <= FuelCurves.DENSEST_USED && c.burnup() <= TABLES_TO;
        }
        return c.burnup() > 0 ? density >= FuelCurves.THINNEST_USED && density <= FuelCurves.DENSEST_USED
                : density >= FuelCurves.THINNEST_WATER && density <= FuelCurves.DENSEST_WATER + 0.004;
    }
}
