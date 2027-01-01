package com.example.nuclearmod.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class NodalTest {
    private static Solution solve(CoreModel model) {
        return DiffusionSolver.solve(model, SolverOptions.NODAL, null);
    }

    @Test
    void endlessFuel() {
        for (Material m : new Material[] {IaeaBenchmark.OUTER_FUEL, IaeaBenchmark.INNER_FUEL, IaeaBenchmark.INNER_ROD}) {
            CoreModel model = CoreModel.fromBlocks(new int[3][4][5], 20, 1, m).allEdges(CoreModel.MIRROR);
            assertEquals(m.kInfinity(), solve(model).k(), 1e-6);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 4, 10})
    void slabIsExactOnLargeCells(int blocks) {
        Material m = IaeaBenchmark.INNER_FUEL;
        CoreModel model = CoreModel.fromBlocks(new int[1][1][blocks], 20, 1, m).allEdges(CoreModel.MIRROR)
                .edge(CoreModel.Side.X_MIN, CoreModel.ZERO_FLUX).edge(CoreModel.Side.X_MAX, CoreModel.ZERO_FLUX);
        double b2 = Math.pow(Math.PI / (20 * blocks), 2);
        double fast = m.sa1() + m.s12() + m.d1() * b2;
        double exact = (m.nsf1() + m.nsf2() * m.s12() / (m.sa2() + m.d2() * b2)) / fast;
        Solution s = solve(model);
        assertTrue(s.isNodal());
        assertEquals(exact, s.k(), 2e-6);
    }

    @ParameterizedTest
    @CsvSource({"true, 1, 15, 0.01", "true, 2, 5, 0.005", "false, 1, 20, 0.01"})
    void iaeaOnWholeBlocks(boolean flat, int m, double pcm, double power) {
        Solution s = solve(IaeaBenchmark.blocks(flat, m));
        assertTrue(s.isNodal());
        assertEquals(flat ? IaeaBenchmark.K_2D : IaeaBenchmark.K_3D, s.k(), pcm * 1e-5);
        double[] error = IaeaBenchmark.compare(IaeaBenchmark.blockPowers(s, m),
                flat ? IaeaBenchmark.POWER_2D : IaeaBenchmark.POWER_3D);
        assertTrue(error[0] < power, "worst power error " + error[0]);
        assertEquals(s.k(), s.balanceK(), 1e-6);
    }

    @ParameterizedTest
    @EnumSource(NeacrpBenchmark.Case.class)
    void criticalBoronOnCoarseCells(NeacrpBenchmark.Case which) {
        OperatingCore.State s = NeacrpBenchmark.build(which, 2).core().solve(NeacrpBenchmark.settings(which));
        assertTrue(s.solution().isNodal());
        assertEquals(which.boron, s.boron(), 5);
    }

    @Test
    void quarterCoreMatchesWholeCore() {
        assertEquals(solve(IaeaBenchmark.blocks(true, 2)).k(), solve(IaeaBenchmark.model2d(1)).k(), 1e-6);
    }

    @Test
    void warmStartGivesTheSameAnswer() {
        CoreModel model = IaeaBenchmark.blocks(true, 1);
        Solution cold = solve(model);
        CoreModel changed = IaeaBenchmark.blocks(true, 1);
        changed.set(8, 8, 0, 0);
        Solution warm = DiffusionSolver.solve(changed, SolverOptions.NODAL, cold);
        assertEquals(solve(changed).k(), warm.k(), 1e-6);
        assertTrue(Math.abs(warm.k() - cold.k()) > 1e-5);
        assertThrows(RuntimeException.class,
                () -> DiffusionSolver.solve(IaeaBenchmark.blocks(true, 2), SolverOptions.NODAL, cold));
    }

    @Test
    void randomLayouts() {
        Random seeds = new Random(7);
        int tried = 0;
        int plain = 0;
        while (tried < 150) {
            CoreModel model = DiffusionSolverTest.randomLayout(new Random(seeds.nextLong()));
            if (model == null || model.nz() * model.cellHeight() < 30) {
                continue;
            }
            Solution s = solve(model);
            tried++;
            plain += s.isNodal() ? 0 : 1;
            assertEquals(s.k(), s.balanceK(), 1e-5);
            double plainK = DiffusionSolver.solve(model).k();
            assertEquals(plainK, s.k(), 0.2, "far from the plain answer");
            assertTrue(s.residual() < 1e-5);
        }
        assertTrue(plain <= 3, plain + " layouts did not settle");
    }

    @Test
    void noFuel() {
        CoreModel model = CoreModel.fromBlocks(new int[2][2][2], 20, 1, IaeaBenchmark.REFLECTOR);
        assertThrows(SolverException.class, () -> solve(model));
        assertFalse(DiffusionSolver.solve(IaeaBenchmark.blocks(true, 1)).isNodal());
    }
}
