package com.example.nuclearmod.solver;

final class IaeaBenchmark {

    static final double GAMMA = 0.4692;
    static final double BUCKLING_2D = 8.0e-5;
    static final int ASSEMBLIES = 9;

    static final double K_2D = 1.02959;
    static final double K_3D = 1.02903;

    static final Material OUTER_FUEL =
            Material.withDefaultNu("Outer fuel", 1.5, 0.4, 0.02, 0.01, 0.080, 0.0, 0.135);
    static final Material INNER_FUEL =
            Material.withDefaultNu("Inner fuel", 1.5, 0.4, 0.02, 0.01, 0.085, 0.0, 0.135);
    static final Material INNER_ROD =
            Material.withDefaultNu("Inner fuel + rod", 1.5, 0.4, 0.02, 0.01, 0.130, 0.0, 0.135);
    static final Material REFLECTOR =
            Material.withDefaultNu("Reflector", 2.0, 0.3, 0.04, 0.0, 0.010, 0.0, 0.0);
    static final Material REFLECTOR_ROD =
            Material.withDefaultNu("Reflector + rod", 2.0, 0.3, 0.04, 0.0, 0.055, 0.0, 0.0);

    static final Material[] PALETTE = {
            OUTER_FUEL, INNER_FUEL, INNER_ROD, REFLECTOR, REFLECTOR_ROD
    };

    private static final int[][] MAP = {
            {3, 2, 2, 2, 3, 2, 2, 1, 4},
            {2, 2, 2, 2, 2, 2, 2, 1, 4},
            {2, 2, 2, 2, 2, 2, 1, 1, 4},
            {2, 2, 2, 2, 2, 2, 1, 4, 4},
            {3, 2, 2, 2, 3, 1, 1, 4, 0},
            {2, 2, 2, 2, 1, 1, 4, 4, 0},
            {2, 2, 1, 1, 1, 4, 4, 0, 0},
            {1, 1, 1, 4, 4, 4, 0, 0, 0},
            {4, 4, 4, 4, 0, 0, 0, 0, 0}
    };

    private IaeaBenchmark() {
    }

    static CoreModel model2d(int refine) {
        if (refine < 1) {
            throw new IllegalArgumentException("refine must be at least 1");
        }
        int n = 17 * refine;
        CoreModel model = grid(n, 1, 10.0 / refine, 1.0)
                .axialBuckling(BUCKLING_2D)
                .edge(CoreModel.Side.Z_MIN, 0.0)
                .edge(CoreModel.Side.Z_MAX, 0.0);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                int material = MAP[assembly(y, model.h)][assembly(x, model.h)];
                if (material != 0) {
                    model.set(x, y, 0, material - 1);
                }
            }
        }
        return model;
    }

    static CoreModel model3d(int refine) {
        if (refine < 1) {
            throw new IllegalArgumentException("refine must be at least 1");
        }
        int n = 17 * refine;
        double hz = 20.0 / refine;
        int nz = (int) Math.round(380.0 / hz);
        CoreModel model = grid(n, nz, 10.0 / refine, hz);
        for (int k = 0; k < nz; k++) {
            double z = (k + 0.5) * hz;
            for (int y = 0; y < n; y++) {
                for (int x = 0; x < n; x++) {
                    int ay = assembly(y, model.h);
                    int ax = assembly(x, model.h);
                    int material = MAP[ay][ax];
                    if (material == 0) {
                        continue;
                    }
                    boolean centre = ax == 2 && ay == 2;
                    boolean rodded = material == 3;
                    if (z < 20.0) {
                        material = 4;
                    } else if (z > 360.0) {
                        material = (centre || rodded) ? 5 : 4;
                    } else if (centre && z > 280.0) {
                        material = 3;
                    }
                    model.set(x, y, k, material - 1);
                }
            }
        }
        return model;
    }

    private static CoreModel grid(int n, int nz, double h, double hz) {
        if (Math.abs(n * h - 170.0) > 1.0e-9) {
            throw new IllegalArgumentException("Cells do not fit the assemblies");
        }
        return new CoreModel(n, n, nz, h, hz, PALETTE)
                .allEdges(GAMMA)
                .edge(CoreModel.Side.X_MIN, 0.0)
                .edge(CoreModel.Side.Y_MIN, 0.0);
    }

    private static int assembly(int cell, double h) {
        return (int) Math.floor(((cell + 0.5) * h + 10.0) / 20.0);
    }
}
