package com.example.nuclearmod.solver;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

final class NeacrpBenchmark {
    static final double ASSEMBLY = 21.606;
    static final double LAYER = 7.5;
    static final int LAYERS = 57;
    static final double QUARTER_POWER = 693.75e6;

    enum Case {
        A1(561.2, 1e-6, 0, 0, 0, 228, 0, 0, 0),
        A2(1156.6, 1, 100, 200, 100, 200, 200, 200, 200);

        final double boron;
        final double powerShare;
        final double[] banks;

        Case(double boron, double powerShare, double... banks) {
            this.boron = boron;
            this.powerShare = powerShare;
            this.banks = banks;
        }
    }

    static final FuelPin PIN = new FuelPin(4.1195e-3, 6.8e-5, 5.71e-4, 1.2655e-2, 264, 25, 0.21606 * 0.21606, 0.019);

    private static final double[][] XSEC = numbers("xsec", 7);
    private static final double[][] BORON = numbers("cbcs", 6);
    private static final double[][] FUEL_T = numbers("ftem", 6);
    private static final double[][] WATER_T = numbers("mtem", 6);
    private static final double[][] DENSITY = numbers("cden", 6);
    private static final double[][] ROD = numbers("rod", 6);
    private static final int[][] BANKS = {
            {1, 0, 2, 0, 0, 0, 3, 0, 0}, {0, 4, 0, 0, 0, 6, 0, 0, 0}, {2, 0, 5, 0, 6, 0, 6, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0, 0}, {0, 0, 6, 0, 7, 0, 0, 0, 0}, {0, 6, 0, 0, 0, 0, 0, 0, 0},
            {3, 0, 6, 0, 0, 0, 0, 0, 0}, {0, 0, 0, 0, 0, 0, 0, 0, 0}, {0, 0, 0, 0, 0, 0, 0, 0, 0}};

    private NeacrpBenchmark() {
    }

    private static double[][] numbers(String file, int columns) {
        return lines(file).stream().filter(l -> l.length == columns)
                .map(l -> java.util.Arrays.stream(l).mapToDouble(Double::parseDouble).toArray()).toArray(double[][]::new);
    }

    private static List<String[]> lines(String file) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                NeacrpBenchmark.class.getResourceAsStream("/neacrp/" + file + ".txt"), StandardCharsets.UTF_8))) {
            return r.lines().map(l -> l.replaceFirst("!.*", "").trim()).filter(l -> !l.isEmpty())
                    .map(l -> l.split("\\s+")).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static CrossSections composition(int number) {
        int g1 = 2 * (number - 1);
        return c -> {
            double[][] v = new double[2][6];
            for (int g = 0; g < 2; g++) {
                double[] base = XSEC[g1 + g];
                double[] from = {base[0], base[1], base[2], base[3], base[5], base[6]};
                for (int i = 0; i < 6; i++) {
                    v[g][i] = from[i] + BORON[g1 + g][i] * (c.boron() - 1200.2)
                            + FUEL_T[g1 + g][i] * (Math.sqrt(c.fuelTemperature()) - Math.sqrt(891.45))
                            + WATER_T[g1 + g][i] * (c.waterTemperature() - 579.75)
                            + DENSITY[g1 + g][i] * (c.waterDensity() - 0.7125) + ROD[g1 + g][i] * c.rod();
                }
            }
            double e = Solution.ENERGY_PER_FISSION;
            boolean fuel = XSEC[g1][3] > 0;
            return new Material("Composition " + number, 1 / (3 * v[0][0]), 1 / (3 * v[1][0]), v[0][5],
                    v[0][1], v[1][1], fuel ? v[0][2] : 0, fuel ? v[1][2] : 0, fuel ? v[0][3] / e : 0,
                    fuel ? v[1][3] / e : 0);
        };
    }

    record Core(OperatingCore core, int[][][] numbers) {
    }

    static Core build(Case which, int m) {
        int[][][] planes = new int[3][9][];
        List<String[]> rows = lines("geom").stream().filter(l -> l.length == 9 && l[0].matches("\\d+")).toList();
        for (int p = 0; p < 3; p++) {
            for (int y = 0; y < 9; y++) {
                planes[p][y] = java.util.Arrays.stream(rows.get(rows.size() - 27 + 9 * p + y)).mapToInt(Integer::parseInt).toArray();
            }
        }
        List<CrossSections> kinds = new ArrayList<>();
        List<Integer> below = new ArrayList<>();
        List<Double> share = new ArrayList<>();
        List<Double> rods = new ArrayList<>();
        int[][][] number = new int[LAYERS][9][9];
        for (int z = 0; z < LAYERS; z++) {
            int[][] plane = planes[z < 4 || z >= LAYERS - 4 ? 0 : z == 4 ? 1 : 2];
            for (int y = 0; y < 9; y++) {
                for (int x = 0; x < 9; x++) {
                    number[z][y][x] = -1;
                    if (plane[y][x] == 0) {
                        continue;
                    }
                    number[z][y][x] = kinds.size();
                    kinds.add(composition(plane[y][x]));
                    below.add(z == 0 ? -1 : number[z - 1][y][x]);
                    share.add((x == 0 ? 0.5 : 1) * (y == 0 ? 0.5 : 1));
                    int bank = BANKS[y][x];
                    double tip = bank == 0 ? 1e9 : 37.7 + 1.5942237 * which.banks[bank - 1];
                    rods.add(Math.clamp(((z + 1) * LAYER - tip) / LAYER, 0.0, 1.0));
                }
            }
        }
        Material[] none = new Material[kinds.size()];
        CoreModel grid = new CoreModel(m * 17 / 2, m * 17 / 2, LAYERS, ASSEMBLY / m, LAYER, none)
                .allEdges(CoreModel.ZERO_FLUX)
                .edge(CoreModel.Side.X_MIN, CoreModel.MIRROR).edge(CoreModel.Side.Y_MIN, CoreModel.MIRROR);
        for (int z = 0; z < LAYERS; z++) {
            for (int j = 0; j < grid.ny(); j++) {
                for (int i = 0; i < grid.nx(); i++) {
                    int block = number[z][(j + m / 2) / m][(i + m / 2) / m];
                    if (block >= 0) {
                        grid.set(i, j, z, block);
                    }
                }
            }
        }
        OperatingCore core = new OperatingCore(grid, kinds.toArray(CrossSections[]::new),
                below.stream().mapToInt(Integer::intValue).toArray(),
                share.stream().mapToDouble(Double::doubleValue).toArray(), LAYER / 100, WaterTable.pwr(), PIN);
        core.setRods(rods.stream().mapToDouble(Double::doubleValue).toArray());
        return new Core(core, number);
    }

    static OperatingCore.Settings settings(Case which) {
        return new OperatingCore.Settings(QUARTER_POWER * which.powerShare, 559.15, 82.12102, 1000, true);
    }

    public static void main(String[] args) {
        for (int m : new int[] {2, 4}) {
            for (Case which : Case.values()) {
                long from = System.nanoTime();
                OperatingCore.State s = build(which, m).core().solve(settings(which));
                double hottest = 0;
                double outlet = 0;
                double doppler = 0;
                for (int b = 0; b < s.watts().length; b++) {
                    outlet = Math.max(outlet, s.water()[b].temperature());
                    if (s.fuel()[b] != null) {
                        hottest = Math.max(hottest, s.fuel()[b].centre());
                    }
                }
                System.out.printf("%s m=%d boron %.1f (ref %.1f) k %.6f hottest %.0f K water %.1f K rounds %d %.1f s%n", which, m,
                        s.boron(), which.boron, s.solution().k(), hottest, outlet, s.steps(), (System.nanoTime() - from) / 1e9);
            }
        }
    }
}
