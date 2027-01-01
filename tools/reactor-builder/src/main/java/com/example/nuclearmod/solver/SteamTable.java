package com.example.nuclearmod.solver;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

final class SteamTable {
    record Boiling(double temperature, double pressure, double waterDensity, double waterEnthalpy,
                   double steamDensity, double steamEnthalpy) {
        double waterEnergy() {
            return waterEnthalpy - pressure * 1e5 / waterDensity;
        }

        double steamEnergy() {
            return steamEnthalpy - pressure * 1e5 / steamDensity;
        }
    }

    private static final double[][] ROWS = load();

    private SteamTable() {
    }

    private static double[][] load() {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                SteamTable.class.getResourceAsStream("/solver/steam.txt"), StandardCharsets.UTF_8))) {
            return r.lines().filter(l -> !l.startsWith("#")).map(l -> {
                double[] row = Arrays.stream(l.trim().split("\\s+")).mapToDouble(Double::parseDouble).toArray();
                row[3] *= 1000;
                row[5] *= 1000;
                return row;
            }).toArray(double[][]::new);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Boiling atTemperature(double kelvin) {
        return row(0, kelvin);
    }

    static Boiling atPressure(double bar) {
        return row(1, bar);
    }

    static Boiling inVessel(double mass, double energy, double volume) {
        double low = ROWS[0][0];
        double high = ROWS[ROWS.length - 1][0];
        for (int i = 0; i < 40; i++) {
            double t = (low + high) / 2;
            Boiling b = row(0, t);
            double steam = steamMass(b, mass, volume);
            if ((mass - steam) * b.waterEnergy() + steam * b.steamEnergy() < energy) {
                low = t;
            } else {
                high = t;
            }
        }
        return row(0, (low + high) / 2);
    }

    static double steamMass(Boiling b, double mass, double volume) {
        double steam = (volume - mass / b.waterDensity) / (1 / b.steamDensity - 1 / b.waterDensity);
        return Math.clamp(steam, 0, mass);
    }

    private static Boiling row(int column, double value) {
        int lo = 0;
        int hi = ROWS.length - 1;
        while (hi - lo > 1) {
            int mid = (lo + hi) >>> 1;
            if (ROWS[mid][column] < value) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        double[] a = ROWS[lo];
        double[] b = ROWS[hi];
        double t = Math.clamp((value - a[column]) / (b[column] - a[column]), 0.0, 1.0);
        double[] v = new double[6];
        for (int c = 0; c < 6; c++) {
            v[c] = a[c] + t * (b[c] - a[c]);
        }
        return new Boiling(v[0], v[1], v[2], v[3], v[4], v[5]);
    }
}
