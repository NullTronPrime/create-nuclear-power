package com.example.nuclearmod.solver;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class FuelCurves {
    static final double LOWEST = 2.1;
    static final double HIGHEST = 5;
    static final double THINNEST_WATER = 0.05;
    static final double DENSEST_WATER = 1.0;
    static final double THINNEST_USED = 0.1;
    static final double DENSEST_USED = 0.77;
    static final double MOST_BORON = 2000;
    static final double HOTTEST = 1320;
    static final double MOST_BURNUP = 17.5;
    static final int VALUES = 10;
    private static final int SCATTERING = 4;
    private static final int AXES = 6;
    private static final int POWERS = 6;
    private static final int[][] TERMS;
    private static final double[][] NUMBERS;

    static {
        List<int[]> terms = new ArrayList<>();
        List<double[]> numbers = new ArrayList<>();
        try (InputStream in = FuelCurves.class.getResourceAsStream("/solver/fuel-curves.txt");
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (line.startsWith("*") || line.isBlank()) {
                    continue;
                }
                String[] parts = line.trim().split("\\s+");
                if (parts.length != AXES + VALUES - 1) {
                    throw new IllegalStateException("fuel-curves.txt: " + line);
                }
                terms.add(Arrays.stream(parts, 0, AXES).mapToInt(Integer::parseInt).toArray());
                numbers.add(Arrays.stream(parts, AXES, parts.length).mapToDouble(Double::parseDouble).toArray());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        TERMS = terms.toArray(int[][]::new);
        NUMBERS = numbers.toArray(double[][]::new);
    }

    private final double[][] numbers = new double[TERMS.length][];
    private final int[][] terms = new int[TERMS.length][];
    private final int fresh;
    private final int lines;

    FuelCurves(double enrichment) {
        int count = 0;
        int freshLines = 0;
        for (boolean used : new boolean[] {false, true}) {
            for (int n = 0; n < TERMS.length; n++) {
                int[] p = TERMS[n];
                if (p[4] + p[5] > 0 != used) {
                    continue;
                }
                double factor = Math.pow(enrichment - 4, p[0]);
                double[] row = Arrays.stream(NUMBERS[n]).map(v -> v * factor).toArray();
                int same = 0;
                while (same < count && !Arrays.equals(p, 1, AXES, terms[same], 1, AXES)) {
                    same++;
                }
                if (same == count) {
                    terms[count] = p;
                    numbers[count++] = row;
                } else {
                    for (int v = 0; v < row.length; v++) {
                        numbers[same][v] += row[v];
                    }
                }
            }
            freshLines = used ? freshLines : count;
        }
        fresh = freshLines;
        lines = count;
    }

    double[] at(CrossSections.Condition c, double burnup) {
        double density = Math.clamp(c.waterDensity(), THINNEST_WATER, DENSEST_WATER);
        double[] v = new double[VALUES];
        double[][] p = new double[AXES][];
        p[1] = density(density);
        p[2] = powers(c.boron() * density / 1000, MOST_BORON / 1000);
        p[3] = powers((Math.sqrt(c.fuelTemperature()) - 30) / 10, (Math.sqrt(HOTTEST) - 30) / 10);
        add(v, p, 0, fresh);
        if (burnup > 0) {
            p[1] = density(Math.clamp(density, THINNEST_USED, DENSEST_USED));
            p[4] = powers(burnup / 10, MOST_BURNUP / 10);
            p[5] = powers(-Math.expm1(-burnup / 0.25), 1);
            add(v, p, fresh, lines);
        }
        v[SCATTERING] *= density;
        return v;
    }

    private void add(double[] v, double[][] p, int from, int to) {
        for (int n = from; n < to; n++) {
            double f = 1;
            for (int axis = 1; axis < AXES; axis++) {
                int power = terms[n][axis];
                f *= power == 0 ? 1 : p[axis][power];
            }
            double[] row = numbers[n];
            for (int i = 0; i < row.length; i++) {
                v[i] += f * row[i];
            }
        }
    }

    private static double[] density(double density) {
        return powers(Math.log((density + 0.3) / 0.7), Double.MAX_VALUE);
    }

    private static double[] powers(double x, double end) {
        double[] p = new double[POWERS + 1];
        double inside = Math.min(x, end);
        p[0] = 1;
        for (int n = 1; n <= POWERS; n++) {
            p[n] = p[n - 1] * inside;
        }
        for (int n = POWERS; n > 0 && x > end; n--) {
            p[n] += n * p[n - 1] * (x - end);
        }
        return p;
    }
}
