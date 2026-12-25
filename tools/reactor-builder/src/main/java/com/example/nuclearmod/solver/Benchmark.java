package com.example.nuclearmod.solver;

public final class Benchmark {

    private Benchmark() {
    }

    public static void main(String[] args) {
        int failures = 0;
        System.out.println("IAEA-2D reference k_eff = " + IaeaBenchmark.K_2D);
        System.out.println("Harmonic face average (current-conserving), mesh refinement:");
        for (int refine : new int[]{1, 2, 4, 8}) {
            CoreModel model = IaeaBenchmark.model2d(refine);
            long start = System.nanoTime();
            Solution solution = DiffusionSolver.solve(model);
            double ms = (System.nanoTime() - start) / 1e6;
            System.out.printf(java.util.Locale.ROOT,
                    "  refine=%d cells=%d k=%.9f diff=%+.3e outer=%d inner=%d ms=%.1f%n",
                    refine, model.cellCount(), solution.k(),
                    solution.k() - IaeaBenchmark.K_2D,
                    solution.outerSteps(), solution.innerSteps(), ms);
            if (refine == 8 && Math.abs(solution.k() - IaeaBenchmark.K_2D) > 1.0e-4) {
                failures++;
            }
        }

        SolverOptions arithmetic = SolverOptions.FAST
                .withFaceAveraging(FaceAveraging.ARITHMETIC)
                .withTolerances(1.0e-11, 1.0e-11)
                .withMaxOuter(2000);
        Solution py = DiffusionSolver.solve(IaeaBenchmark.model2d(1), arithmetic, null);
        System.out.printf(java.util.Locale.ROOT,
                "Arithmetic face average, 10 cm mesh: k=%.9f "
                        + "(converged Python 1.029582957, diff=%+.3e)%n",
                py.k(), py.k() - 1.029582957);
        if (Math.abs(py.k() - 1.029582957) > 5.0e-9) {
            failures++;
        }

        CoreModel threeD = IaeaBenchmark.model3d(1);
        long start = System.nanoTime();
        Solution s3 = DiffusionSolver.solve(threeD);
        double ms = (System.nanoTime() - start) / 1e6;
        System.out.printf(java.util.Locale.ROOT,
                "IAEA-3D reference k_eff = %.5f; cells=%d k=%.9f diff=%+.3e ms=%.1f%n",
                IaeaBenchmark.K_3D, threeD.cellCount(), s3.k(),
                s3.k() - IaeaBenchmark.K_3D, ms);
        if (Math.abs(s3.k() - IaeaBenchmark.K_3D) > 5.0e-4) {
            failures++;
        }

        System.out.println("Game 5x5x5 scoping core (vacuum boundaries):");
        for (double control : new double[]{0.0, 1.0}) {
            CoreModel game = GameCore.build5x5(new double[]{0.04, 0.04, 0.04, 0.04, 0.04},
                    control, 0.0, 0.01, false);
            Solution gs = DiffusionSolver.solve(game);
            System.out.printf(java.util.Locale.ROOT,
                    "  4%% fuel, control insertion %.0f: k=%.9f%n", control, gs.k());
        }

        if (failures != 0) {
            System.err.println(failures + " validation check(s) failed");
            System.exit(1);
        }
        System.out.println("All validation checks passed.");
    }
}
