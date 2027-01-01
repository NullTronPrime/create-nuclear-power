package com.example.nuclearmod.solver;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class FuelTable implements CrossSections {
    private static final double THINNEST_WATER = 0.30;
    private static final int TRANSPORT = 0;
    private static final int ABSORPTION = 1;
    private static final int NU_FISSION = 2;
    private static final int KAPPA_FISSION = 3;
    private static final int SCATTERING = 4;
    private static final int VALUES = 9;

    private final String name;
    private final double[] densities;
    private final double[] borons;
    private final double[] rootTemperatures;
    private final double[] burnups;
    private final double[][][][][][] data;

    private FuelTable(String name, double[] densities, double[] borons, double[] rootTemperatures, double[] burnups,
                      double[][][][][][] data) {
        this.name = name;
        this.densities = densities;
        this.borons = borons;
        this.rootTemperatures = rootTemperatures;
        this.burnups = burnups;
        this.data = data;
    }

    public static FuelTable fuel42() {
        return load("Uranium 4.2%", "/solver/fuel-4.2.txt");
    }

    public static FuelTable fuel45() {
        return load("Uranium 4.5%", "/solver/fuel-4.5.txt");
    }

    private static FuelTable load(String name, String resource) {
        List<String> numbers = new ArrayList<>();
        List<Double> burnups = new ArrayList<>();
        try (InputStream in = FuelTable.class.getResourceAsStream(resource);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            reader.readLine();
            reader.readLine();
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (line.startsWith("* BURNUP")) {
                    burnups.add(Double.parseDouble(line.substring(8).trim()));
                    numbers.add("BURNUP");
                } else if (line.startsWith("***RODDED")) {
                    numbers.add("RODDED");
                } else if (!line.startsWith("*") && !line.isBlank() && !line.startsWith("END")) {
                    numbers.addAll(List.of(line.trim().split("\\s+")));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        int nd = Integer.parseInt(numbers.get(0));
        int nb = Integer.parseInt(numbers.get(1));
        int nt = Integer.parseInt(numbers.get(2));
        int at = 4;
        double[] densities = nd > 1 ? axis(numbers, at, nd) : new double[1];
        at += nd > 1 ? nd : 0;
        double[] borons = nb > 1 ? axis(numbers, at, nb) : new double[1];
        at += nb > 1 ? nb : 0;
        double[] temperatures = nt > 1 ? axis(numbers, at, nt) : new double[1];
        for (int t = 0; t < nt; t++) {
            temperatures[t] = Math.sqrt(temperatures[t]);
        }
        double[][][][][][] data = new double[burnups.size()][2][VALUES][nt][nb][nd];
        int burnup = -1;
        for (int n = at; n < numbers.size(); n++) {
            boolean start = numbers.get(n).equals("BURNUP");
            if (!start && !numbers.get(n).equals("RODDED")) {
                continue;
            }
            burnup += start ? 1 : 0;
            int from = n + 1;
            for (int v = 0; v < 10; v++) {
                for (int t = 0; t < nt; t++) {
                    for (int b = 0; b < nb; b++) {
                        for (int d = 0; d < nd; d++) {
                            double value = Double.parseDouble(numbers.get(from++));
                            if (v < 8) {
                                data[burnup][start ? 0 : 1][v][t][b][d] = value;
                            } else if (v == 9) {
                                data[burnup][start ? 0 : 1][8][t][b][d] = value;
                            }
                        }
                    }
                }
            }
        }
        return new FuelTable(name, densities, borons, temperatures,
                burnups.stream().mapToDouble(Double::doubleValue).toArray(), data);
    }

    private static double[] axis(List<String> numbers, int from, int count) {
        double[] axis = new double[count];
        for (int i = 0; i < count; i++) {
            axis[i] = Double.parseDouble(numbers.get(from + i));
        }
        return axis;
    }

    public String name() {
        return name;
    }

    @Override
    public boolean covers(Condition c) {
        return inside(densities, c.waterDensity()) && inside(borons, c.boron())
                && inside(rootTemperatures, Math.sqrt(c.fuelTemperature()))
                && (burnups.length == 1 || c.burnup() <= burnups[burnups.length - 1]);
    }

    private static boolean inside(double[] axis, double value) {
        return axis.length == 1 || value >= axis[0] - 1e-9 && value <= axis[axis.length - 1] + 1e-9;
    }

    @Override
    public Material at(Condition c) {
        double rod = Math.clamp(c.rod(), 0.0, 1.0);
        double[] v = new double[VALUES];
        double[] weights = new double[2];
        double density = Math.max(THINNEST_WATER, c.waterDensity());
        double burnup = Math.max(burnups[0], c.burnup());
        double root = Math.sqrt(c.fuelTemperature());
        int id = find(densities, density);
        int ib = find(borons, c.boron());
        int it = find(rootTemperatures, root);
        int iu = find(burnups, burnup);
        double[][] w = {share(burnups, iu, burnup), share(rootTemperatures, it, root), share(borons, ib, c.boron()),
                share(densities, id, density), {1 - rod, rod}};
        for (int corner = 0; corner < 32; corner++) {
            double weight = 1;
            for (int axis = 0; axis < 5; axis++) {
                weight *= w[axis][corner >> axis & 1];
            }
            if (weight == 0) {
                continue;
            }
            double[][][][] table = data[iu + (corner & 1)][corner >> 4 & 1];
            for (int n = 0; n < VALUES; n++) {
                v[n] += weight * table[n][it + (corner >> 1 & 1)][ib + (corner >> 2 & 1)][id + (corner >> 3 & 1)];
            }
        }
        return new Material(name, 1 / (3 * v[2 * TRANSPORT]), 1 / (3 * v[2 * TRANSPORT + 1]), v[2 * SCATTERING],
                v[2 * ABSORPTION], v[2 * ABSORPTION + 1], v[2 * NU_FISSION], v[2 * NU_FISSION + 1],
                v[2 * KAPPA_FISSION] / Solution.ENERGY_PER_FISSION,
                v[2 * KAPPA_FISSION + 1] / Solution.ENERGY_PER_FISSION);
    }

    private static int find(double[] axis, double value) {
        int i = 0;
        while (i < axis.length - 2 && value > axis[i + 1]) {
            i++;
        }
        return i;
    }

    private static double[] share(double[] axis, int i, double value) {
        if (axis.length == 1) {
            return new double[] {1, 0};
        }
        double t = (value - axis[i]) / (axis[i + 1] - axis[i]);
        return new double[] {1 - t, t};
    }
}
