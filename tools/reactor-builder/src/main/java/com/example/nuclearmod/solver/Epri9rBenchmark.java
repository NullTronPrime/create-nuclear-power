package com.example.nuclearmod.solver;

public final class Epri9rBenchmark {

    public static final double REFERENCE_KEFF = 0.890181;
    public static final double HANS_D_REFERENCE_KEFF = 0.89151;
    public static final double AXIAL_BUCKLING = 8.0e-5;
    public static final double[][] SURFACE_DISCONTINUITY_FACTORS = {
            {1.003040, 0.928806},
            {1.003640, 0.938578},
            {1.016150, 1.139440},
            {1.159790, 0.289747}
    };
    public static final double[][] POINT_DISCONTINUITY_FACTORS = {
            {1.003753, 0.912237},
            {1.004826, 0.922818},
            {1.029787, 1.189693},
            {1.159790, 0.289747}
    };

    private Epri9rBenchmark() {
    }

    public static Result solve() {
        Solution withoutAdf = DiffusionSolver.solve(model(false));
        Solution withAdf = DiffusionSolver.solve(model(true));
        return new Result(withoutAdf.k(), withAdf.k());
    }

    public record Result(double noAdfK, double adfK) {
    }

    private static CoreModel model(boolean useAdf) {
        Material type1 = material("EPRI-9R F-1(W)",
                1.5133400, 0.3948540, 0.0211238,
                0.0121010, 0.1681400, 0.0060130, 0.2181040,
                SURFACE_DISCONTINUITY_FACTORS[0][0],
                SURFACE_DISCONTINUITY_FACTORS[0][1], useAdf);
        Material type2 = material("EPRI-9R F-2(W)",
                1.5133300, 0.3950120, 0.0211340,
                0.0093259, 0.1411600, 0.0046255, 0.1640890,
                SURFACE_DISCONTINUITY_FACTORS[1][0],
                SURFACE_DISCONTINUITY_FACTORS[1][1], useAdf);
        Material type3 = material("EPRI-9R F-2(CR)",
                1.4657600, 0.3850950, 0.0189548,
                0.0147702, 0.1754670, 0.0046336, 0.1729620,
                SURFACE_DISCONTINUITY_FACTORS[2][0],
                SURFACE_DISCONTINUITY_FACTORS[2][1], useAdf);
        Material reflector = material("EPRI-9R Reflector",
                1.3509500, 0.3482930, 0.0214356,
                0.0018526, 0.0605073, 0.0, 0.0,
                SURFACE_DISCONTINUITY_FACTORS[3][0],
                SURFACE_DISCONTINUITY_FACTORS[3][1], useAdf);
        Material[] palette = {type1, type2, type3, reflector};
        int[][] layout = {
                {2, 1, 0, 3},
                {1, 0, 0, 3},
                {0, 0, 3, 3},
                {3, 3, 3, 3}
        };
        CoreModel model = new CoreModel(4, 4, 1, 21.0, 1.0, palette);
        for (int j = 0; j < 4; j++) {
            for (int i = 0; i < 4; i++) {
                model.set(i, j, 0, layout[j][i]);
            }
        }
        return model
                .axialBuckling(AXIAL_BUCKLING)
                .edge(CoreModel.Side.X_MIN, CoreModel.MIRROR)
                .edge(CoreModel.Side.Y_MIN, CoreModel.MIRROR)
                .edge(CoreModel.Side.Z_MIN, CoreModel.MIRROR)
                .edge(CoreModel.Side.Z_MAX, CoreModel.MIRROR)
                .edge(CoreModel.Side.X_MAX, CoreModel.ZERO_FLUX)
                .edge(CoreModel.Side.Y_MAX, CoreModel.ZERO_FLUX);
    }

    private static Material material(String name,
                                     double d1, double d2, double s12,
                                     double sa1, double sa2,
                                     double nsf1, double nsf2,
                                     double fastAdf, double thermalAdf,
                                     boolean useAdf) {
        DiscontinuityFactors factors = useAdf
                ? DiscontinuityFactors.uniform(fastAdf, thermalAdf)
                : DiscontinuityFactors.UNIT;
        return new Material(name, d1, d2, s12, sa1, sa2, nsf1, nsf2,
                nsf1 / Material.DEFAULT_NU, nsf2 / Material.DEFAULT_NU, factors);
    }
}
