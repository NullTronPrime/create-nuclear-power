package com.example.nuclearmod.solver;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class DiffusionSolverTest {
    private static final Material FUEL = IaeaBenchmark.INNER_FUEL;
    private static final Material FAST_FISSION =
            Material.withDefaultNu("Fast fission", 1.4, 0.37, 0.018, 0.009, 0.08, 0.006, 0.12);

    private static SolverOptions tight(SolverOptions.Method method) {
        return new SolverOptions(method, 1e-12, 1e-10, 20_000);
    }

    @ParameterizedTest
    @EnumSource(value = SolverOptions.Method.class, names = {"PLAIN", "FAST"})
    void endlessFuel(SolverOptions.Method method) {
        for (Material material : List.of(FUEL, FAST_FISSION)) {
            CoreModel model = new CoreModel(5, 4, 3, 7, material).allEdges(CoreModel.MIRROR);
            model.fill(0);
            assertEquals(material.kInfinity(), DiffusionSolver.solve(model, tight(method), null).k(), 1e-10);
        }
        assertEquals(1.0588235294, FUEL.kInfinity(), 1e-10);
    }

    private static double boxK(Material m, double h, int... cells) {
        double b2 = 0;
        for (int n : cells) {
            b2 += 2 / (h * h) * (1 - Math.cos(Math.PI / n));
        }
        return (m.nsf1() + m.nsf2() * m.s12() / (m.sa2() + m.d2() * b2)) / (m.d1() * b2 + m.sa1() + m.s12());
    }

    @ParameterizedTest
    @EnumSource(value = SolverOptions.Method.class, names = {"PLAIN", "FAST"})
    void bareBoxFlat(SolverOptions.Method method) {
        CoreModel model = new CoreModel(6, 8, 1, 20, FUEL).allEdges(CoreModel.ZERO_FLUX)
                .edge(CoreModel.Side.Z_MIN, CoreModel.MIRROR).edge(CoreModel.Side.Z_MAX, CoreModel.MIRROR);
        model.fill(0);
        double k = DiffusionSolver.solve(model, tight(method), null).k();
        assertEquals(boxK(FUEL, 20, 6, 8), k, 1e-9);
        assertEquals(1.00103684951, k, 1e-9);
    }

    @ParameterizedTest
    @EnumSource(value = SolverOptions.Method.class, names = {"PLAIN", "FAST"})
    void bareBox3d(SolverOptions.Method method) {
        CoreModel model = new CoreModel(9, 12, 15, 10, FAST_FISSION).allEdges(CoreModel.ZERO_FLUX);
        model.fill(0);
        assertEquals(boxK(FAST_FISSION, 10, 9, 12, 15), DiffusionSolver.solve(model, tight(method), null).k(), 1e-9);
    }

    @Test
    void doesNotStopEarly() {
        CoreModel model = new CoreModel(24, 24, 24, 5, FUEL).allEdges(CoreModel.ZERO_FLUX);
        model.fill(0);
        Solution s = DiffusionSolver.solve(model);
        assertEquals(boxK(FUEL, 5, 24, 24, 24), s.k(), 1e-6);
        assertTrue(s.residual() < 1e-5);
    }

    @Test
    void tallCells() {
        CoreModel model = new CoreModel(8, 8, 6, 10, 20, FUEL).allEdges(CoreModel.ZERO_FLUX);
        model.fill(0);
        double b2 = 4 / 100.0 * (1 - Math.cos(Math.PI / 8)) + 2 / 400.0 * (1 - Math.cos(Math.PI / 6));
        double exact = FUEL.nsf2() * FUEL.s12() / (FUEL.sa2() + FUEL.d2() * b2)
                / (FUEL.d1() * b2 + FUEL.sa1() + FUEL.s12());
        assertEquals(exact, DiffusionSolver.solve(model, tight(SolverOptions.Method.FAST), null).k(), 1e-9);
    }

    @Test
    void boxErrorFallsWithCellSizeSquared() {
        double side = 120;
        double b2 = 3 * Math.pow(Math.PI / side, 2);
        double exact = FUEL.nsf2() * FUEL.s12() / (FUEL.sa2() + FUEL.d2() * b2)
                / (FUEL.d1() * b2 + FUEL.sa1() + FUEL.s12());
        double[] error = new double[3];
        for (int r = 0; r < 3; r++) {
            int n = 6 << r;
            CoreModel model = new CoreModel(n, n, n, side / n, FUEL).allEdges(CoreModel.ZERO_FLUX);
            model.fill(0);
            error[r] = DiffusionSolver.solve(model, tight(SolverOptions.Method.FAST), null).k() - exact;
        }
        assertEquals(4, error[0] / error[1], 0.1);
        assertEquals(4, error[1] / error[2], 0.03);
    }

    @Test
    void mirrorEqualsWholeCore() {
        CoreModel half = new CoreModel(5, 6, 1, 15, FUEL).allEdges(CoreModel.VACUUM)
                .edge(CoreModel.Side.X_MIN, CoreModel.MIRROR);
        CoreModel whole = new CoreModel(10, 6, 1, 15, FUEL).allEdges(CoreModel.VACUUM);
        half.fill(0);
        whole.fill(0);
        SolverOptions options = tight(SolverOptions.Method.FAST);
        assertEquals(DiffusionSolver.solve(whole, options, null).k(), DiffusionSolver.solve(half, options, null).k(), 1e-10);
    }

    @Test
    void emptyCellsActAsEdge() {
        CoreModel small = new CoreModel(4, 5, 6, 12, FUEL).allEdges(0.4692);
        small.fill(0);
        CoreModel padded = new CoreModel(6, 7, 8, 12, FUEL).allEdges(0.4692);
        for (int k = 0; k < 6; k++) {
            for (int j = 0; j < 5; j++) {
                for (int i = 0; i < 4; i++) {
                    padded.set(i + 1, j + 1, k + 1, 0);
                }
            }
        }
        SolverOptions options = tight(SolverOptions.Method.FAST);
        assertEquals(DiffusionSolver.solve(small, options, null).k(), DiffusionSolver.solve(padded, options, null).k(), 1e-10);
    }

    @Test
    void sameInputGivesIdenticalOutput() {
        CoreModel model = IaeaBenchmark.model2d(2);
        Solution a = DiffusionSolver.solve(model);
        Solution b = DiffusionSolver.solve(IaeaBenchmark.model2d(2));
        assertEquals(a.k(), b.k(), 0);
        assertArrayEquals(IaeaBenchmark.assemblyPowers(model, a), IaeaBenchmark.assemblyPowers(model, b), 0);
    }

    @Test
    void startingFromTheAnswerIsQuick() {
        CoreModel model = IaeaBenchmark.model2d(2);
        Solution cold = DiffusionSolver.solve(model);
        Solution warm = DiffusionSolver.solve(model, SolverOptions.FAST, cold);
        assertEquals(cold.k(), warm.k(), 2e-7);
        assertTrue(warm.outerSteps() < cold.outerSteps() / 3, warm.outerSteps() + " against " + cold.outerSteps());
    }

    @Test
    void powerScaling() {
        CoreModel model = CoreModel.fromBlocks(new int[][][] {{{0, 0}, {0, -1}}}, 20, 2, FUEL);
        Solution solution = DiffusionSolver.solve(model);
        double scale = solution.scaleForPower(150_000);
        double watts = 0;
        for (int k = 0; k < model.nz(); k++) {
            for (int j = 0; j < model.ny(); j++) {
                for (int i = 0; i < model.nx(); i++) {
                    watts += scale * solution.fissionRate(i, j, k) * Solution.ENERGY_PER_FISSION * 1000;
                }
            }
        }
        assertEquals(150_000, watts, 1e-6);
        assertEquals(0, solution.slowFlux(3, 3, 0), 0);
    }

    @Test
    void noFuelIsAnError() {
        CoreModel model = new CoreModel(3, 3, 3, 20, IaeaBenchmark.REFLECTOR);
        model.fill(0);
        assertThrows(SolverException.class, () -> DiffusionSolver.solve(model));
    }

    @ParameterizedTest
    @CsvSource({"1", "2"})
    void balanceAndResidualAgree(int cellsPer10) {
        Solution s = DiffusionSolver.solve(IaeaBenchmark.model3d(cellsPer10));
        assertEquals(s.k(), s.balanceK(), 1e-6);
        assertTrue(s.residual() < 1e-5, "residual " + s.residual());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 100, 200, 300})
    void randomLayouts(int firstSeed) {
        for (int seed = firstSeed; seed < firstSeed + 100; seed++) {
            CoreModel model = randomLayout(new Random(seed));
            if (model == null) {
                continue;
            }
            Solution fast = DiffusionSolver.solve(model);
            assertTrue(fast.residual() < 1e-6, "seed " + seed);
            assertEquals(fast.k(), fast.balanceK(), 1e-6, "seed " + seed);
            if (seed % 10 == 0) {
                Solution plain = DiffusionSolver.solve(model,
                        new SolverOptions(SolverOptions.Method.PLAIN, 1e-10, 1e-8, 20_000), null);
                assertEquals(plain.k(), fast.k(), 1e-6, "seed " + seed);
            }
        }
    }

    static CoreModel randomLayout(Random random) {
        int[][][] blocks = new int[1 + random.nextInt(8)][3 + random.nextInt(11)][3 + random.nextInt(11)];
        double reflector = random.nextDouble() * 0.7;
        double holes = random.nextDouble() * 0.3;
        boolean fuel = false;
        for (int[][] layer : blocks) {
            for (int[] row : layer) {
                for (int i = 0; i < row.length; i++) {
                    if (random.nextDouble() < reflector) {
                        row[i] = 3 + random.nextInt(2);
                    } else if (random.nextDouble() < holes) {
                        row[i] = -1;
                    } else {
                        row[i] = random.nextInt(3);
                        fuel = true;
                    }
                }
            }
        }
        return fuel ? CoreModel.fromBlocks(blocks, 20, 1 + random.nextInt(2), IaeaBenchmark.OUTER_FUEL,
                IaeaBenchmark.INNER_FUEL, IaeaBenchmark.INNER_ROD, IaeaBenchmark.REFLECTOR,
                IaeaBenchmark.REFLECTOR_ROD) : null;
    }

    @Test
    void solverDoesNotTouchTheGame() throws IOException {
        try (var files = Files.list(Path.of("src/main/java/com/example/nuclearmod/solver"))) {
            for (Path file : files.toList()) {
                for (String line : Files.readAllLines(file)) {
                    assertTrue(!line.startsWith("import ") || line.startsWith("import java."), file + ": " + line);
                }
            }
        }
    }
}
