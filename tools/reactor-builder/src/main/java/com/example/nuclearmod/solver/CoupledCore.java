package com.example.nuclearmod.solver;

public final class CoupledCore {

    public static final int N = 5;
    private static final double PELLET_MASS_KG = 0.010;

    private final double[][][] enrichment = new double[N][N][N];
    private final FuelChain.State[][][] initialFuelState = new FuelChain.State[N][N][N];
    private final FuelChain.State[][][] fuelState = new FuelChain.State[N][N][N];
    private final XenonPoison.State[][][] xenonState = new XenonPoison.State[N][N][N];
    private final double boronPpm;
    private final double controlVolumeFraction;
    private final boolean reflector;
    private final FuelMaterialModel fuelModel =
            new FuelMaterialModel(LatticeLibrary.acp100(), 0.04);
    private double controlInsertion;
    private CoreModel lastModel;
    private Solution lastSolution;
    private ThermalHydraulics.Result lastThermal;
    private double lastPowerWatts;

    public CoupledCore(double[][][] enrichmentByBlock,
                       double controlInsertion,
                       double boronPpm,
                       double controlVolumeFraction,
                       boolean reflector) {
        if (enrichmentByBlock == null || enrichmentByBlock.length != N) {
            throw new IllegalArgumentException("enrichmentByBlock must be 5x5x5");
        }
        for (int k = 0; k < N; k++) {
            if (enrichmentByBlock[k] == null || enrichmentByBlock[k].length != N) {
                throw new IllegalArgumentException("enrichmentByBlock must be 5x5x5");
            }
            for (int j = 0; j < N; j++) {
                if (enrichmentByBlock[k][j] == null
                        || enrichmentByBlock[k][j].length != N) {
                    throw new IllegalArgumentException("enrichmentByBlock must be 5x5x5");
                }
            }
        }
        this.controlInsertion = controlInsertion;
        this.boronPpm = boronPpm;
        this.controlVolumeFraction = controlVolumeFraction;
        this.reflector = reflector;
        String[] layout = {
                "FWWWF",
                "WWCWW",
                "WCFCW",
                "WWCWW",
                "FWWWF"
        };
        for (int k = 0; k < N; k++) {
            for (int j = 0; j < N; j++) {
                for (int i = 0; i < N; i++) {
                    if (layout[j].charAt(i) != 'F') {
                        continue;
                    }
                    double value = enrichmentByBlock[k][j][i];
                    if (!Double.isFinite(value) || value < 0.0 || value > 1.0) {
                        throw new IllegalArgumentException(
                                "Fuel enrichment must be between 0 and 1: " + value);
                    }
                    enrichment[k][j][i] = value;
                    initialFuelState[k][j][i] = FuelChain.initial(value);
                    fuelState[k][j][i] = initialFuelState[k][j][i];
                    xenonState[k][j][i] = new XenonPoison.State(0.0, 0.0);
                }
            }
        }
    }

    public void setControlInsertion(double controlInsertion) {
        this.controlInsertion = controlInsertion;
    }

    public CoreModel buildModel() {
        Material[][][] fuelMaterials = new Material[N][N][N];
        String[] layout = {
                "FWWWF",
                "WWCWW",
                "WCFCW",
                "WWCWW",
                "FWWWF"
        };
        for (int k = 0; k < N; k++) {
            for (int j = 0; j < N; j++) {
                for (int i = 0; i < N; i++) {
                    if (layout[j].charAt(i) != 'F') {
                        continue;
                    }
                    Material base = fuelModel.materialForBurnup(
                            enrichment[k][j][i],
                            initialFuelState[k][j][i],
                            fuelState[k][j][i]);
                    double sigmaXe = xenonState[k][j][i].sigmaXe();
                    fuelMaterials[k][j][i] = sigmaXe > 0.0
                            ? XenonPoison.withXenon(base, sigmaXe) : base;
                }
            }
        }
        return GameCore.build5x5FromFuelMaterials(fuelMaterials, controlInsertion,
                boronPpm, controlVolumeFraction, reflector);
    }

    public Solution solve(double totalPowerWatts, double coolantFlowKgPerS,
                          double inletTemperatureC) {
        CoreModel model = buildModel();
        Solution solution = DiffusionSolver.solve(model, SolverOptions.FAST, lastSolution);
        lastModel = model;
        lastSolution = solution;
        lastPowerWatts = totalPowerWatts;
        if (coolantFlowKgPerS > 0.0) {
            lastThermal = ThermalHydraulics.steadyState(solution, totalPowerWatts,
                    coolantFlowKgPerS, inletTemperatureC);
        }
        return solution;
    }

    public void initializeXenonEquilibrium(double totalPowerWatts) {
        Solution solution = solve(totalPowerWatts, 0.0, 20.0);
        double scale = solution.scaleForPower(totalPowerWatts);
        int offset = reflector ? 1 : 0;
        String[] layout = {
                "FWWWF",
                "WWCWW",
                "WCFCW",
                "WWCWW",
                "FWWWF"
        };
        for (int k = 0; k < N; k++) {
            for (int j = 0; j < N; j++) {
                for (int i = 0; i < N; i++) {
                    if (layout[j].charAt(i) != 'F') {
                        continue;
                    }
                    Material material = lastModel.material(i + offset, j + offset, k);
                    double flux = solution.slowFlux(i + offset, j + offset, k) * scale;
                    double sigmaF = material == null ? 0.0 : material.sf2();
                    xenonState[k][j][i] = XenonPoison.equilibriumState(flux, sigmaF);
                }
            }
        }
    }

    public void advanceFuel(double totalPowerWatts, double seconds, int depletionSteps) {
        if (lastSolution == null || lastModel == null) {
            throw new IllegalStateException("solve the core before advancing fuel");
        }
        double scale = lastSolution.scaleForPower(totalPowerWatts);
        double cellEnergyFactor = scale * lastModel.cellVolume()
                * Solution.ENERGY_PER_FISSION;
        double uo2MassPerBlock = ThermalHydraulics.fuelUO2MassKgPerBlock();
        int offset = reflector ? 1 : 0;
        String[] layout = {
                "FWWWF",
                "WWCWW",
                "WCFCW",
                "WWCWW",
                "FWWWF"
        };
        FuelChain.State[][][] next = new FuelChain.State[N][N][N];
        for (int k = 0; k < N; k++) {
            for (int j = 0; j < N; j++) {
                for (int i = 0; i < N; i++) {
                    if (layout[j].charAt(i) != 'F') {
                        continue;
                    }
                    FuelChain.State state = fuelState[k][j][i];
                    double powerWatts = lastSolution.fissionRate(i + offset, j + offset, k)
                            * cellEnergyFactor;
                    double pelletPower = powerWatts * PELLET_MASS_KG / uo2MassPerBlock;
                    double burnup = state.burnupGwdPerT(enrichment[k][j][i]);
                    double ratePerFlux = FuelChain.fissionRatePerFlux(state, burnup);
                    double flux = ratePerFlux > 0.0
                            ? pelletPower / (FuelChain.EF * ratePerFlux) : 0.0;
                    next[k][j][i] = FuelChain.advance(state, flux, seconds,
                            enrichment[k][j][i], depletionSteps);
                }
            }
        }
        for (int k = 0; k < N; k++) {
            for (int j = 0; j < N; j++) {
                for (int i = 0; i < N; i++) {
                    if (next[k][j][i] != null) {
                        fuelState[k][j][i] = next[k][j][i];
                    }
                }
            }
        }
    }

    public void advanceXenon(double totalPowerWatts, double seconds) {
        if (lastSolution == null || lastModel == null) {
            throw new IllegalStateException("solve the core before advancing xenon");
        }
        double scale = lastSolution.scaleForPower(totalPowerWatts);
        int offset = reflector ? 1 : 0;
        String[] layout = {
                "FWWWF",
                "WWCWW",
                "WCFCW",
                "WWCWW",
                "FWWWF"
        };
        for (int k = 0; k < N; k++) {
            for (int j = 0; j < N; j++) {
                for (int i = 0; i < N; i++) {
                    if (layout[j].charAt(i) != 'F') {
                        continue;
                    }
                    Material material = lastModel.material(i + offset, j + offset, k);
                    double flux = lastSolution.slowFlux(i + offset, j + offset, k) * scale;
                    double sigmaF = material == null ? 0.0 : material.sf2();
                    xenonState[k][j][i] = XenonPoison.advance(xenonState[k][j][i],
                            flux, sigmaF, seconds);
                }
            }
        }
    }

    public CoreModel lastModel() {
        return lastModel;
    }

    public Solution lastSolution() {
        return lastSolution;
    }

    public ThermalHydraulics.Result lastThermal() {
        return lastThermal;
    }

    public double lastPowerWatts() {
        return lastPowerWatts;
    }

    public FuelChain.State fuelState(int x, int y, int z) {
        return fuelState[z][y][x];
    }

    public double[] delayedFractions() {
        double[] sum = new double[PointKinetics.DELAYED_FRACTION.length];
        int count = 0;
        String[] layout = {
                "FWWWF",
                "WWCWW",
                "WCFCW",
                "WWCWW",
                "FWWWF"
        };
        for (int k = 0; k < N; k++) {
            for (int j = 0; j < N; j++) {
                for (int i = 0; i < N; i++) {
                    if (layout[j].charAt(i) != 'F') {
                        continue;
                    }
                    double[] fractions = DelayedNeutronData.groupFractions(fuelState[k][j][i]);
                    for (int g = 0; g < sum.length; g++) {
                        sum[g] += fractions[g];
                    }
                    count++;
                }
            }
        }
        for (int g = 0; g < sum.length; g++) {
            sum[g] /= count;
        }
        return sum;
    }

    public XenonPoison.State xenonState(int x, int y, int z) {
        return xenonState[z][y][x];
    }
}
