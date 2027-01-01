package com.example.nuclearmod.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class IaeaBenchmarkTest {
    private static final double PRINTED_K = 1.5e-5;

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 4, 8})
    void k2dMatchesVenture(int cellsPer10) {
        Solution s = DiffusionSolver.solve(IaeaBenchmark.model2d(cellsPer10));
        assertEquals(IaeaBenchmark.ventureK2d(cellsPer10), s.k(), PRINTED_K);
    }

    @Test
    void slowFlux2dMatchesVenture() {
        CoreModel model = IaeaBenchmark.model2d(2);
        double[] power = IaeaBenchmark.assemblyPowers(model, DiffusionSolver.solve(model));
        double average = 1e4 / (0.135 * 17_700);
        for (int a = 0; a < power.length; a++) {
            double flux = IaeaBenchmark.VENTURE_SLOW_FLUX_2D_5CM[a];
            if (!Double.isNaN(flux)) {
                assertEquals(flux, power[a] * average, 0.004 * flux, "assembly " + (a + 1));
            }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 4})
    void k3dMatchesVenture(int cellsPer10) {
        Solution s = DiffusionSolver.solve(IaeaBenchmark.model3d(cellsPer10));
        assertEquals(IaeaBenchmark.ventureK3d(cellsPer10), s.k(), PRINTED_K);
    }

    @ParameterizedTest
    @CsvSource({"1, 15", "2, 26", "4, 0"})
    void powers3dMatchVenture(int cellsPer10, int misprint) {
        CoreModel model = IaeaBenchmark.model3d(cellsPer10);
        double[] power = IaeaBenchmark.assemblyPowers(model, DiffusionSolver.solve(model));
        double[] venture = IaeaBenchmark.venturePower3d(cellsPer10);
        for (int a = 0; a < power.length; a++) {
            if (!Double.isNaN(venture[a]) && a + 1 != misprint) {
                assertEquals(venture[a], power[a], 6e-4, "assembly " + (a + 1));
            }
        }
    }

    @Test
    void plainAndFastAgree() {
        for (CoreModel model : new CoreModel[] {IaeaBenchmark.model2d(2), IaeaBenchmark.model3d(1)}) {
            Solution plain = DiffusionSolver.solve(model, SolverOptions.PLAIN.withTolerances(1e-12, 1e-9), null);
            Solution fast = DiffusionSolver.solve(model, SolverOptions.FAST.withTolerances(1e-12, 1e-9), null);
            assertEquals(plain.k(), fast.k(), 1e-9);
            double[] worst = IaeaBenchmark.compare(IaeaBenchmark.assemblyPowers(model, fast),
                    IaeaBenchmark.assemblyPowers(model, plain));
            assertTrue(worst[0] < 1e-6, "powers differ by " + worst[0]);
        }
    }
}
