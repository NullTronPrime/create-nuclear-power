package com.example.nuclearmod.solver;

public final class SteamCircuit {
    public static final double PRESSURE = 70;
    private static final double LEAST_PRESSURE = 10;
    private static final double APPROACH = 1;
    private static final double RELIEF = 80;
    private static final double RELIEF_SPAN = 4;
    private static final double TURBINE_SHUT = 0.80;
    private static final double TURBINE_FREE = 0.90;
    private static final double WATER_PER_WATT = 60e-6;
    private static final double ROOM_PER_WATT = 0.2e-6;
    private static final double TUBES_BARE = 0.35;
    private static final double LEVEL_TIME = 30;
    private static final double MOST_FEED = 1.3;
    private static final double PIPE_TIME = 5;
    private static final double RUN_DOWN = 10;
    private static final double RISE = 3;
    private static final double PIPE_LOSS = 6e5;
    private static final double PIPE_LOSS_FLOW = 82;
    private static final double CONDENSER = 316.6;
    private static final double LONGEST_STEP = 0.1;
    private static final double LEAST_FLOW = 0.002;

    private final WaterTable coreWater;
    private final double fullFlow;
    private final double fullHeat;
    private final double fullSteam;
    private final double startPressure;
    private final double fullWater;
    private final double volume;
    private final double exchanger;
    private final double feedEnthalpy;
    private final double pumpHead;
    private final double lossScale;

    private double mass;
    private double energy;
    private SteamTable.Boiling boiling;
    private double flow = 1;
    private double hot;
    private double cold;

    private double pumps = 1;
    private double valve = 1;
    private double returned = 1;
    private boolean feeding = true;

    private double turbineSteam;
    private double reliefSteam;
    private double feed;
    private double heat;
    private double supplied;
    private double vented;

    SteamCircuit(WaterTable coreWater, double coreFlow, double assembly, double into, double out) {
        this.coreWater = coreWater;
        fullFlow = coreFlow;
        fullHeat = coreFlow * (out - into);
        double inlet = coreWater.at(into).temperature();
        if (inlet - APPROACH < SteamTable.atPressure(LEAST_PRESSURE).temperature()) {
            throw new IllegalArgumentException(String.format(java.util.Locale.ROOT,
                    "Core water must come in at %.0f C or more to make steam.",
                    Math.ceil(SteamTable.atPressure(LEAST_PRESSURE).temperature() + APPROACH - 273.15)));
        }
        if (!(fullHeat > 0)) {
            throw new IllegalArgumentException("The steam circuit needs some heat to start from");
        }
        boiling = SteamTable.atPressure(PRESSURE);
        feedEnthalpy = boiling.steamEnthalpy() - SteamLoop.JOULES_PER_LITRE;
        if (inlet - APPROACH < boiling.temperature()) {
            boiling = SteamTable.atTemperature(inlet - APPROACH);
        }
        startPressure = boiling.pressure();
        fullSteam = fullHeat / (boiling.steamEnthalpy() - feedEnthalpy);
        volume = ROOM_PER_WATT * fullHeat;
        double water = WATER_PER_WATT * fullHeat;
        double steam = (volume - water / boiling.waterDensity()) * boiling.steamDensity();
        mass = water + steam;
        fullWater = water;
        energy = water * boiling.waterEnergy() + steam * boiling.steamEnergy();
        double steamSide = coreWater.enthalpy(boiling.temperature());
        exchanger = Math.log((out - steamSide) / (into - steamSide));
        hot = out;
        cold = into;
        lossScale = PIPE_LOSS * Math.pow(assembly / PIPE_LOSS_FLOW, 2);
        pumpHead = 1 - rising();
        turbineSteam = fullSteam;
        feed = fullSteam;
        heat = fullHeat;
    }

    private double rising() {
        double lighter = coreWater.at(cold).density() - coreWater.at(hot).density();
        return Math.clamp(lighter * 9.81 * RISE / lossScale, -1.0, 1.0);
    }

    public void setPumps(double share) {
        pumps = Math.clamp(share, 0.0, 1.2);
    }

    public void setTurbine(double share) {
        valve = Math.clamp(share, 0.0, 1.2);
    }

    public void setFeedPump(boolean on) {
        feeding = on;
    }

    public void setReturned(double share) {
        returned = Math.clamp(share, 0.0, 1.0);
    }

    void step(double seconds, double leaving) {
        int parts = (int) Math.ceil(seconds / LONGEST_STEP);
        double dt = seconds / parts;
        for (int p = 0; p < parts; p++) {
            double push = pumpHead * pumps * pumps + rising();
            flow = Math.max(LEAST_FLOW, flow + dt / RUN_DOWN * (push - flow * flow));
            double through = dt * flow / PIPE_TIME;
            hot += through / (1 + through) * (leaving - hot);
            double steamSide = coreWater.enthalpy(boiling.temperature());
            double given = (hot - steamSide) * -Math.expm1(-exchanger * contact() / flow);
            heat = flow * fullFlow * given;
            cold += through / (1 + through) * (hot - given - cold);

            double pressure = boiling.pressure();
            double free = Math.clamp((pressure / startPressure - TURBINE_SHUT) / (TURBINE_FREE - TURBINE_SHUT), 0.0, 1.0);
            turbineSteam = fullSteam * valve * free * pressure / startPressure;
            reliefSteam = fullSteam * Math.max(0, pressure - RELIEF) / RELIEF_SPAN;
            double out = turbineSteam + reliefSteam;
            feed = feeding ? Math.clamp(out + (fullWater - water()) / LEVEL_TIME, 0.0, MOST_FEED * fullSteam) : 0;
            mass += dt * (feed - out);
            energy += dt * (heat + feed * feedEnthalpy - out * boiling.steamEnthalpy());
            boiling = SteamTable.inVessel(mass, energy, volume);
            supplied += dt * Math.max(0, feed - returned * turbineSteam);
            vented += dt * reliefSteam;
        }
    }

    private double water() {
        return mass - SteamTable.steamMass(boiling, mass, volume);
    }

    private double contact() {
        return Math.clamp(level() / TUBES_BARE, 0.0, 1.0);
    }

    public double flow() {
        return flow;
    }

    double cold() {
        return cold;
    }

    double energy() {
        return energy;
    }

    double mass() {
        return mass;
    }

    double feedEnthalpy() {
        return feedEnthalpy;
    }

    double steamEnthalpy() {
        return boiling.steamEnthalpy();
    }

    public double pressure() {
        return boiling.pressure();
    }

    public double steamTemperature() {
        return boiling.temperature();
    }

    public double level() {
        return water() / fullWater;
    }

    public double heat() {
        return heat;
    }

    public double turbineSteam() {
        return turbineSteam;
    }

    public double reliefSteam() {
        return reliefSteam;
    }

    public double feed() {
        return feed;
    }

    public double returned() {
        return returned;
    }

    public double freshWater() {
        return Math.max(0, feed - returned * turbineSteam);
    }

    public double supplied() {
        return supplied;
    }

    public double vented() {
        return vented;
    }

    public double stressUnits(SteamLoop tier) {
        double best = 1 - CONDENSER / boiling.temperature();
        double bestAtFull = 1 - CONDENSER / SteamTable.atPressure(PRESSURE).temperature();
        return tier.stressUnits(turbineSteam * SteamLoop.JOULES_PER_LITRE) * best / bestAtFull;
    }
}
