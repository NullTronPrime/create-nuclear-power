package com.example.nuclearmod.solver;

public record FuelPin(double fuelRadius, double gap, double cladding, double pitch, int pins, int guideTubes,
                      double assemblyArea, double heatInWater) {
    private static final double GAP_CONDUCTANCE = 1e4;
    private static final double DOPPLER_SURFACE_SHARE = 0.7;
    private static final double HOTTEST = 5000;

    public static final FuelPin PWR = new FuelPin(3.951e-3, 5.9e-5, 5.73e-4, 1.26e-2, 264, 25, 0.2142 * 0.2142, 0);

    public static final FuelPin BLOCK = new FuelPin(3.951e-3, 5.9e-5, 5.73e-4, 1.26e-2, 252, 0, 0.2 * 0.2, 0);

    public record Temperatures(double centre, double surface, double doppler, double outside) {
    }

    public double uraniumDensity() {
        return pins * Math.PI * fuelRadius * fuelRadius / assemblyArea * 10_410 * 0.8815;
    }

    double outerRadius() {
        return fuelRadius + gap + cladding;
    }

    double flowArea() {
        return (pins + guideTubes) * (pitch * pitch - Math.PI * outerRadius() * outerRadius());
    }

    public Temperatures temperatures(double wattsPerMetre, WaterTable.State water, double flow, WaterTable table) {
        double conducted = wattsPerMetre * (1 - heatInWater);
        double ro = outerRadius();
        double ri = fuelRadius + gap;
        double wall = water.temperature() + conducted / (2 * Math.PI * ro) / waterFilm(water, flow);
        double bubbles = table.boilingTemperature()
                + 25 * Math.pow(conducted / (2 * Math.PI * ro) / 1e6, 0.25) * Math.exp(-table.pressureMpa() / 6.2);
        double outside = Math.max(water.temperature(), Math.min(wall, bubbles));
        double drop = 0;
        for (int i = 0; i < 20; i++) {
            drop = conducted / (2 * Math.PI) * Math.log(ro / ri) / claddingConductivity(outside + drop / 2);
        }
        double surface = outside + drop + conducted / (2 * Math.PI * ri * GAP_CONDUCTANCE);
        double centre = centre(surface, conducted / (4 * Math.PI));
        return new Temperatures(centre, surface,
                DOPPLER_SURFACE_SHARE * surface + (1 - DOPPLER_SURFACE_SHARE) * centre, outside);
    }

    private double waterFilm(WaterTable.State water, double flow) {
        double diameter = 4 * flowArea() / ((pins + guideTubes) * 2 * Math.PI * outerRadius());
        double reynolds = flow / flowArea() * diameter / water.viscosity();
        double prandtl = water.cp() * water.viscosity() / water.conductivity();
        return 0.023 * Math.pow(reynolds, 0.8) * Math.pow(prandtl, 0.4) * water.conductivity() / diameter;
    }

    private static double centre(double surface, double integral) {
        double low = surface;
        double high = Math.max(HOTTEST, surface + 1);
        for (int i = 0; i < 60; i++) {
            double t = (low + high) / 2;
            double reached = 1.05 * (t - surface) + 2150 * Math.log((t - 73.15) / (surface - 73.15));
            if (reached < integral) {
                low = t;
            } else {
                high = t;
            }
        }
        return (low + high) / 2;
    }

    private static double claddingConductivity(double t) {
        return 7.51 + 2.09e-2 * t - 1.45e-5 * t * t + 7.67e-9 * t * t * t;
    }
}
