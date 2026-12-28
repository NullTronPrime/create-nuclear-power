package com.example.nuclearmod.solver;

public final class XenonPoison {

    public static final double IODINE_135_YIELD = 0.0639;
    public static final double XENON_135_DIRECT_YIELD = 0.0020;
    public static final double IODINE_135_DECAY = 2.926e-5;
    public static final double XENON_135_DECAY = 2.106e-5;
    public static final double XENON_135_ABSORPTION_CM2 = 2.65e-18;

    private XenonPoison() {
    }

    public record Equilibrium(
            double averageThermalFlux,
            double averageThermalFissionCrossSection,
            double iodineNumberDensity,
            double xenonNumberDensity,
            double sigmaXe) {
    }

    public record State(double iodineNumberDensity, double xenonNumberDensity) {
        public double sigmaXe() {
            return XENON_135_ABSORPTION_CM2 * xenonNumberDensity;
        }
    }

    public static Equilibrium equilibrium(double averageThermalFlux,
                                          double averageThermalFissionCrossSection) {
        if (!(averageThermalFlux >= 0.0)) {
            throw new IllegalArgumentException("Thermal flux must not be negative");
        }
        double iodine = IODINE_135_YIELD * averageThermalFissionCrossSection
                * averageThermalFlux / IODINE_135_DECAY;
        double xenon = (IODINE_135_YIELD + XENON_135_DIRECT_YIELD)
                * averageThermalFissionCrossSection * averageThermalFlux
                / (XENON_135_DECAY + XENON_135_ABSORPTION_CM2 * averageThermalFlux);
        double sigmaXe = XENON_135_ABSORPTION_CM2 * xenon;
        return new Equilibrium(averageThermalFlux,
                averageThermalFissionCrossSection, iodine, xenon, sigmaXe);
    }

    public static Equilibrium equilibrium(Solution solution, double totalPowerWatts) {
        CoreModel model = solution.model();
        double scale = solution.scaleForPower(totalPowerWatts);
        double sumFlux = 0.0;
        double sumFission = 0.0;
        int count = 0;
        for (int z = 0; z < model.nz(); z++) {
            for (int y = 0; y < model.ny(); y++) {
                for (int x = 0; x < model.nx(); x++) {
                    Material material = model.material(x, y, z);
                    if (material == null || !material.isFissile()) {
                        continue;
                    }
                    sumFlux += solution.slowFlux(x, y, z) * scale;
                    sumFission += material.sf2();
                    count++;
                }
            }
        }
        if (count == 0) {
            return new Equilibrium(0.0, 0.0, 0.0, 0.0, 0.0);
        }
        return equilibrium(sumFlux / count, sumFission / count);
    }

    public static State equilibriumState(double averageThermalFlux,
                                         double averageThermalFissionCrossSection) {
        Equilibrium equilibrium = equilibrium(averageThermalFlux, averageThermalFissionCrossSection);
        return new State(equilibrium.iodineNumberDensity(), equilibrium.xenonNumberDensity());
    }

    public static State advance(State start, double thermalFlux,
                                double thermalFissionCrossSection, double seconds) {
        double[][] matrix = new double[3][3];
        matrix[0][0] = -IODINE_135_DECAY;
        matrix[0][2] = IODINE_135_YIELD * thermalFissionCrossSection * thermalFlux;
        matrix[1][0] = IODINE_135_DECAY;
        matrix[1][1] = -(XENON_135_DECAY + XENON_135_ABSORPTION_CM2 * thermalFlux);
        matrix[1][2] = XENON_135_DIRECT_YIELD * thermalFissionCrossSection * thermalFlux;
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                matrix[i][j] *= seconds;
            }
        }
        double[] vector = {start.iodineNumberDensity(), start.xenonNumberDensity(), 1.0};
        double[] next = MatrixExp.multiply(MatrixExp.expm(matrix), vector);
        return new State(next[0], next[1]);
    }

    public static Material withXenon(Material base, double sigmaXe) {
        return new Material(base.name() + " + Xe-135",
                base.d1(), base.d2(), base.s12(),
                base.sa1(), base.sa2() + sigmaXe,
                base.nsf1(), base.nsf2(),
                base.sf1(), base.sf2(), base.discontinuityFactors());
    }
}
