package com.example.nuclearmod.solver;

final class IaeaBenchmark {
    static final double GAMMA = 0.4692;
    static final double BUCKLING_2D = 0.8e-4;

    static final Material OUTER_FUEL = Material.withDefaultNu("Outer fuel", 1.5, 0.4, 0.02, 0.01, 0.080, 0, 0.135);
    static final Material INNER_FUEL = Material.withDefaultNu("Inner fuel", 1.5, 0.4, 0.02, 0.01, 0.085, 0, 0.135);
    static final Material INNER_ROD = Material.withDefaultNu("Inner fuel + rod", 1.5, 0.4, 0.02, 0.01, 0.130, 0, 0.135);
    static final Material REFLECTOR = Material.withDefaultNu("Reflector", 2.0, 0.3, 0.04, 0, 0.010, 0, 0);
    static final Material REFLECTOR_ROD = Material.withDefaultNu("Reflector + rod", 2.0, 0.3, 0.04, 0, 0.055, 0, 0);
    private static final Material[] PALETTE = {OUTER_FUEL, INNER_FUEL, INNER_ROD, REFLECTOR, REFLECTOR_ROD};

    private static final int[][] MAP = {
            {3, 2, 2, 2, 3, 2, 2, 1, 4},
            {2, 2, 2, 2, 2, 2, 2, 1, 4},
            {2, 2, 2, 2, 2, 2, 1, 1, 4},
            {2, 2, 2, 2, 2, 2, 1, 4, 4},
            {3, 2, 2, 2, 3, 1, 1, 4, 0},
            {2, 2, 2, 2, 1, 1, 4, 4, 0},
            {2, 2, 1, 1, 1, 4, 4, 0, 0},
            {1, 1, 1, 4, 4, 4, 0, 0, 0},
            {4, 4, 4, 4, 0, 0, 0, 0, 0},
    };
    static final int ASSEMBLIES = MAP.length;
    private static final double WIDTH = 170;
    private static final double HEIGHT = 380;
    private static final double CORE_BOTTOM = 20;
    private static final double CORE_TOP = 360;
    private static final double ROD_TIP = 280;

    static final double K_2D = 1.02959;
    static final double K_3D = 1.02903;

    static double ventureK2d(int cellsPer10) {
        return switch (cellsPer10) {
            case 1 -> 1.02965;
            case 2 -> 1.02924;
            case 4 -> 1.02944;
            case 8 -> 1.02954;
            case 16 -> 1.02958;
            default -> Double.NaN;
        };
    }

    static double ventureK3d(int cellsPer10) {
        return switch (cellsPer10) {
            case 1 -> 1.02913;
            case 2 -> 1.02864;
            case 4 -> 1.02887;
            case 6 -> 1.02896;
            default -> Double.NaN;
        };
    }

    private static final double NONE = Double.NaN;

    static final double[] POWER_2D = {
            0.7456, 1.3097, 1.4537, 1.2107, 0.6100, 0.9351, 0.9343, 0.7549, NONE,
            1.4351, 1.4799, 1.3149, 1.0697, 1.0361, 0.9504, 0.7358, NONE,
            1.4694, 1.3451, 1.1792, 1.0705, 0.9752, 0.6921, NONE,
            1.1929, 0.9670, 0.9064, 0.8461, NONE, NONE,
            0.4706, 0.6856, 0.5972, NONE,
            0.5849, NONE, NONE,
            NONE};

    static final double[] VENTURE_SLOW_FLUX_2D_5CM = {
            3.202, 5.891, 6.446, 5.372, 2.531, 3.957, 3.797, 2.863, NONE,
            6.401, 6.548, 5.779, 4.647, 4.351, 3.848, 2.781, NONE,
            6.462, 5.860, 5.047, 4.450, 3.918, 2.494, NONE,
            5.162, 4.138, 3.726, 3.224, NONE, NONE,
            NONE, 2.780, 2.156, NONE,
            2.129, NONE, NONE,
            NONE};

    static final double[] POWER_3D = {
            0.729, 1.281, 1.422, 1.193, 0.610, 0.953, 0.959, 0.777, NONE,
            1.397, 1.432, 1.291, 1.072, 1.055, 0.976, 0.757, NONE,
            1.368, 1.311, 1.181, 1.089, 1.000, 0.711, NONE,
            1.178, 0.972, 0.923, 0.866, NONE, NONE,
            0.476, 0.700, 0.611, NONE,
            0.597, NONE, NONE,
            NONE};

    static double[] venturePower3d(int cellsPer10) {
        return switch (cellsPer10) {
            case 1 -> new double[] {
                    0.7356, 1.4485, 1.5651, 1.3178, 0.5802, 0.9707, 0.9101, 0.6574, NONE,
                    1.5604, 1.5742, 1.4045, 1.1406, 1.0619, 0.9537, 0.6366, NONE,
                    1.4797, 1.4030, 1.2226, 1.0755, 0.9420, 0.5459, NONE,
                    1.2480, 1.0083, 0.8970, 0.7383, NONE, NONE,
                    0.4244, 0.6720, 0.4725, NONE,
                    0.4717, NONE, NONE,
                    NONE};
            case 2 -> new double[] {
                    0.7500, 1.3780, 1.5080, 1.2657, 0.6058, 0.9631, 0.9317, 0.7056, NONE,
                    1.4903, 1.5158, 1.3557, 1.1119, 1.0575, 0.9438, 0.6850, NONE,
                    1.4369, 1.3657, 1.2067, 1.0810, 0.9602, 0.6138, NONE,
                    1.2180, 1.0252, 0.9062, 0.7898, NONE, NONE,
                    0.4542, 0.6783, 0.5284, NONE,
                    0.5210, NONE, NONE,
                    NONE};
            case 4 -> new double[] {
                    0.7367, 1.3138, 1.4508, 1.2181, 0.6092, 0.9569, 0.9500, 0.7522, NONE,
                    1.4278, 1.4595, 1.3121, 1.0852, 1.0555, 0.9643, 0.7318, NONE,
                    1.3914, 1.3292, 1.1894, 1.0859, 0.9855, 0.6761, NONE,
                    1.1913, 0.9790, 0.9168, 0.8390, NONE, NONE,
                    0.4685, 0.6924, 0.5812, NONE,
                    0.5699, NONE, NONE,
                    NONE};
            case 6 -> new double[] {
                    0.7325, 1.2957, 1.4347, 1.2044, 0.6098, 0.9548, 0.9551, 0.7659, NONE,
                    1.4109, 1.4441, 1.3002, 1.0779, 1.0553, 0.9707, 0.7460, NONE,
                    1.3786, 1.3192, 1.1847, 1.0877, 0.9935, 0.6953, NONE,
                    1.1841, 0.9753, 0.9204, 0.8541, NONE, NONE,
                    0.4727, 0.6969, 0.5976, NONE,
                    0.5852, NONE, NONE,
                    NONE};
            default -> null;
        };
    }

    private IaeaBenchmark() {
    }

    static CoreModel model2d(int cellsPer10) {
        int n = 17 * cellsPer10;
        CoreModel model = grid(n, 1, 10.0 / cellsPer10, 1).axialBuckling(BUCKLING_2D)
                .edge(CoreModel.Side.Z_MIN, CoreModel.MIRROR).edge(CoreModel.Side.Z_MAX, CoreModel.MIRROR);
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                int material = MAP[assembly(j, model.h)][assembly(i, model.h)];
                if (material != 0) {
                    model.set(i, j, 0, material - 1);
                }
            }
        }
        return model;
    }

    static CoreModel model3d(int cellsPer10) {
        int n = 17 * cellsPer10;
        double hz = 20.0 / cellsPer10;
        CoreModel model = grid(n, (int) Math.round(HEIGHT / hz), 10.0 / cellsPer10, hz);
        for (int k = 0; k < model.nz; k++) {
            double z = (k + 0.5) * model.hz;
            for (int j = 0; j < n; j++) {
                for (int i = 0; i < n; i++) {
                    int row = assembly(j, model.h);
                    int column = assembly(i, model.h);
                    int material = MAP[row][column];
                    if (material == 0) {
                        continue;
                    }
                    boolean partRod = row == 2 && column == 2;
                    boolean fullRod = material == 3;
                    if (z < CORE_BOTTOM) {
                        material = 4;
                    } else if (z > CORE_TOP) {
                        material = partRod || fullRod ? 5 : 4;
                    } else if (partRod && z > ROD_TIP) {
                        material = 3;
                    }
                    model.set(i, j, k, material - 1);
                }
            }
        }
        return model;
    }

    static CoreModel blocks(boolean flat, int m) {
        int[][][] blocks = new int[flat ? 1 : 19][17][17];
        for (int z = 0; z < blocks.length; z++) {
            for (int y = 0; y < 17; y++) {
                for (int x = 0; x < 17; x++) {
                    int row = Math.abs(y - 8);
                    int column = Math.abs(x - 8);
                    int material = MAP[row][column];
                    boolean partRod = row == 2 && column == 2;
                    boolean fullRod = material == 3;
                    if (material != 0 && !flat) {
                        material = z == 0 ? 4 : z == 18 ? partRod || fullRod ? 5 : 4 : partRod && z >= 14 ? 3 : material;
                    }
                    blocks[z][y][x] = material - 1;
                }
            }
        }
        if (!flat) {
            return CoreModel.fromBlocks(blocks, 20, m, PALETTE).allEdges(GAMMA);
        }
        CoreModel model = new CoreModel(17 * m, 17 * m, 1, 20.0 / m, PALETTE).allEdges(GAMMA)
                .axialBuckling(BUCKLING_2D)
                .edge(CoreModel.Side.Z_MIN, CoreModel.MIRROR).edge(CoreModel.Side.Z_MAX, CoreModel.MIRROR);
        for (int j = 0; j < model.ny; j++) {
            for (int i = 0; i < model.nx; i++) {
                if (blocks[0][j / m][i / m] >= 0) {
                    model.set(i, j, 0, blocks[0][j / m][i / m]);
                }
            }
        }
        return model;
    }

    static double[] blockPowers(Solution solution, int m) {
        double[] all = solution.relativePower((i, j, k) -> j / m * 17 + i / m, 17 * 17);
        double[] octant = new double[38];
        int n = 0;
        int[] lastColumn = {8, 8, 8, 8, 7, 7, 6};
        for (int row = 0; row < lastColumn.length; row++) {
            for (int column = row; column <= lastColumn[row]; column++) {
                octant[n++] = all[(8 + row) * 17 + 8 + column];
            }
        }
        return octant;
    }

    private static CoreModel grid(int n, int nz, double h, double hz) {
        if (Math.abs(n * h - WIDTH) > 1e-9) {
            throw new IllegalArgumentException("Cells do not fit the assemblies");
        }
        return new CoreModel(n, n, nz, h, hz, PALETTE).allEdges(GAMMA)
                .edge(CoreModel.Side.X_MIN, CoreModel.MIRROR).edge(CoreModel.Side.Y_MIN, CoreModel.MIRROR);
    }

    private static int assembly(int cell, double h) {
        return (int) Math.floor(((cell + 0.5) * h + 10) / 20);
    }

    static double[] assemblyPowers(CoreModel model, Solution solution) {
        double[] quarter = solution.relativePower(
                (i, j, k) -> assembly(j, model.h) * ASSEMBLIES + assembly(i, model.h), ASSEMBLIES * ASSEMBLIES);
        double[] octant = new double[38];
        int n = 0;
        int[] lastColumn = {8, 8, 8, 8, 7, 7, 6};
        for (int row = 0; row < lastColumn.length; row++) {
            for (int column = row; column <= lastColumn[row]; column++) {
                octant[n++] = quarter[row * ASSEMBLIES + column];
            }
        }
        return octant;
    }

    static double[] compare(double[] actual, double[] reference) {
        double worst = 0;
        double sum = 0;
        int count = 0;
        for (int a = 0; a < reference.length; a++) {
            if (reference[a] > 0) {
                double e = actual[a] / reference[a] - 1;
                worst = Math.max(worst, Math.abs(e));
                sum += e * e;
                count++;
            }
        }
        return new double[] {worst, Math.sqrt(sum / count)};
    }
}
