package com.example.nuclearmod.solver;

import java.util.Arrays;

public final class LiveCore {
    private static final double ROD_SPEED = 2;
    private static final double BORON_SPEED = 5;
    public static final double MELTING = 3120;
    private static final double OXIDE_DENSITY = 10_410;
    private static final double SHORTEST_FLUX_STEP = 0.02;
    private static final double LONGEST_FLUX_STEP = 20;
    private static final double MOVING_FLUX_STEP = 0.25;
    private static final double HEAT_STEP = 0.5;
    private static final double GOOD = 3e-5;

    @FunctionalInterface
    public interface Rods {
        double[] at(double depth);
    }

    private final OperatingCore core;
    private final Rods rods;
    private final double rodLength;
    private final PointKinetics kinetics;
    private final DecayHeat decay;
    private final Xenon.Amount[] xenon;
    private Solution solution;

    private double flow;
    private double inlet;
    private double entry;
    private SteamCircuit circuit;
    private double startFlow;
    private double pinFlow;
    private double boron;
    private double boronAim;
    private double depth;
    private double depthAim;
    private double time;
    private double fluxStep = MOVING_FLUX_STEP;
    private double reactivity;
    private double expected = Double.NaN;
    private boolean melted;

    private final double[] fuel;
    private final double[] enthalpy;
    private final WaterTable.State[] water;
    private final double[] passing;
    private final double[] resistance;
    private final double[] dopplerPart;
    private final double[] centrePart;
    private final double[] shape;
    private final double[] slowFlux;
    private final double[] fissions;

    public LiveCore(OperatingCore core, OperatingCore.Settings settings, OperatingCore.State state,
                    Xenon.Amount[] xenon, Rods rods, double rodLength, double depth) {
        if (!(settings.watts() > 0)) {
            throw new IllegalArgumentException("A running core needs some power to start from");
        }
        this.core = core;
        this.rods = rods;
        this.rodLength = rodLength;
        this.xenon = xenon.clone();
        this.depth = depth;
        depthAim = depth;
        flow = settings.flow();
        inlet = settings.inlet();
        entry = core.water.enthalpy(inlet);
        boron = state.boron();
        boronAim = boron;
        solution = state.solution();
        kinetics = new PointKinetics(settings.watts());
        decay = new DecayHeat(settings.watts());
        int n = core.blocks();
        fuel = new double[n];
        enthalpy = new double[n];
        water = state.water().clone();
        passing = new double[n];
        resistance = new double[n];
        dopplerPart = new double[n];
        centrePart = new double[n];
        shape = new double[n];
        slowFlux = new double[n];
        fissions = new double[n];
        double[] leaving = new double[n];
        for (int b : core.order) {
            double entering = core.below[b] < 0 ? core.water.enthalpy(inlet) : leaving[core.below[b]];
            leaving[b] = entering + state.watts()[b] / (flow * core.share[b]);
            enthalpy[b] = (entering + leaving[b]) / 2;
            fuel[b] = water[b].temperature();
            if (state.fuel()[b] != null) {
                fuel[b] = average(state.fuel()[b]);
                passing[b] = state.watts()[b] * (1 - core.pin.heatInWater());
                pin(b);
            }
        }
        solveFlux();
    }

    private static double average(FuelPin.Temperatures t) {
        return (t.centre() + t.surface()) / 2;
    }

    public SteamCircuit connectSteam(SteamLoop tier) {
        startFlow = flow;
        circuit = new SteamCircuit(core.water, flow * columns(), flow, entry, mixedOutlet());
        circuit.setReturned(tier.returned());
        return circuit;
    }

    private double columns() {
        double sum = 0;
        for (int b : core.order) {
            sum += core.flows[b] && core.below[b] < 0 ? core.share[b] : 0;
        }
        return sum;
    }

    private double mixedOutlet() {
        double[] leaving = leaving();
        boolean[] covered = new boolean[leaving.length];
        for (int b : core.order) {
            if (core.flows[b] && core.below[b] >= 0) {
                covered[core.below[b]] = true;
            }
        }
        double sum = 0;
        double size = 0;
        for (int b : core.order) {
            if (core.flows[b] && !covered[b]) {
                sum += leaving[b] * core.share[b];
                size += core.share[b];
            }
        }
        return sum / size;
    }

    private double[] leaving() {
        double[] leaving = new double[shape.length];
        for (int b : core.order) {
            leaving[b] = 2 * enthalpy[b] - (core.below[b] < 0 ? entry : leaving[core.below[b]]);
        }
        return leaving;
    }

    public void lookClosely() {
        fluxStep = Math.min(fluxStep, MOVING_FLUX_STEP);
    }

    public void aimRods(double value) {
        depthAim = Math.clamp(value, 0.0, 1.0);
    }

    public void aimBoron(double ppm) {
        boronAim = Math.clamp(ppm, 0.0, 5000.0);
    }

    public void setWater(double kgPerSecond, double kelvin) {
        if (!(kgPerSecond > 0 && kelvin > 273)) {
            throw new IllegalArgumentException("Bad water: " + kgPerSecond + " kg/s, " + kelvin + " K");
        }
        if (circuit != null) {
            throw new IllegalStateException("The steam circuit sets the water now");
        }
        flow = kgPerSecond;
        inlet = kelvin;
        entry = core.water.enthalpy(kelvin);
    }

    public double advance(double seconds, double budget) {
        long begin = System.nanoTime();
        double left = seconds;
        while (left > 1e-9 && !melted && (System.nanoTime() - begin) / 1e9 < budget) {
            boolean moving = depth != depthAim || boron != boronAim;
            double dt = Math.min(left, moving ? Math.min(fluxStep, MOVING_FLUX_STEP) : fluxStep);
            depth = towards(depth, depthAim, ROD_SPEED / rodLength * dt);
            boron = towards(boron, boronAim, BORON_SPEED * dt);
            solveFlux();
            double miss = moving ? 0 : Math.abs(reactivity - expected);
            fluxStep = Double.isNaN(expected) || miss < GOOD ? Math.min(LONGEST_FLUX_STEP, fluxStep * 1.5)
                    : Math.max(SHORTEST_FLUX_STEP, fluxStep / 2);
            double passed = between(Math.min(dt, left));
            left -= passed;
            time += passed;
        }
        return seconds - left;
    }

    private static double towards(double from, double to, double most) {
        return from + Math.clamp(to - from, -most, most);
    }

    private CrossSections.Condition condition(int b) {
        return new CrossSections.Condition(doppler(b), water[b].temperature(), water[b].density() / 1000, boron,
                core.burnupOf(b), core.rodOf(b));
    }

    private double doppler(int b) {
        return water[b].temperature() + dopplerPart[b] * (fuel[b] - water[b].temperature());
    }

    private void solveFlux() {
        core.setRods(rods.at(depth));
        core.setXenon(xenon);
        CrossSections.Condition[] conditions = new CrossSections.Condition[core.blocks()];
        Arrays.setAll(conditions, this::condition);
        solution = core.flux(conditions, 1e-7, 1e-5, solution);
        reactivity = solution.reactivity();
        double[][] totals = solution.totalsByMaterial();
        double all = Arrays.stream(totals[0]).sum();
        for (int b = 0; b < shape.length; b++) {
            shape[b] = totals[0][b] / all;
            double perWatt = 1 / (Solution.ENERGY_PER_FISSION * all * Math.max(core.volume(b), 1e-30));
            fissions[b] = totals[0][b] * perWatt;
            slowFlux[b] = totals[1][b] * perWatt;
        }
    }

    private void pin(int b) {
        double metres = core.blockHeight * core.pin.pins() * core.share[b];
        double perMetre = Math.max(100, passing[b] / metres);
        FuelPin.Temperatures t = core.pin.temperatures(perMetre / (1 - core.pin.heatInWater()), water[b], flow, core.water);
        double above = average(t) - water[b].temperature();
        resistance[b] = above / (perMetre * metres);
        dopplerPart[b] = (t.doppler() - water[b].temperature()) / above;
        centrePart[b] = (t.centre() - water[b].temperature()) / above;
    }

    private double between(double seconds) {
        int n = shape.length;
        double[] rootAtSolve = new double[n];
        double[] densityAtSolve = new double[n];
        double[] perRoot = new double[n];
        double[] perDensity = new double[n];
        double[] waterAtSolve = new double[n];
        double[] perKelvin = new double[n];
        double squares = Arrays.stream(shape).map(s -> s * s).sum();
        for (int b = 0; b < n; b++) {
            if (shape[b] == 0) {
                continue;
            }
            pin(b);
            CrossSections.Condition c = condition(b);
            double weight = shape[b] * shape[b] / squares;
            double k = core.kinds[b].at(c).kInfinity();
            rootAtSolve[b] = Math.sqrt(c.fuelTemperature());
            densityAtSolve[b] = c.waterDensity();
            double root = rootAtSolve[b] + 1;
            double hot = core.kinds[b].at(new CrossSections.Condition(root * root, c.waterTemperature(),
                    c.waterDensity(), c.boron(), c.burnup(), c.rod())).kInfinity();
            double thin = core.kinds[b].at(new CrossSections.Condition(c.fuelTemperature(), c.waterTemperature(),
                    c.waterDensity() - 0.01, c.boron(), c.burnup(), c.rod())).kInfinity();
            double warm = core.kinds[b].at(new CrossSections.Condition(c.fuelTemperature(), c.waterTemperature() + 2,
                    c.waterDensity(), c.boron(), c.burnup(), c.rod())).kInfinity();
            waterAtSolve[b] = c.waterTemperature();
            perKelvin[b] = weight * (1 / k - 1 / warm) / 2;
            perRoot[b] = weight * (1 / k - 1 / hot);
            perDensity[b] = weight * (1 / thin - 1 / k) / 0.01;
        }
        pinFlow = flow;
        double generation = solution.generationTime();
        double passed = 0;
        double energy = 0;
        double now = reactivity;
        while (passed < seconds - 1e-12 && !melted) {
            double dt = kinetics.step(now, generation, Math.min(HEAT_STEP, seconds - passed));
            decay.step(kinetics.power(), dt);
            energy += kinetics.power() * dt;
            heat(dt);
            passed += dt;
            now = reactivity;
            for (int b = 0; b < n; b++) {
                if (shape[b] > 0) {
                    now += perRoot[b] * (Math.sqrt(doppler(b)) - rootAtSolve[b])
                            + perDensity[b] * (water[b].density() / 1000 - densityAtSolve[b])
                            + perKelvin[b] * (water[b].temperature() - waterAtSolve[b]);
                    melted |= centre(b) > MELTING;
                }
            }
        }
        expected = now;
        double average = energy / passed;
        for (int b = 0; b < n; b++) {
            xenon[b] = Xenon.after(xenon[b], fissions[b] * average, slowFlux[b] * average, passed);
        }
        return passed;
    }

    private void heat(double dt) {
        double heat = kinetics.power() * (1 - DecayHeat.TOTAL) + decay.watts();
        double direct = core.pin.heatInWater();
        double[] leaving = new double[shape.length];
        for (int b : core.order) {
            double made = heat * shape[b];
            if (shape[b] > 0) {
                double r = core.pin.fuelRadius();
                double mass = Math.PI * r * r * OXIDE_DENSITY * core.blockHeight * core.pin.pins() * core.share[b];
                double inertia = mass * oxideHeat(fuel[b]) / dt;
                double coolant = water[b].temperature();
                fuel[b] = (inertia * fuel[b] + coolant / resistance[b] + made * (1 - direct))
                        / (inertia + 1 / resistance[b]);
                passing[b] = (fuel[b] - coolant) / resistance[b];
            }
            double entering = core.below[b] < 0 ? entry : leaving[core.below[b]];
            if (!core.flows[b]) {
                enthalpy[b] = entering;
                leaving[b] = entering;
                water[b] = core.water.at(entering);
                continue;
            }
            double mass = core.pin.flowArea() * core.share[b] * core.blockHeight * water[b].density();
            double through = 2 * flow * core.share[b];
            enthalpy[b] = (mass / dt * enthalpy[b] + through * entering + passing[b] + made * direct)
                    / (mass / dt + through);
            leaving[b] = 2 * enthalpy[b] - entering;
            water[b] = core.water.at(enthalpy[b]);
        }
        if (circuit != null) {
            circuit.step(dt, mixedOutlet());
            flow = startFlow * circuit.flow();
            entry = circuit.cold();
            inlet = core.water.at(entry).temperature();
            if (Math.abs(flow / pinFlow - 1) > 0.02) {
                pinFlow = flow;
                for (int b = 0; b < shape.length; b++) {
                    if (shape[b] > 0) {
                        pin(b);
                    }
                }
            }
        }
    }

    private static double oxideHeat(double t) {
        return 162.3 + 0.3038 * t - 2.391e-4 * t * t + 6.404e-8 * t * t * t;
    }

    private double centre(int b) {
        return water[b].temperature() + centrePart[b] * (fuel[b] - water[b].temperature());
    }

    public double time() {
        return time;
    }

    public double k() {
        double rho = Double.isNaN(expected) ? reactivity : expected;
        return 1 / (1 - rho);
    }

    public double power() {
        return kinetics.power();
    }

    public double heatToWater() {
        double made = kinetics.power() * (1 - DecayHeat.TOTAL) + decay.watts();
        return Arrays.stream(passing).sum() + made * core.pin.heatInWater();
    }

    public double[] watts() {
        return Arrays.stream(shape).map(s -> s * kinetics.power()).toArray();
    }

    public double[] fuelCentres() {
        double[] t = new double[shape.length];
        Arrays.setAll(t, b -> shape[b] > 0 ? centre(b) : 0);
        return t;
    }

    public WaterTable.State[] water() {
        return water.clone();
    }

    public Xenon.Amount[] xenon() {
        return xenon.clone();
    }

    public double hottestOutlet() {
        double most = Arrays.stream(leaving()).max().orElse(0);
        return core.water.at(most).temperature();
    }

    public int outOfRange() {
        int count = 0;
        for (int b = 0; b < shape.length; b++) {
            count += shape[b] > 0 && !core.kinds[b].covers(condition(b)) ? 1 : 0;
        }
        return count;
    }

    public double inlet() {
        return inlet;
    }

    public double rodDepth() {
        return depth;
    }

    public double boron() {
        return boron;
    }

    public boolean melted() {
        return melted;
    }
}
