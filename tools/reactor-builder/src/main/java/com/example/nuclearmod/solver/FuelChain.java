package com.example.nuclearmod.solver;

import java.util.HashMap;
import java.util.Map;

public final class FuelChain {

    public static final String[] SPECIES = {
            "U232", "U233", "U234", "U235", "U236", "U237", "U238", "U239",
            "Np237", "Np238", "Np239",
            "Pu236", "Pu237", "Pu238", "Pu239", "Pu240", "Pu241", "Pu242", "Pu243", "Pu244",
            "Am241", "Am242", "Am242m", "Am243", "Am244",
            "Cm242", "Cm243", "Cm244", "Cm245", "Cm246", "Cm247", "Cm248"
    };

    public static final double NA = 6.02214076e23;
    public static final double EF = 200.0e6 * 1.602176634e-19;
    public static final double M_U = 238.03;
    public static final double M_UO2 = 270.03;
    public static final double M_U235 = 235.0439;
    private static final double YEAR_SECONDS = 365.25 * 86400.0;
    private static final double LN2 = Math.log(2.0);
    private static final double BURNUP_DENOMINATOR = 1.0e9 * 86400.0 / 1000.0;

    private static final int N_SPECIES = SPECIES.length;
    private static final int ENERGY_U235 = N_SPECIES;
    private static final int ENERGY_PU = N_SPECIES + 1;
    private static final int ENERGY_U238 = N_SPECIES + 2;
    private static final int ENERGY_OTHER = N_SPECIES + 3;
    private static final int N = N_SPECIES + 4;

    private static final int C = 0;
    private static final int F = 1;
    private static final int N2N = 2;
    private static final int GX = 3;

    private static final Map<String, Integer> INDEX = new HashMap<>();
    private static final double[] MASS = new double[N_SPECIES];
    private static final Map<String, double[]> XS = new HashMap<>();
    private static final Map<String, double[]> DEP = new HashMap<>();
    private static final Map<String, Decay[]> DECAY = new HashMap<>();
    private static final Map<String, String> CAPTURE = new HashMap<>();
    private static final Map<String, String> N2N_PRODUCT = new HashMap<>();
    private static final double[] BG = {0.0, 2.0, 4.0, 6.0, 8.0, 10.0, 12.0, 14.0};

    static {
        for (int i = 0; i < N_SPECIES; i++) {
            INDEX.put(SPECIES[i], i);
        }
        putMass("U232", 232.04);
        putMass("U233", 233.04);
        putMass("U234", 234.04);
        putMass("U235", 235.04);
        putMass("U236", 236.05);
        putMass("U237", 237.05);
        putMass("U238", 238.05);
        putMass("U239", 239.05);
        putMass("Np237", 237.05);
        putMass("Np238", 238.05);
        putMass("Np239", 239.05);
        putMass("Pu236", 236.05);
        putMass("Pu237", 237.05);
        putMass("Pu238", 238.05);
        putMass("Pu239", 239.05);
        putMass("Pu240", 240.05);
        putMass("Pu241", 241.06);
        putMass("Pu242", 242.06);
        putMass("Pu243", 243.06);
        putMass("Pu244", 244.06);
        putMass("Am241", 241.06);
        putMass("Am242", 242.06);
        putMass("Am242m", 242.06);
        putMass("Am243", 243.06);
        putMass("Am244", 244.06);
        putMass("Cm242", 242.06);
        putMass("Cm243", 243.06);
        putMass("Cm244", 244.06);
        putMass("Cm245", 245.07);
        putMass("Cm246", 246.07);
        putMass("Cm247", 247.07);
        putMass("Cm248", 248.07);

        putXS("U232", 9.340, 14.55, 1.945e-3, 0.0);
        putXS("U233", 6.296, 49.50, 2.699e-3, 0.0);
        putXS("U234", 19.11, 0.4711, 3.782e-4, 0.0);
        putXS("U235", 8.91, 37.75, 2.433e-3, 0.0);
        putXS("U236", 8.295, 0.1993, 2.361e-3, 0.0);
        putXS("U237", 32.69, 0.6010, 7.399e-3, 0.0);
        putXS("U238", 0.8546, 0.06985, 4.940e-3, 0.0);
        putXS("U239", 1.482, 0.9433, 0.0, 0.0);
        putXS("Np237", 30.31, 0.5163, 2.012e-4, 0.0);
        putXS("Np238", 12.58, 123.4, 0.0, 0.0);
        putXS("Np239", 10.20, 0.3121, 0.0, 0.0);
        putXS("Pu236", 16.59, 17.57, 0.0, 0.0);
        putXS("Pu237", 161.7, 278.9, 0.0, 0.0);
        putXS("Pu238", 26.90, 2.119, 1.065e-3, 0.0);
        putXS("Pu239", 57.53, 99.22, 1.007e-3, 0.0);
        putXS("Pu240", 213.5, 0.5992, 3.977e-4, 0.0);
        putXS("Pu241", 33.63, 101.3, 6.835e-3, 0.0);
        putXS("Pu242", 32.90, 0.4237, 2.259e-3, 0.0);
        putXS("Pu243", 11.61, 23.90, 1.684e-2, 0.0);
        putXS("Pu244", 1.071, 0.0, 0.0, 0.0);
        putXS("Am241", 83.03, 1.054, 3.207e-4, 20.76);
        putXS("Am242", 14.97, 133.9, 4.153e-3, 0.0);
        putXS("Am242m", 75.33, 360.8, 4.153e-3, 0.0);
        putXS("Am243", 2.434, 0.4138, 2.082e-4, 46.25);
        putXS("Am244", 0.0, 155.0, 0.0, 0.0);
        putXS("Cm242", 5.439, 0.5040, 5.299e-5, 0.0);
        putXS("Cm243", 7.690, 64.34, 1.122e-5, 0.0);
        putXS("Cm244", 1.271, 0.8781, 1.049e-3, 0.0);
        putXS("Cm245", 21.04, 125.2, 6.523e-3, 0.0);
        putXS("Cm246", 2.880, 0.5943, 1.214e-3, 0.0);
        putXS("Cm247", 16.04, 2.492, 1.015e-2, 0.0);
        putXS("Cm248", 6.057, 0.7650, 1.830e-3, 0.0);

        DEP.put("Pu239_c", new double[]{57.53, 53.61, 49.96, 46.56, 43.39, 40.44, 37.68, 35.12});
        DEP.put("Pu239_f", new double[]{99.22, 93.15, 87.45, 82.10, 77.07, 72.36, 67.93, 63.77});
        DEP.put("Pu240_c", new double[]{213.5, 168.9, 133.5, 105.6, 83.53, 66.06, 52.25, 41.32});
        DEP.put("Pu241_c", new double[]{33.63, 32.19, 30.82, 29.51, 28.25, 27.04, 25.89, 24.78});
        DEP.put("Pu241_f", new double[]{101.3, 97.65, 94.12, 90.73, 87.45, 84.30, 81.26, 78.32});
        DEP.put("Pu242_c", new double[]{32.90, 32.11, 31.34, 30.59, 29.85, 29.14, 28.44, 27.76});
        DEP.put("Am241_c", new double[]{83.03, 78.33, 73.90, 69.72, 65.77, 62.05, 58.54, 55.22});

        putDecay("U237", new Decay(0.018480492813141684, "Np237", 1.0));
        putDecay("U239", new Decay(4.4585139554338735e-5, "Np239", 1.0));
        putDecay("Np238", new Decay(0.005796030116358659, "Pu238", 1.0));
        putDecay("Np239", new Decay(0.00645037645448323, "Pu239", 1.0));
        putDecay("Pu238", new Decay(87.7, "U234", 1.0));
        putDecay("Pu236", new Decay(2.858, "U232", 1.0));
        putDecay("Pu237", new Decay(45.2 / 365.25, "Np237", 0.999958),
                new Decay(45.2 / 365.25, "U233", 4.2e-5));
        putDecay("Pu241", new Decay(14.329, "Am241", 1.0));
        putDecay("Pu243", new Decay(5.653661875427789e-4, "Am243", 1.0));
        putDecay("Am241", new Decay(432.2, "Np237", 1.0));
        putDecay("Am242", new Decay(0.0018275154004106775, "Cm242", 0.827),
                new Decay(0.0018275154004106775, "Pu242", 0.173));
        putDecay("Am242m", new Decay(141.0, "Am242", 1.0));
        putDecay("Am243", new Decay(7370.0, "Np239", 1.0));
        putDecay("Am244", new Decay(0.0011521788729180926, "Cm244", 1.0));
        putDecay("Cm242", new Decay(0.4457221081451061, "Pu238", 1.0));
        putDecay("Cm243", new Decay(29.1, "Pu239", 1.0));
        putDecay("Cm244", new Decay(18.1, "Pu240", 1.0));
        putDecay("Cm245", new Decay(8500.0, "Pu241", 1.0));
        putDecay("Cm246", new Decay(4730.0, "Pu242", 1.0));
        putDecay("Cm247", new Decay(15600000.0, "Pu243", 1.0));
        putDecay("Cm248", new Decay(348000.0, "Pu244", 1.0));

        putCapture("U232", "U233");
        putCapture("U233", "U234");
        putCapture("U234", "U235");
        putCapture("U235", "U236");
        putCapture("U236", "U237");
        putCapture("U237", "U238");
        putCapture("U238", "U239");
        putCapture("Np237", "Np238");
        putCapture("Np238", "Np239");
        putCapture("Pu236", "Pu237");
        putCapture("Pu237", "Pu238");
        putCapture("Pu238", "Pu239");
        putCapture("Pu239", "Pu240");
        putCapture("Pu240", "Pu241");
        putCapture("Pu241", "Pu242");
        putCapture("Pu242", "Pu243");
        putCapture("Pu243", "Pu244");
        putCapture("Am241", "Am242");
        putCapture("Am242", "Am243");
        putCapture("Am242m", "Am243");
        putCapture("Am243", "Am244");
        putCapture("Cm242", "Cm243");
        putCapture("Cm243", "Cm244");
        putCapture("Cm244", "Cm245");
        putCapture("Cm245", "Cm246");
        putCapture("Cm246", "Cm247");
        putCapture("Cm247", "Cm248");

        putN2N("U233", "U232");
        putN2N("U235", "U234");
        putN2N("U236", "U235");
        putN2N("U237", "U236");
        putN2N("U238", "U237");
        putN2N("Np237", "Pu236");
        putN2N("Pu238", "Pu237");
        putN2N("Pu239", "Pu238");
        putN2N("Pu240", "Pu239");
        putN2N("Pu241", "Pu240");
        putN2N("Pu242", "Pu241");
        putN2N("Pu243", "Pu242");
        putN2N("Pu244", "Pu243");
        putN2N("Am242", "Am241");
        putN2N("Am242m", "Am241");
        putN2N("Cm243", "Cm242");
        putN2N("Cm244", "Cm243");
        putN2N("Cm245", "Cm244");
        putN2N("Cm246", "Cm245");
        putN2N("Cm247", "Cm246");
        putN2N("Cm248", "Cm247");
    }

    private FuelChain() {
    }

    private static void putMass(String species, double mass) {
        MASS[INDEX.get(species)] = mass;
    }

    private static void putXS(String species, double capture, double fission,
                              double n2n, double gammaToIsomer) {
        XS.put(species, new double[]{capture, fission, n2n, gammaToIsomer});
    }

    private static void putDecay(String species, Decay... decays) {
        DECAY.put(species, decays);
    }

    private static void putCapture(String from, String to) {
        CAPTURE.put(from, to);
    }

    private static void putN2N(String from, String to) {
        N2N_PRODUCT.put(from, to);
    }

    public static double initialUraniumMassGrams(double enrichment) {
        return 10.0 * M_U / M_UO2;
    }

    public static State initial(double enrichment) {
        if (!Double.isFinite(enrichment) || enrichment < 0.0 || enrichment >= 1.0) {
            throw new IllegalArgumentException("Enrichment must be in [0, 1): " + enrichment);
        }
        double[] y = new double[N];
        double mU = initialUraniumMassGrams(enrichment);
        double n5 = NA * (mU * enrichment) / M_U235;
        double n8 = NA * (mU * (1.0 - enrichment - 5.5e-5)) / 238.0508;
        double n4 = n8 * 0.0055 / 99.2745;
        y[INDEX.get("U234")] = n4;
        y[INDEX.get("U235")] = n5;
        y[INDEX.get("U238")] = n8;
        return new State(y);
    }

    public static State integrate(double flux, double years, int steps, double enrichment) {
        State initial = initial(enrichment);
        double[] y = initial.values();
        double mU = initialUraniumMassGrams(enrichment);
        double h = years * YEAR_SECONDS / steps;
        for (int step = 0; step < steps; step++) {
            double energy = 0.0;
            for (int i = N_SPECIES; i < N; i++) {
                energy += y[i];
            }
            double burnup = energy / (mU / 1000.0) / BURNUP_DENOMINATOR;
            double[][] matrix = buildMatrix(flux, burnup);
            for (int i = 0; i < N; i++) {
                for (int j = 0; j < N; j++) {
                    matrix[i][j] *= h;
                }
            }
            double[][] exp = MatrixExp.expm(matrix);
            y = MatrixExp.multiply(exp, y);
        }
        return new State(y);
    }

    public static double solveFlux(double targetBurnup, double years, double enrichment) {
        double mU = initialUraniumMassGrams(enrichment);
        double target = targetBurnup * BURNUP_DENOMINATOR * (mU / 1000.0);
        double lo = 1.0e12;
        double hi = 1.0e16;
        for (int i = 0; i < 45; i++) {
            double mid = Math.sqrt(lo * hi);
            State state = integrate(mid, years, 90, enrichment);
            if (state.energyJoules() < target) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return Math.sqrt(lo * hi);
    }

    public static State stateAtBurnup(double enrichment, double targetBurnup, double years) {
        double flux = solveFlux(targetBurnup, years, enrichment);
        return integrate(flux, years, 180, enrichment);
    }

    public static State advance(State start, double flux, double seconds, double enrichment) {
        return advance(start, flux, seconds, enrichment, 1);
    }

    public static State advance(State start, double flux, double seconds, double enrichment,
                                int steps) {
        if (steps < 1) {
            throw new IllegalArgumentException("steps must be at least 1");
        }
        double[] y = start.values();
        double mU = initialUraniumMassGrams(enrichment);
        double h = seconds / steps;
        for (int step = 0; step < steps; step++) {
            double energy = 0.0;
            for (int i = N_SPECIES; i < N; i++) {
                energy += y[i];
            }
            double burnup = energy / (mU / 1000.0) / BURNUP_DENOMINATOR;
            double[][] matrix = buildMatrix(flux, burnup);
            for (int i = 0; i < N; i++) {
                for (int j = 0; j < N; j++) {
                    matrix[i][j] *= h;
                }
            }
            y = MatrixExp.multiply(MatrixExp.expm(matrix), y);
        }
        return new State(y);
    }

    public static double fissionRatePerFlux(State state, double burnup) {
        double[][] x = coefficients(burnup);
        double rate = 0.0;
        for (int i = 0; i < N_SPECIES; i++) {
            rate += state.atom(i) * x[i][F];
        }
        return rate;
    }

    private static double[][] buildMatrix(double flux, double burnup) {
        double[][] x = coefficients(burnup);
        double[][] matrix = new double[N][N];
        for (int species = 0; species < N_SPECIES; species++) {
            String name = SPECIES[species];
            double[] rates = x[species];
            double loss = 0.0;
            for (int kind = 0; kind < 4; kind++) {
                double rate = rates[kind] * flux;
                if (rate == 0.0) {
                    continue;
                }
                loss += rate;
                if (kind == F) {
                    int row;
                    if ("U235".equals(name)) {
                        row = ENERGY_U235;
                    } else if ("U238".equals(name)) {
                        row = ENERGY_U238;
                    } else if (name.startsWith("Pu")) {
                        row = ENERGY_PU;
                    } else {
                        row = ENERGY_OTHER;
                    }
                    matrix[row][species] += rate * EF;
                } else if (kind == C) {
                    String destination = CAPTURE.get(name);
                    if (destination != null) {
                        matrix[INDEX.get(destination)][species] += rate;
                    }
                } else if (kind == GX) {
                    String destination = "Am241".equals(name) ? "Am242m"
                            : "Am243".equals(name) ? "Am244" : null;
                    if (destination != null) {
                        matrix[INDEX.get(destination)][species] += rate;
                    }
                } else if (kind == N2N) {
                    String destination = N2N_PRODUCT.get(name);
                    if (destination != null) {
                        matrix[INDEX.get(destination)][species] += rate;
                    }
                }
            }
            matrix[species][species] -= loss;
            Decay[] decays = DECAY.get(name);
            if (decays != null) {
                for (Decay decay : decays) {
                    double lambda = LN2 / (decay.halfLifeYears() * YEAR_SECONDS);
                    matrix[species][species] -= lambda;
                    matrix[INDEX.get(decay.product())][species] += lambda * decay.branch();
                }
            }
        }
        return matrix;
    }

    private static double[][] coefficients(double burnup) {
        double[][] x = new double[N_SPECIES][4];
        for (int i = 0; i < N_SPECIES; i++) {
            double[] source = XS.get(SPECIES[i]);
            System.arraycopy(source, 0, x[i], 0, 4);
        }
        double b = burnup * 10.0 / 42.0;
        for (Map.Entry<String, double[]> entry : DEP.entrySet()) {
            String key = entry.getKey();
            int cut = key.lastIndexOf('_');
            String name = key.substring(0, cut);
            String kind = key.substring(cut + 1);
            int species = INDEX.get(name);
            int column = "c".equals(kind) ? C : "f".equals(kind) ? F
                    : "gx".equals(kind) ? GX : N2N;
            x[species][column] = lerp(b, entry.getValue());
        }
        for (int i = 0; i < N_SPECIES; i++) {
            for (int k = 0; k < 4; k++) {
                x[i][k] *= 1.0e-24;
            }
        }
        return x;
    }

    private static double lerp(double x, double[] values) {
        if (x <= BG[0]) {
            return values[0];
        }
        if (x >= BG[BG.length - 1]) {
            return values[values.length - 1];
        }
        for (int i = 0; i < BG.length - 1; i++) {
            if (x >= BG[i] && x <= BG[i + 1]) {
                return values[i] + (values[i + 1] - values[i])
                        * (x - BG[i]) / (BG[i + 1] - BG[i]);
            }
        }
        return values[values.length - 1];
    }

    public static double speciesMassGrams(State state, String species) {
        int index = INDEX.get(species);
        return state.atom(index) * MASS[index] / NA;
    }

    public static double totalPlutoniumMassGrams(State state) {
        double mass = 0.0;
        for (String species : new String[]{"Pu236", "Pu237", "Pu238", "Pu239", "Pu240", "Pu241", "Pu242", "Pu243", "Pu244"}) {
            mass += speciesMassGrams(state, species);
        }
        return mass;
    }

    public static double minorActinideMassGrams(State state) {
        double mass = 0.0;
        for (String species : new String[]{"Np237", "Am241", "Am242m", "Am243",
                "Cm242", "Cm243", "Cm244", "Cm245", "Cm246", "Cm247", "Cm248"}) {
            mass += speciesMassGrams(state, species);
        }
        return mass;
    }

    public static double totalHeavyMetalAtoms(State state) {
        double atoms = 0.0;
        for (int i = 0; i < N_SPECIES; i++) {
            atoms += state.atom(i);
        }
        return atoms;
    }

    public static final class State {
        private final double[] y;

        private State(double[] y) {
            this.y = y.clone();
        }

        public double atom(String species) {
            return y[INDEX.get(species)];
        }

        public double atom(int index) {
            return y[index];
        }

        public double[] values() {
            return y.clone();
        }

        public double energyJoules() {
            return y[ENERGY_U235] + y[ENERGY_PU] + y[ENERGY_U238] + y[ENERGY_OTHER];
        }

        public double energyJoulesByGroup(int group) {
            return y[N_SPECIES + group];
        }

        public double burnupGwdPerT(double enrichment) {
            return energyJoules() / (initialUraniumMassGrams(enrichment) / 1000.0)
                    / BURNUP_DENOMINATOR;
        }
    }

    public record Decay(double halfLifeYears, String product, double branch) {
    }
}
