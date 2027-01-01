package com.example.nuclearmod.solver;

import java.util.Arrays;

public final class OperatingCore {
    private static final int MAX_STEPS = 200;
    private static final double SETTLED_K = 0.05;
    private static final double SETTLED_DENSITY = 2e-5;
    private static final double SETTLED_POISON = 1e-7;
    private static final double SETTLED_MULTIPLICATION = 2e-6;
    private static final double SMALLEST_STEP = 0.05;
    private static final double BORON_GUESS = -1.2e-4;

    public record Settings(double watts, double inlet, double flow, double boron, boolean findBoron) {
        public Settings {
            if (!(watts >= 0 && inlet > 0 && flow > 0 && boron >= 0)) {
                throw new IllegalArgumentException("Bad settings: " + watts + " W, " + inlet + " K, "
                        + flow + " kg/s, " + boron + " ppm");
            }
        }
    }

    public record State(Solution solution, double boron, double[] watts, double[] slowFlux, double[] fissions,
                        WaterTable.State[] water, FuelPin.Temperatures[] fuel,
                        CrossSections.Condition[] conditions, boolean[] outOfRange, int steps) {
    }

    private final CoreModel grid;
    private final Surroundings surroundings;
    final CrossSections[] kinds;
    final int[] below;
    final double[] share;
    final boolean[] flows;
    private final int[] cells;
    final int[] order;
    final double blockHeight;
    final WaterTable water;
    final FuelPin pin;
    private final double[] rods;
    private final double[] burnup;
    private final double[] xenon;
    private Mode mode = Mode.AS_TABLES;
    private SolverOptions.Method method = SolverOptions.Method.NODAL;

    private enum Mode {
        AS_TABLES,
        GIVEN,
        STEADY
    }

    public OperatingCore(CoreModel grid, CrossSections[] kinds, int[] below, double[] share, double blockHeight,
                         WaterTable water, FuelPin pin) {
        this(grid, kinds, below, share, all(kinds.length), blockHeight, water, pin);
    }

    private static boolean[] all(int n) {
        boolean[] flows = new boolean[n];
        Arrays.fill(flows, true);
        return flows;
    }

    OperatingCore(CoreModel grid, CrossSections[] kinds, int[] below, double[] share, boolean[] flows,
                  double blockHeight, WaterTable water, FuelPin pin) {
        int n = kinds.length;
        if (grid.palette.length != n || below.length != n || share.length != n || flows.length != n) {
            throw new IllegalArgumentException("Every block needs a kind, a block below and a size");
        }
        this.grid = grid;
        surroundings = new Surroundings(grid);
        this.kinds = kinds.clone();
        this.below = below.clone();
        this.share = share.clone();
        this.flows = flows.clone();
        this.blockHeight = blockHeight;
        this.water = water;
        this.pin = pin;
        cells = new int[n];
        for (int c : grid.cells) {
            if (c >= 0) {
                cells[c]++;
            }
        }
        rods = new double[n];
        burnup = new double[n];
        xenon = new double[n];
        order = bottomUp();
    }

    private int[] bottomUp() {
        int n = below.length;
        int[] depth = new int[n];
        for (int b = 0; b < n; b++) {
            for (int at = below[b]; at >= 0; at = below[at]) {
                if (++depth[b] > n) {
                    throw new IllegalArgumentException("The columns go round in a circle");
                }
            }
        }
        return java.util.stream.IntStream.range(0, n).boxed()
                .sorted(java.util.Comparator.comparingInt(b -> depth[b])).mapToInt(Integer::intValue).toArray();
    }

    public int blocks() {
        return kinds.length;
    }

    public double volume(int block) {
        return cells[block] * grid.cellVolume();
    }

    public void setRods(double... values) {
        System.arraycopy(values, 0, rods, 0, rods.length);
    }

    public void setBurnup(double... values) {
        System.arraycopy(values, 0, burnup, 0, burnup.length);
    }

    public double[] burnup() {
        return burnup.clone();
    }

    public void setXenon(Xenon.Amount... amounts) {
        mode = Mode.GIVEN;
        for (int b = 0; b < xenon.length; b++) {
            xenon[b] = amounts[b].absorption();
        }
    }

    public void useSteadyXenon() {
        mode = Mode.STEADY;
    }

    double burnupOf(int block) {
        return burnup[block];
    }

    double rodOf(int block) {
        return rods[block];
    }

    public void useMethod(SolverOptions.Method method) {
        this.method = method;
    }

    private Solution flux(Material[] materials, double kTolerance, double sourceTolerance, Solution start) {
        Solution s = DiffusionSolver.solve(grid.withMaterials(surroundings.correct(materials)),
                new SolverOptions(method, kTolerance, sourceTolerance, SolverOptions.FAST.maxOuter()), start);
        if (method == SolverOptions.Method.NODAL && !s.isNodal()) {
            method = SolverOptions.Method.FAST;
        }
        return s;
    }

    Solution flux(CrossSections.Condition[] conditions, double kTolerance, double sourceTolerance,
                  Solution start) {
        Material[] materials = new Material[blocks()];
        Arrays.setAll(materials, b -> withXenon(kinds[b], conditions[b], xenon[b]));
        return flux(materials, kTolerance, sourceTolerance, start);
    }

    public State solve(Settings settings) {
        return solve(settings, null);
    }

    public State solve(Settings settings, State start) {
        int n = blocks();
        double boron = start != null && settings.findBoron() ? start.boron() : settings.boron();
        double[] fuelT = new double[n];
        double[] waterT = new double[n];
        double[] density = new double[n];
        WaterTable.State inlet = water.at(water.enthalpy(settings.inlet()));
        for (int b = 0; b < n; b++) {
            fuelT[b] = start == null ? settings.inlet() : start.conditions()[b].fuelTemperature();
            waterT[b] = start == null ? settings.inlet() : start.conditions()[b].waterTemperature();
            density[b] = start == null ? inlet.density() / 1000 : start.conditions()[b].waterDensity();
        }
        Solution solution = start == null ? null : start.solution();
        double step = 1;
        double lastChange = Double.MAX_VALUE;
        double previousK = Double.NaN;
        double previousBoron = Double.NaN;
        double worth = BORON_GUESS;
        double loose = 1e-3;
        for (int round = 1; round <= MAX_STEPS; round++) {
            CrossSections.Condition[] conditions = new CrossSections.Condition[n];
            Material[] materials = new Material[n];
            for (int b = 0; b < n; b++) {
                conditions[b] = new CrossSections.Condition(fuelT[b], waterT[b], density[b], boron, burnup[b], rods[b]);
                materials[b] = withXenon(kinds[b], conditions[b], xenon[b]);
            }
            solution = flux(materials, Math.max(1e-7, loose / 10), Math.max(1e-6, loose), solution);
            State state = state(settings, solution, boron, conditions, round);

            double heatChange = 0;
            double densityChange = 0;
            double poisonChange = 0;
            double[] nextXenon = xenon.clone();
            for (int b = 0; b < n; b++) {
                double nextFuel = state.fuel()[b] == null ? state.water()[b].temperature() : state.fuel()[b].doppler();
                heatChange = Math.max(heatChange, Math.abs(nextFuel - fuelT[b]));
                heatChange = Math.max(heatChange, Math.abs(state.water()[b].temperature() - waterT[b]));
                densityChange = Math.max(densityChange, Math.abs(state.water()[b].density() / 1000 - density[b]));
                if (mode == Mode.STEADY) {
                    nextXenon[b] = Xenon.steady(state.fissions()[b], state.slowFlux()[b]).absorption();
                    poisonChange = Math.max(poisonChange, Math.abs(nextXenon[b] - xenon[b]));
                }
            }
            double kError = settings.findBoron() ? Math.abs(solution.k() - 1) : Math.abs(solution.k() - previousK);
            boolean settled = heatChange < SETTLED_K && densityChange < SETTLED_DENSITY
                    && poisonChange < SETTLED_POISON;
            if (settled && loose <= 1e-6 && kError < SETTLED_MULTIPLICATION) {
                return state;
            }
            double change = Math.max(Math.max(heatChange / SETTLED_K, densityChange / SETTLED_DENSITY),
                    poisonChange / SETTLED_POISON);
            step = change > 0.9 * lastChange ? Math.max(SMALLEST_STEP, step / 2) : Math.min(1, step * 1.1);
            lastChange = change;
            loose = Math.clamp(Math.min(loose / 3, change * 1e-7), 1e-6, 1e-3);
            for (int b = 0; b < n; b++) {
                double nextFuel = state.fuel()[b] == null ? state.water()[b].temperature() : state.fuel()[b].doppler();
                fuelT[b] += step * (nextFuel - fuelT[b]);
                xenon[b] += step * (nextXenon[b] - xenon[b]);
                waterT[b] += step * (state.water()[b].temperature() - waterT[b]);
                density[b] += step * (state.water()[b].density() / 1000 - density[b]);
            }
            if (settings.findBoron()) {
                if (Math.abs(boron - previousBoron) > 1 && settled) {
                    double seen = (solution.k() - previousK) / (boron - previousBoron);
                    worth = seen < BORON_GUESS / 10 && seen > BORON_GUESS * 10 ? seen : worth;
                } else if ((solution.k() - 1) * (previousK - 1) < 0) {
                    worth = Math.max(BORON_GUESS * 10, worth * 1.5);
                }
                double next = Math.max(0, boron + (1 - solution.k()) / worth);
                if (next == 0 && boron == 0 && settled && loose <= 1e-6) {
                    return state;
                }
                previousBoron = boron;
                boron = next;
            }
            previousK = solution.k();
        }
        throw new SolverException("Flux and temperatures did not settle after " + MAX_STEPS + " rounds");
    }

    private Material withXenon(CrossSections kind, CrossSections.Condition condition, double absorption) {
        Material m = kind.at(condition);
        if (mode == Mode.AS_TABLES || !m.isFissile()) {
            return m;
        }
        return new Material(m.name(), m.d1(), m.d2(), m.s12(), m.sa1(), m.sa2() + absorption,
                m.nsf1(), m.nsf2(), m.sf1(), m.sf2());
    }

    private State state(Settings settings, Solution solution, double boron, CrossSections.Condition[] conditions,
                        int round) {
        int n = blocks();
        double[][] totals = solution.totalsByMaterial();
        double scale = settings.watts() / (Solution.ENERGY_PER_FISSION * Arrays.stream(totals[0]).sum());
        double[] watts = new double[n];
        double[] slow = new double[n];
        double[] fissions = new double[n];
        double[] leaving = new double[n];
        WaterTable.State[] states = new WaterTable.State[n];
        FuelPin.Temperatures[] fuel = new FuelPin.Temperatures[n];
        boolean[] outOfRange = new boolean[n];
        double inlet = water.enthalpy(settings.inlet());
        for (int b : order) {
            double volume = Math.max(volume(b), 1e-30);
            fissions[b] = totals[0][b] * scale / volume;
            slow[b] = totals[1][b] * scale / volume;
            watts[b] = totals[0][b] * scale * Solution.ENERGY_PER_FISSION;
            double entering = below[b] < 0 ? inlet : leaving[below[b]];
            leaving[b] = entering + watts[b] / (settings.flow() * share[b]);
            states[b] = water.at((entering + leaving[b]) / 2);
            if (totals[0][b] > 0) {
                fuel[b] = pin.temperatures(watts[b] / (blockHeight * pin.pins() * share[b]), states[b],
                        settings.flow(), water);
            }
            outOfRange[b] = !kinds[b].covers(conditions[b]);
        }
        return new State(solution, boron, watts, slow, fissions, states, fuel, conditions, outOfRange, round);
    }
}
