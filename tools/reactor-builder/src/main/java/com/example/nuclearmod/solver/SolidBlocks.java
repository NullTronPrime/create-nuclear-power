package com.example.nuclearmod.solver;

public final class SolidBlocks {
    private static final double HOT = 580;
    private static final double HOT_DENSITY = 0.7125;
    private static final double CALCULATED = 560;
    private static final double BORON_SLOW = 760 / 10.81 * 1e-6 / (0.664 / 18.015);
    private static final double BORON_FAST = 3.8e-7;
    private static final double THINNEST_WATER = 0.01;

    static final Material WATER = Material.withDefaultNu("Water", 1.6194, 0.28335, 0.041281, 3.9705e-4, 9.8061e-3, 0, 0)
            .with(new BesideFuel(1.0139, 0.9815, 0.9554, 0.9730, 1.0170, 0.9873, 1.0174, 1.0757, 0.7363));

    static final Material STEEL = Material.withDefaultNu("Casing", 1.1065, 0.34315, 2.6188e-4, 2.7636e-3, 0.10663, 0, 0)
            .with(new BesideFuel(0.9902, 1.0053, 0.9855, 0.9975, 0.9975, 0.9892, 0.9972, 0.9900, 1.0116));

    static final Material ABSORBER = Material.withDefaultNu("Control rod", 1.1953, 0.19313, 2.2264e-2,
            2.5636e-2 - 2.2264e-2, 1.3498e-1, 0, 0);

    static final Material BERYLLIUM = Material.withDefaultNu("Reflector", 0.67388, 0.44622, 7.8932e-3, -8.6724e-4, 7.5169e-4,
            0, 0).with(new BesideFuel(0.9910, 0.9868, 1.0135, 1.0084, 1.0126, 1.0022, 1.0129, 0.8498, 0.6806));

    static final Material GRAPHITE = Material.withDefaultNu("Graphite", 1.1492, 0.79592, 2.3219e-3, 1.9051e-5, 1.8694e-4,
            0, 0).with(new BesideFuel(0.9948, 0.9969, 1.0000, 1.0026, 1.0039, 0.9980, 1.0038, 0.8833, 0.8163));

    private SolidBlocks() {
    }

    public static CrossSections water() {
        return SolidBlocks::waterAt;
    }

    private static Material waterAt(CrossSections.Condition c) {
        double share = Math.max(THINNEST_WATER, c.waterDensity()) / HOT_DENSITY;
        return Material.withDefaultNu(WATER.name(), WATER.d1() / share, WATER.d2() / share, WATER.s12() * share,
                (WATER.sa1() + BORON_FAST * c.boron()) * share,
                WATER.sa2() * (1 + BORON_SLOW * c.boron()) * share * Math.sqrt(HOT / c.waterTemperature()), 0, 0)
                .with(WATER.beside().part(Math.min(1, share)));
    }

    public static CrossSections controlRod() {
        return c -> mix(waterAt(c), ABSORBER, Math.clamp(c.rod(), 0.0, 1.0));
    }

    public static CrossSections beryllium() {
        return solid(BERYLLIUM, CALCULATED, 0.419);
    }

    public static CrossSections graphite() {
        return solid(GRAPHITE, CALCULATED, 0.274);
    }

    public static CrossSections casing() {
        return solid(STEEL, CALCULATED, 0.023);
    }

    private static CrossSections solid(Material m, double temperature, double power) {
        return c -> new Material(m.name(), m.d1(), m.d2(), m.s12(), m.sa1(),
                m.sa2() * Math.pow(temperature / c.waterTemperature(), power), 0, 0, 0, 0, m.beside());
    }

    private static Material mix(Material a, Material b, double share) {
        if (share == 0) {
            return a;
        }
        double rest = 1 - share;
        return Material.withDefaultNu(b.name(), 1 / (rest / a.d1() + share / b.d1()), 1 / (rest / a.d2() + share / b.d2()),
                rest * a.s12() + share * b.s12(), rest * a.sa1() + share * b.sa1(), rest * a.sa2() + share * b.sa2(), 0, 0)
                .with(a.beside().part(rest));
    }
}
