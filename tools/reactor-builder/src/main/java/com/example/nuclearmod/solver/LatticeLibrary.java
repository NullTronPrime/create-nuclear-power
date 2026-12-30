package com.example.nuclearmod.solver;

import java.util.Locale;

public final class LatticeLibrary {

    public static final double AGINCD_FAST_ABSORPTION = 0.0488;
    public static final double AGINCD_THERMAL_ABSORPTION = 11.3;

    private final double[] enrichments;
    private final Material[] fuelMaterials;
    private final double[] betaEffective;
    private final double[] referenceKEffective;
    private final Material radialWaterTrc;
    private final Material radialWaterOsa;
    private final Material topWater;
    private final Material bottomWater;
    private final Material topZircaloy;
    private final Material bottomZircaloy;

    private LatticeLibrary(double[] enrichments,
                           Material[] fuelMaterials,
                           double[] betaEffective,
                           double[] referenceKEffective,
                           Material radialWaterTrc,
                           Material radialWaterOsa,
                           Material topWater,
                           Material bottomWater,
                           Material topZircaloy,
                           Material bottomZircaloy) {
        this.enrichments = enrichments.clone();
        this.fuelMaterials = fuelMaterials.clone();
        this.betaEffective = betaEffective.clone();
        this.referenceKEffective = referenceKEffective.clone();
        this.radialWaterTrc = radialWaterTrc;
        this.radialWaterOsa = radialWaterOsa;
        this.topWater = topWater;
        this.bottomWater = bottomWater;
        this.topZircaloy = topZircaloy;
        this.bottomZircaloy = bottomZircaloy;
    }

    public static LatticeLibrary acp100() {
        Material uox3 = fuelMaterial("UOX 3%",
                1.51, 0.380, 1.72e-2, 9.38e-3, 7.80e-2,
                2.58e-3 * 2.55, 5.38e-2 * 2.44, 2.58e-3, 5.38e-2);
        Material uox4 = fuelMaterial("UOX 4%",
                1.52, 0.378, 1.67e-2, 1.00e-2, 9.42e-2,
                3.11e-3 * 2.54, 6.80e-2 * 2.44, 3.11e-3, 6.80e-2);
        Material uox445 = fuelMaterial("UOX 4.45%",
                1.52, 0.378, 1.65e-2, 1.03e-2, 1.01e-1,
                3.34e-3 * 2.53, 7.40e-2 * 2.44, 3.34e-3, 7.40e-2);
        Material waterTrc = new Material("ACP-100 radial water (TRC)",
                6.988e-1, 1.238e-1, 4.168e-2, 3.685e-4, 9.935e-3,
                0.0, 0.0, 0.0, 0.0);
        Material waterOsa = new Material("ACP-100 radial water (OSA)",
                1.982, 2.679e-1, 4.168e-2, 3.685e-4, 9.935e-3,
                0.0, 0.0, 0.0, 0.0);
        Material topWater = new Material("ACP-100 top reflector water (OSA)",
                2.032, 2.662e-1, 4.568e-2, 4.044e-4, 9.986e-3,
                0.0, 0.0, 0.0, 0.0);
        Material bottomWater = new Material("ACP-100 bottom reflector water (OSA)",
                2.026, 2.662e-1, 4.582e-2, 4.048e-4, 9.987e-3,
                0.0, 0.0, 0.0, 0.0);
        Material topZircaloy = new Material("ACP-100 top Zircaloy layer (OSA)",
                1.828, 2.938e-1, 3.573e-2, 5.038e-4, 9.443e-3,
                0.0, 0.0, 0.0, 0.0);
        Material bottomZircaloy = new Material("ACP-100 bottom Zircaloy layer (OSA)",
                1.836, 2.933e-1, 3.573e-2, 5.006e-4, 9.450e-3,
                0.0, 0.0, 0.0, 0.0);
        return new LatticeLibrary(
                new double[]{0.030, 0.040, 0.0445},
                new Material[]{uox3, uox4, uox445},
                new double[]{7.01e-3, 6.97e-3, 6.99e-3},
                new double[]{1.27432, 1.33018, 1.34823},
                waterTrc, waterOsa, topWater, bottomWater,
                topZircaloy, bottomZircaloy);
    }

    private static Material fuelMaterial(String name,
                                         double d1, double d2, double s12,
                                         double sa1, double sa2,
                                         double nsf1, double nsf2,
                                         double sf1, double sf2) {
        return new Material("ACP-100 SERPENT " + name,
                d1, d2, s12, sa1, sa2, nsf1, nsf2, sf1, sf2);
    }

    public Material fuel(double enrichment) {
        double value = Math.max(enrichment, enrichments[0]);
        int upper = 1;
        while (upper < enrichments.length - 1 && value > enrichments[upper]) {
            upper++;
        }
        int lower = upper - 1;
        double x0 = enrichments[lower];
        double x1 = enrichments[upper];
        double t = (value - x0) / (x1 - x0);
        Material a = fuelMaterials[lower];
        Material b = fuelMaterials[upper];
        double d1 = a.d1() + t * (b.d1() - a.d1());
        double d2 = a.d2() + t * (b.d2() - a.d2());
        double s12 = a.s12() + t * (b.s12() - a.s12());
        double sa1 = a.sa1() + t * (b.sa1() - a.sa1());
        double sa2 = a.sa2() + t * (b.sa2() - a.sa2());
        double nsf1 = a.nsf1() + t * (b.nsf1() - a.nsf1());
        double nsf2 = a.nsf2() + t * (b.nsf2() - a.nsf2());
        double sf1 = a.sf1() + t * (b.sf1() - a.sf1());
        double sf2 = a.sf2() + t * (b.sf2() - a.sf2());
        String name = String.format(Locale.ROOT,
                "ACP-100 SERPENT UOX %.2f%% U-235", enrichment * 100.0);
        return new Material(name, d1, d2, s12, sa1, sa2, nsf1, nsf2, sf1, sf2);
    }

    public double betaEffective(double enrichment) {
        return interpolate(enrichment, betaEffective);
    }

    public double referenceKEffective(double enrichment) {
        return interpolate(enrichment, referenceKEffective);
    }

    public Material radialWater() {
        return radialWaterTrc;
    }

    public Material radialWaterOsa() {
        return radialWaterOsa;
    }

    public Material topWater() {
        return topWater;
    }

    public Material bottomWater() {
        return bottomWater;
    }

    public Material topZircaloy() {
        return topZircaloy;
    }

    public Material bottomZircaloy() {
        return bottomZircaloy;
    }

    public Material[] builderPalette() {
        return builderPalette(0.01);
    }

    public Material[] builderPalette(double controlVolumeFraction) {
        Material strong = fuel(0.0445);
        Material normal = fuel(0.04);
        Material water = radialWaterTrc;
        double controlFast = controlVolumeFraction * AGINCD_FAST_ABSORPTION;
        double controlThermal = controlVolumeFraction * AGINCD_THERMAL_ABSORPTION;
        return new Material[]{
                strong,
                normal,
                withAbsorption(normal, controlFast, controlThermal, " + control rod"),
                water,
                withAbsorption(water, controlFast, controlThermal, " + control rod")
        };
    }

    public double[] enrichments() {
        return enrichments.clone();
    }

    private double interpolate(double enrichment, double[] values) {
        double value = Math.max(enrichment, enrichments[0]);
        int upper = 1;
        while (upper < enrichments.length - 1 && value > enrichments[upper]) {
            upper++;
        }
        int lower = upper - 1;
        double t = (value - enrichments[lower])
                / (enrichments[upper] - enrichments[lower]);
        return values[lower] + t * (values[upper] - values[lower]);
    }

    private static Material withAbsorption(Material base,
                                           double extraFastAbsorption,
                                           double extraThermalAbsorption,
                                           String suffix) {
        return new Material(base.name() + suffix,
                base.d1(), base.d2(), base.s12(),
                base.sa1() + extraFastAbsorption,
                base.sa2() + extraThermalAbsorption,
                base.nsf1(), base.nsf2(),
                base.sf1(), base.sf2(), base.discontinuityFactors());
    }
}
