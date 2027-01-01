package com.example.nuclearmod.solver;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class WaterTable {
    private final double[][] liquid;
    private final double steamDensity;
    private final double steamEnthalpy;
    private final double pressureMpa;

    public record State(double temperature, double density, double quality, double steamVolume, boolean dry,
                        double cp, double viscosity, double conductivity) {
    }

    private WaterTable(double pressureMpa, double[][] rows) {
        this.pressureMpa = pressureMpa;
        liquid = java.util.Arrays.copyOf(rows, rows.length - 1);
        steamDensity = rows[rows.length - 1][1];
        steamEnthalpy = rows[rows.length - 1][2];
    }

    public static WaterTable pwr() {
        return load("/solver/water-15.5MPa.txt", 15.5);
    }

    static WaterTable load(String resource, double pressureMpa) {
        try (InputStream in = WaterTable.class.getResourceAsStream(resource);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            List<double[]> rows = reader.lines().filter(line -> !line.startsWith("#")).map(line -> {
                double[] row = java.util.Arrays.stream(line.trim().split("\\s+")).mapToDouble(Double::parseDouble).toArray();
                row[2] *= 1000;
                row[3] *= 1000;
                return row;
            }).toList();
            return new WaterTable(pressureMpa, rows.toArray(double[][]::new));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public double boilingTemperature() {
        return liquid[liquid.length - 1][0];
    }

    public double boilingEnthalpy() {
        return liquid[liquid.length - 1][2];
    }

    public double heatOfBoiling() {
        return steamEnthalpy - boilingEnthalpy();
    }

    public double pressureMpa() {
        return pressureMpa;
    }

    public double enthalpy(double temperature) {
        return row(0, temperature)[2];
    }

    public State at(double enthalpy) {
        if (enthalpy <= boilingEnthalpy()) {
            double[] r = row(2, enthalpy);
            return new State(r[0], r[1], 0, 0, false, r[3], r[4], r[5]);
        }
        double[] f = liquid[liquid.length - 1];
        double raw = (enthalpy - f[2]) / heatOfBoiling();
        double x = Math.min(1, raw);
        double density = 1 / ((1 - x) / f[1] + x / steamDensity);
        return new State(f[0], density, x, x * density / steamDensity, raw > 1, f[3], f[4], f[5]);
    }

    private double[] row(int column, double value) {
        int hi = 1;
        while (hi < liquid.length - 1 && liquid[hi][column] < value) {
            hi++;
        }
        double[] a = liquid[hi - 1];
        double[] b = liquid[hi];
        double t = Math.clamp((value - a[column]) / (b[column] - a[column]), 0.0, 1.0);
        double[] out = new double[a.length];
        for (int c = 0; c < out.length; c++) {
            out[c] = a[c] + t * (b[c] - a[c]);
        }
        return out;
    }
}
