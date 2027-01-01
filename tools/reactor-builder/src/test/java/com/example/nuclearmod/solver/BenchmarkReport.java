package com.example.nuclearmod.solver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.IntFunction;
import java.util.function.IntToDoubleFunction;

public final class BenchmarkReport {
    private record Run(int cellsPer10, int cells, double k, double[] power, double seconds, Solution solution) {
    }

    private static final StringBuilder OUT = new StringBuilder();

    private BenchmarkReport() {
    }

    public static void main(String[] args) throws IOException {
        for (int warmUp = 0; warmUp < 5; warmUp++) {
            DiffusionSolver.solve(IaeaBenchmark.model3d(1));
            DiffusionSolver.solve(IaeaBenchmark.model3d(1), SolverOptions.PLAIN, null);
        }
        line("# Solver benchmark results");
        line("");
        line("Written by `gradlew reactorBenchmark`.");
        line("");
        line("Java %s, %s, one thread. Power errors are over fuel assemblies.",
                System.getProperty("java.version"), System.getenv().getOrDefault("PROCESSOR_IDENTIFIER", "unknown CPU"));
        List<Run> flat = study("IAEA 2D", IaeaBenchmark::model2d, new int[] {1, 2, 4, 8, 16}, IaeaBenchmark.K_2D,
                IaeaBenchmark::ventureK2d, IaeaBenchmark.POWER_2D, c -> null);
        List<Run> full = study("IAEA 3D", IaeaBenchmark::model3d, new int[] {1, 2, 4, 6, 8}, IaeaBenchmark.K_3D,
                IaeaBenchmark::ventureK3d, IaeaBenchmark.POWER_3D, IaeaBenchmark::venturePower3d);
        powers("IAEA 2D", flat, IaeaBenchmark.POWER_2D);
        powers("IAEA 3D", full, IaeaBenchmark.POWER_3D);
        methods();
        nodal();
        gameSize();
        if (args.length > 0) {
            Path file = Path.of(args[0]);
            Files.createDirectories(file.getParent());
            Files.writeString(file, OUT);
        }
    }

    private static List<Run> study(String name, IntFunction<CoreModel> build, int[] meshes, double referenceK,
                                   IntToDoubleFunction ventureK, double[] reference, IntFunction<double[]> venturePower) {
        line("");
        line("## %s: reference k = %.5f", name, referenceK);
        line("");
        line("| Cell, cm | Cells in grid | k | Error, pcm | VENTURE k, same mesh | Worst power error | RMS power error "
                + "| Worst against VENTURE, same mesh | Time, s | Steps outer / inner | Residual |");
        line("|---|---|---|---|---|---|---|---|---|---|---|");
        List<Run> runs = new ArrayList<>();
        for (int mesh : meshes) {
            CoreModel model = build.apply(mesh);
            long begin = System.nanoTime();
            Solution s = DiffusionSolver.solve(model);
            double seconds = (System.nanoTime() - begin) / 1e9;
            double[] power = IaeaBenchmark.assemblyPowers(model, s);
            runs.add(new Run(mesh, model.cellCount(), s.k(), power, seconds, s));
            double[] error = IaeaBenchmark.compare(power, reference);
            double[] venture = venturePower.apply(mesh);
            line("| %s | %,d | %.6f | %+.1f | %s | %.2f%% | %.2f%% | %s | %.3f | %d / %d | %.0e |",
                    model.nz() == 1 ? text("%.3f", model.cellSize())
                            : text("%.2f x %.2f tall", model.cellSize(), model.cellHeight()),
                    model.cellCount(), s.k(), (s.k() - referenceK) * 1e5,
                    Double.isNaN(ventureK.applyAsDouble(mesh)) ? "-" : text("%.5f", ventureK.applyAsDouble(mesh)),
                    100 * error[0], 100 * error[1],
                    venture == null ? "-" : text("%.2f%%", 100 * IaeaBenchmark.compare(power, venture)[0]),
                    seconds, s.outerSteps(), s.innerSteps(), s.residual());
        }
        line("");
        line("Two meshes combined, assuming the error falls with cell size squared (Richardson):");
        line("");
        line("| Cells, cm | k | Error, pcm | Worst power error | RMS power error | Time for both, s |");
        line("|---|---|---|---|---|---|");
        for (int r = 1; r < runs.size(); r++) {
            Run coarse = runs.get(r - 1);
            Run fine = runs.get(r);
            double[] power = new double[fine.power.length];
            for (int a = 0; a < power.length; a++) {
                power[a] = extrapolate(coarse, fine, coarse.power[a], fine.power[a]);
            }
            double k = extrapolate(coarse, fine, coarse.k, fine.k);
            double[] error = IaeaBenchmark.compare(power, reference);
            line("| %.3f + %.3f | %.6f | %+.1f | %.2f%% | %.2f%% | %.3f |", 10.0 / coarse.cellsPer10, 10.0 / fine.cellsPer10,
                    k, (k - referenceK) * 1e5, 100 * error[0], 100 * error[1], coarse.seconds + fine.seconds);
        }
        return runs;
    }

    private static double extrapolate(Run coarse, Run fine, double a, double b) {
        double ratio = Math.pow((double) fine.cellsPer10 / coarse.cellsPer10, 2);
        return b + (b - a) / (ratio - 1);
    }

    private static void powers(String name, List<Run> runs, double[] reference) {
        line("");
        line("## %s: assembly powers", name);
        line("");
        StringBuilder head = new StringBuilder("| Assembly | Reference |");
        StringBuilder rule = new StringBuilder("|---|---|");
        for (Run run : runs) {
            head.append(text(" %.3f cm |", 10.0 / run.cellsPer10));
            rule.append("---|");
        }
        line("%s", head + " Finest error |");
        line("%s", rule + "---|");
        for (int a = 0; a < reference.length; a++) {
            if (Double.isNaN(reference[a])) {
                continue;
            }
            StringBuilder row = new StringBuilder(text("| %d | %.4f |", a + 1, reference[a]));
            for (Run run : runs) {
                row.append(text(" %.4f |", run.power[a]));
            }
            line("%s", row + text(" %+.2f%% |", 100 * (runs.get(runs.size() - 1).power[a] / reference[a] - 1)));
        }
    }

    private static void methods() {
        line("");
        line("## Plain against fast method");
        line("");
        line("| Problem | Plain k | Fast k | Plain time, s | Fast time, s | Plain outer steps | Fast outer steps |");
        line("|---|---|---|---|---|---|---|");
        for (int[] c : new int[][] {{2, 1}, {2, 2}, {2, 4}, {3, 1}, {3, 2}}) {
            CoreModel model = c[0] == 2 ? IaeaBenchmark.model2d(c[1]) : IaeaBenchmark.model3d(c[1]);
            long t0 = System.nanoTime();
            Solution plain = DiffusionSolver.solve(model, SolverOptions.PLAIN, null);
            long t1 = System.nanoTime();
            Solution fast = DiffusionSolver.solve(model, SolverOptions.FAST, null);
            long t2 = System.nanoTime();
            line("| %dD, %.2f cm | %.7f | %.7f | %.3f | %.3f | %d | %d |", c[0], model.cellSize(), plain.k(), fast.k(),
                    (t1 - t0) / 1e9, (t2 - t1) / 1e9, plain.outerSteps(), fast.outerSteps());
        }
    }

    private static void gameSize() {
        int[][][] blocks = new int[10][15][15];
        for (int z = 0; z < 10; z++) {
            for (int y = 0; y < 15; y++) {
                for (int x = 0; x < 15; x++) {
                    boolean core = z > 0 && z < 9 && Math.hypot(x - 7, y - 7) < 6.8;
                    boolean rod = core && z > 5 && x % 4 == 3 && y % 4 == 3;
                    blocks[z][y][x] = rod ? 2 : core ? (Math.hypot(x - 7, y - 7) > 5 ? 0 : 1) : 3;
                }
            }
        }
        line("");
        line("## Largest game core: 13 x 13 x 8 blocks plus reflector");
        line("");
        line("IAEA constants stand in for the mod's own. Block power errors are against the plain method on two very fine");
        line("meshes combined (m = 8 and 10). Times are the middle of 5 runs, or one run from m = 4 on.");
        line("Warm = one more rod block added, starting from the last flux.");
        line("");
        line("| Method | m | Cell, cm | Cells | k | Worst block power error | RMS block power error | Cold, ms | Warm, ms |");
        line("|---|---|---|---|---|---|---|---|---|");
        List<String> rows = new ArrayList<>();
        List<double[]> powers = new ArrayList<>();
        for (SolverOptions options : new SolverOptions[] {SolverOptions.NODAL, SolverOptions.FAST}) {
            for (int m : options == SolverOptions.NODAL ? new int[] {1, 2, 3} : new int[] {1, 2, 3, 4, 6, 8, 10}) {
                CoreModel model = build(blocks, m);
                blocks[5][7][7] = 2;
                CoreModel changed = build(blocks, m);
                blocks[5][7][7] = 1;
                int runs = m > 3 ? 1 : 5;
                double[] cold = new double[runs];
                double[] warm = new double[runs];
                Solution s = null;
                for (int run = 0; run < runs; run++) {
                    long t0 = System.nanoTime();
                    s = DiffusionSolver.solve(model, options, null);
                    long t1 = System.nanoTime();
                    if (m < 8) {
                        DiffusionSolver.solve(changed, options, s);
                    }
                    cold[run] = (t1 - t0) / 1e6;
                    warm[run] = (System.nanoTime() - t1) / 1e6;
                }
                Arrays.sort(cold);
                Arrays.sort(warm);
                powers.add(s.relativePower((i, j, k) -> (k / m * 15 + j / m) * 15 + i / m, 2250));
                rows.add(text("| %s | %d | %.2f | %,d | %.5f | %%.2f%%%% | %%.2f%%%% | %.1f | %s |",
                        options == SolverOptions.NODAL ? "nodal" : "plain", m, model.cellSize(), model.cellCount(), s.k(),
                        cold[runs / 2], m < 8 ? text("%.1f", warm[runs / 2]) : "-"));
            }
        }
        double[] fine = powers.get(powers.size() - 1);
        double[] coarse = powers.get(powers.size() - 2);
        double[] best = new double[2250];
        for (int b = 0; b < best.length; b++) {
            best[b] = fine[b] + (fine[b] - coarse[b]) / (100.0 / 64.0 - 1);
        }
        for (int r = 0; r < rows.size(); r++) {
            double[] error = IaeaBenchmark.compare(powers.get(r), best);
            line(rows.get(r), 100 * error[0], 100 * error[1]);
        }
    }

    private static void nodal() {
        line("");
        line("## Nodal against plain on game blocks");
        line("");
        line("The IAEA cores built whole from 20 cm blocks, m x m x m cells in each (m x m in 2D).");
        line("");
        line("| Problem | Method | m | k | Error, pcm | Worst power error | RMS power error | Time, s |");
        line("|---|---|---|---|---|---|---|---|");
        for (boolean flat : new boolean[] {true, false}) {
            for (SolverOptions options : new SolverOptions[] {SolverOptions.FAST, SolverOptions.NODAL}) {
                for (int m : flat ? new int[] {1, 2, 4} : new int[] {1, 2}) {
                    CoreModel model = IaeaBenchmark.blocks(flat, m);
                    DiffusionSolver.solve(model, options, null);
                    long begin = System.nanoTime();
                    Solution s = DiffusionSolver.solve(model, options, null);
                    double seconds = (System.nanoTime() - begin) / 1e9;
                    double[] error = IaeaBenchmark.compare(IaeaBenchmark.blockPowers(s, m),
                            flat ? IaeaBenchmark.POWER_2D : IaeaBenchmark.POWER_3D);
                    line("| %s | %s | %d | %.5f | %+.1f | %.2f%% | %.2f%% | %.3f |", flat ? "2D" : "3D",
                            options == SolverOptions.NODAL ? "nodal" : "plain", m, s.k(),
                            (s.k() - (flat ? IaeaBenchmark.K_2D : IaeaBenchmark.K_3D)) * 1e5, 100 * error[0], 100 * error[1],
                            seconds);
                }
            }
        }
    }

    private static CoreModel build(int[][][] blocks, int m) {
        return CoreModel.fromBlocks(blocks, 20, m, IaeaBenchmark.OUTER_FUEL, IaeaBenchmark.INNER_FUEL,
                IaeaBenchmark.INNER_ROD, IaeaBenchmark.REFLECTOR);
    }

    private static String text(String format, Object... args) {
        return String.format(Locale.ROOT, format, args);
    }

    private static void line(String format, Object... args) {
        String s = args.length == 0 ? format : text(format, args);
        System.out.println(s);
        OUT.append(s).append('\n');
    }
}
