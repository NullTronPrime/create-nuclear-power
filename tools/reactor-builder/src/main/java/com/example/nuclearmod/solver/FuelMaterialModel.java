package com.example.nuclearmod.solver;

public final class FuelMaterialModel {

    private final Material referenceMaterial;
    private final double referenceU235MassFraction;
    private final double effectiveHeavyMetalAtomDensity;
    private final double nonFuelThermalAbsorption;
    private final LatticeLibrary latticeLibrary;

    public FuelMaterialModel(Material referenceMaterial, double referenceU235MassFraction) {
        this(referenceMaterial, referenceU235MassFraction, null);
    }

    public FuelMaterialModel(LatticeLibrary latticeLibrary, double referenceU235MassFraction) {
        this(latticeLibrary == null
                        ? null
                        : latticeLibrary.fuel(referenceU235MassFraction),
                referenceU235MassFraction, latticeLibrary);
    }

    private FuelMaterialModel(Material referenceMaterial,
                              double referenceU235MassFraction,
                              LatticeLibrary latticeLibrary) {
        if (referenceMaterial == null) {
            throw new IllegalArgumentException("referenceMaterial must not be null");
        }
        if (!(referenceMaterial.nsf2() > 0.0)) {
            throw new IllegalArgumentException("Reference fuel must have a thermal fission source");
        }
        this.referenceMaterial = referenceMaterial;
        this.latticeLibrary = latticeLibrary;
        this.referenceU235MassFraction = FuelComposition
                .fromU235MassFraction(referenceU235MassFraction).u235MassFraction();
        FuelComposition reference = FuelComposition
                .fromU235MassFraction(this.referenceU235MassFraction);
        double referenceAtomFraction = reference.u235AtomFraction();
        double referenceFissionSourcePerAtom = referenceAtomFraction
                * FuelComposition.U235_THERMAL_FISSION_CM2
                * FuelComposition.U235_NU;
        this.effectiveHeavyMetalAtomDensity =
                referenceMaterial.nsf2() / referenceFissionSourcePerAtom;
        double referenceFuelAbsorption = effectiveHeavyMetalAtomDensity
                * (referenceAtomFraction * FuelComposition.U235_THERMAL_ABSORPTION_CM2
                + (1.0 - referenceAtomFraction) * FuelComposition.U238_THERMAL_ABSORPTION_CM2);
        this.nonFuelThermalAbsorption = referenceMaterial.sa2() - referenceFuelAbsorption;
    }

    public Material materialFor(double u235MassFraction) {
        if (latticeLibrary != null) {
            return latticeLibrary.fuel(u235MassFraction);
        }
        if (Math.abs(u235MassFraction - referenceU235MassFraction) < 1.0e-15) {
            return referenceMaterial;
        }
        FuelComposition composition = FuelComposition.fromU235MassFraction(u235MassFraction);
        double atomFraction = composition.u235AtomFraction();
        double sa2 = nonFuelThermalAbsorption + effectiveHeavyMetalAtomDensity
                * (atomFraction * FuelComposition.U235_THERMAL_ABSORPTION_CM2
                + (1.0 - atomFraction) * FuelComposition.U238_THERMAL_ABSORPTION_CM2);
        double nsf2 = effectiveHeavyMetalAtomDensity * atomFraction
                * FuelComposition.U235_THERMAL_FISSION_CM2 * FuelComposition.U235_NU;
        double sf2 = nsf2 / FuelComposition.U235_NU;
        String name = String.format(java.util.Locale.ROOT, "%s %.2f%% U-235",
                referenceMaterial.name(), u235MassFraction * 100.0);
        return new Material(name,
                referenceMaterial.d1(), referenceMaterial.d2(), referenceMaterial.s12(),
                referenceMaterial.sa1(), sa2,
                referenceMaterial.nsf1(), nsf2,
                referenceMaterial.sf1(), sf2);
    }

    public Material materialForBurnup(double u235MassFraction, double targetBurnup, double years) {
        FuelChain.State initial = FuelChain.initial(u235MassFraction);
        FuelChain.State finalState = FuelChain.stateAtBurnup(u235MassFraction, targetBurnup, years);
        return materialForBurnup(u235MassFraction, initial, finalState);
    }

    public Material materialForBurnup(double u235MassFraction,
                                      FuelChain.State initial,
                                      FuelChain.State finalState) {
        Material fresh = materialFor(u235MassFraction);
        double initialHeavyMetalAtoms = FuelChain.totalHeavyMetalAtoms(initial);
        double scale = effectiveHeavyMetalAtomDensity / initialHeavyMetalAtoms;
        double deltaSa2 = 0.0;
        double deltaSf2 = 0.0;
        double deltaNsf2 = 0.0;
        for (String species : new String[]{"U235", "U236", "U238",
                "Pu238", "Pu239", "Pu240", "Pu241", "Pu242"}) {
            double deltaAtoms = finalState.atom(species) - initial.atom(species);
            if (deltaAtoms == 0.0) {
                continue;
            }
            double absorption = thermalAbsorption(species);
            double fission = thermalFission(species);
            deltaSa2 += scale * deltaAtoms * absorption;
            deltaSf2 += scale * deltaAtoms * fission;
            deltaNsf2 += scale * deltaAtoms * fission * neutronYield(species);
        }
        String name = String.format(java.util.Locale.ROOT, "%s %.2f GWd/tU",
                fresh.name(), finalState.energyJoules() / (FuelChain.initialUraniumMassGrams(u235MassFraction) / 1000.0)
                        / (1.0e9 * 86400.0 / 1000.0));
        return new Material(name,
                fresh.d1(), fresh.d2(), fresh.s12(),
                fresh.sa1(), fresh.sa2() + deltaSa2,
                fresh.nsf1(), fresh.nsf2() + deltaNsf2,
                fresh.sf1(), fresh.sf2() + deltaSf2,
                fresh.discontinuityFactors());
    }

    public Material materialFor(FuelComposition composition) {
        return materialFor(composition.u235MassFraction());
    }

    public Material referenceMaterial() {
        return referenceMaterial;
    }

    public double referenceU235MassFraction() {
        return referenceU235MassFraction;
    }

    public double effectiveHeavyMetalAtomDensity() {
        return effectiveHeavyMetalAtomDensity;
    }

    public double nonFuelThermalAbsorption() {
        return nonFuelThermalAbsorption;
    }

    public LatticeLibrary latticeLibrary() {
        return latticeLibrary;
    }

    private static double thermalAbsorption(String species) {
        return switch (species) {
            case "U235" -> FuelComposition.U235_THERMAL_ABSORPTION_CM2;
            case "U236" -> 5.1e-24;
            case "U238" -> FuelComposition.U238_THERMAL_ABSORPTION_CM2;
            case "Pu238" -> 507.2e-24;
            case "Pu239" -> 1018.0e-24;
            case "Pu240" -> 289.0e-24;
            case "Pu241" -> 1371.0e-24;
            case "Pu242" -> 18.5e-24;
            default -> 0.0;
        };
    }

    private static double thermalFission(String species) {
        return switch (species) {
            case "U235" -> FuelComposition.U235_THERMAL_FISSION_CM2;
            case "Pu238" -> 18.2e-24;
            case "Pu239" -> 748.0e-24;
            case "Pu240" -> 0.06e-24;
            case "Pu241" -> 1011.0e-24;
            default -> 0.0;
        };
    }

    private static double neutronYield(String species) {
        return switch (species) {
            case "U235" -> FuelComposition.U235_NU;
            case "Pu238" -> 2.6;
            case "Pu239" -> 2.87;
            case "Pu240" -> 2.6;
            case "Pu241" -> 2.93;
            case "Pu242" -> 2.6;
            default -> FuelComposition.U235_NU;
        };
    }
}
