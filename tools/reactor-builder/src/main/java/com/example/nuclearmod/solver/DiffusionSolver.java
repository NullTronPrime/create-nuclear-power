package com.example.nuclearmod.solver;

import java.util.Arrays;

public final class DiffusionSolver {
    private static final int MAX_INNER = 20_000;
    private static final double INNER_SHARE = 0.02;
    private static final int SLOW = 120;

    private static final double NEGLIGIBLE = 1e-3;

    private static final int MAX_NODAL = 200;
    private static final double WILD = 10;
    private static final double LEAST_SHARE = 0.2;
    private static final double NODAL_SLACK = 5;

    private DiffusionSolver() {
    }

    public static Solution solve(CoreModel model) {
        return solve(model, SolverOptions.FAST, null);
    }

    public static Solution solve(CoreModel model, SolverOptions options, Solution start) {
        if (options.method() == SolverOptions.Method.NODAL) {
            Solution s = null;
            try {
                s = nodal(model, options, start);
                if (s == null && start != null) {
                    s = nodal(model, options, null);
                }
            } catch (SolverException e) {
                if (!hasFuel(model)) {
                    throw e;
                }
            }
            return s != null ? s : solve(model, new SolverOptions(SolverOptions.Method.FAST, options.kTolerance(),
                    options.sourceTolerance(), options.maxOuter()), start);
        }
        return solve(model, options, start, new GroupMatrix(model, true), new GroupMatrix(model, false));
    }

    private static Solution nodal(CoreModel model, SolverOptions options, Solution start) {
        NodalMatrix m1 = new NodalMatrix(model, true);
        NodalMatrix m2 = new NodalMatrix(model, false);
        double[] flux1 = new double[m1.size];
        double[] flux2 = new double[m1.size];
        Solution last = start;
        if (start != null) {
            start.copyFluxInto(model, flux1, flux2);
        }
        if (start != null && start.isNodal()) {
            m1.startFrom(start.nodal1());
            m2.startFrom(start.nodal2());
        }
        NodalCurrents currents = new NodalCurrents(model, m1, m2);
        double tolerance = start == null ? 1e-2 : Math.max(options.sourceTolerance(), 1e-3);
        Mixer mixer = new Mixer();
        int half = m1.faceCount();
        double[] before = new double[half + m2.faceCount()];
        double[] after = new double[before.length];
        double[] weight = new double[before.length];
        double[] next = new double[before.length];
        double share = 1;
        double best = 1;
        double lastChange = 1;
        boolean mixed = false;
        int misses = 0;
        int outer = 0;
        int inner = 0;
        for (int round = 1; round <= MAX_NODAL; round++) {
            SolverOptions now = options.withTolerances(Math.max(options.kTolerance(), tolerance / 10), tolerance);
            Solution s = solve(model, now, last, m1, m2);
            outer += s.outerSteps();
            inner += s.innerSteps();
            double change = last == null ? 1
                    : Math.max(s.sourceChange(last, NEGLIGIBLE), Math.abs(s.k() / last.k() - 1));
            if (round > 1 && tolerance <= options.sourceTolerance() && change < NODAL_SLACK * options.sourceTolerance()
                    && Math.abs(s.k() - last.k()) < NODAL_SLACK * options.kTolerance()) {
                return s.afterSteps(outer, inner);
            }
            if (mixed && change > WILD * Math.max(best, 0.05)) {
                mixer = ++misses < 2 ? new Mixer() : null;
                for (int f = 0; f < next.length; f++) {
                    next[f] = before[f] + 0.5 * (after[f] - before[f]);
                }
                m1.writeFaces(next, 0);
                m2.writeFaces(next, half);
                mixed = false;
                continue;
            }
            boolean unchanged = change < tolerance / 100;
            tolerance = Math.max(options.sourceTolerance(), Math.clamp(change / 10, tolerance / 10, tolerance));
            last = s;
            if (unchanged) {
                continue;
            }
            if (mixer == null) {
                share = change > 0.95 * lastChange ? Math.max(LEAST_SHARE, share * 0.7) : Math.min(1, share * 1.1);
            }
            lastChange = change;
            best = Math.min(best, change);
            s.copyFluxInto(model, flux1, flux2);
            m1.readFaces(before, 0);
            m2.readFaces(before, half);
            currents.update(flux1, flux2, s.k());
            m1.readFaces(after, 0);
            m2.readFaces(after, half);
            m1.weights(weight, 0, flux1);
            m2.weights(weight, half, flux2);
            mixed = mixer != null;
            if (mixed) {
                mixer.improve(before, after, next, weight);
            } else {
                for (int f = 0; f < next.length; f++) {
                    next[f] = before[f] + share * (after[f] - before[f]);
                }
            }
            m1.writeFaces(next, 0);
            m2.writeFaces(next, half);
        }
        return null;
    }

    private static Solution solve(CoreModel model, SolverOptions options, Solution start,
                                  GroupMatrix m1, GroupMatrix m2) {
        boolean fastMethod = options.method() != SolverOptions.Method.PLAIN;
        int size = m1.size;

        int[] fissile = new int[model.cellCount()];
        double[] nsf1 = new double[model.cellCount()];
        double[] nsf2 = new double[model.cellCount()];
        double[] s12 = new double[size];
        double[] flux1 = new double[size];
        double[] flux2 = new double[size];
        int n = 0;
        for (int k = 0; k < model.nz; k++) {
            for (int j = 0; j < model.ny; j++) {
                for (int i = 0; i < model.nx; i++) {
                    Material m = model.material(i, j, k);
                    if (m == null) {
                        continue;
                    }
                    int c = m1.at(i, j, k);
                    s12[c] = m.s12();
                    flux1[c] = 1;
                    flux2[c] = 1;
                    if (m.isFissile()) {
                        fissile[n] = c;
                        nsf1[n] = m.nsf1();
                        nsf2[n] = m.nsf2();
                        n++;
                    }
                }
            }
        }
        if (n == 0) {
            throw new SolverException("There is no fuel in this layout");
        }
        fissile = Arrays.copyOf(fissile, n);
        nsf1 = Arrays.copyOf(nsf1, n);
        nsf2 = Arrays.copyOf(nsf2, n);

        double k = 1;
        if (start != null) {
            start.copyFluxInto(model, flux1, flux2);
            k = start.k();
        }

        double[] source = new double[n];
        double[] produced = new double[n];
        production(source, fissile, nsf1, nsf2, flux1, flux2);
        double scale = n / total(source);
        if (!Double.isFinite(scale)) {
            throw new SolverException("The starting flux makes no fission");
        }
        scale(source, scale);
        scale(flux1, scale * k);
        scale(flux2, scale * k);

        double[] rhs = new double[size];
        double[][] work = new double[fastMethod ? 3 : 1][size];
        SourceSubspace subspace = fastMethod ? new SourceSubspace() : null;
        double overallChange = start != null && m1 instanceof NodalMatrix ? Math.min(1, 10 * options.sourceTolerance()) : 1;
        int inner = 0;
        for (int outer = 1; outer <= options.maxOuter(); outer++) {
            double innerTolerance = Math.clamp((outer < SLOW ? INNER_SHARE : 0.05 * INNER_SHARE) * overallChange, 1e-13, 1e-2);
            for (int f = 0; f < n; f++) {
                rhs[fissile[f]] = source[f];
            }
            inner += solveGroup(m1, flux1, rhs, innerTolerance, work, fastMethod);
            for (int c = 0; c < size; c++) {
                rhs[c] = s12[c] * flux1[c];
            }
            inner += solveGroup(m2, flux2, rhs, innerTolerance, work, fastMethod);
            Arrays.fill(rhs, 0);

            production(produced, fissile, nsf1, nsf2, flux1, flux2);
            double kNew = total(produced) / total(source);
            scale(produced, 1 / kNew);
            double change = 0;
            double squares = 0;
            boolean negative = false;
            for (int f = 0; f < n; f++) {
                double d = produced[f] - source[f];
                change = Math.max(change, Math.abs(d) / Math.max(Math.abs(source[f]), NEGLIGIBLE));
                squares += d * d;
                negative |= produced[f] < -NEGLIGIBLE;
            }
            overallChange = Math.sqrt(squares / GroupMatrix.dot(source, source));
            double kChange = Math.abs(kNew - k);
            k = kNew;
            if (!Double.isFinite(k) || !Double.isFinite(change)) {
                throw new SolverException("The solution blew up at step " + outer);
            }
            if (!negative && kChange < options.kTolerance() && change < options.sourceTolerance()) {
                Solution answer = Solution.create(model, m1, m2, k, flux1, flux2, outer, inner);
                if (answer.residual() < options.sourceTolerance()) {
                    return answer;
                }
            }
            if (subspace == null) {
                System.arraycopy(produced, 0, source, 0, n);
            } else if (negative && change < options.sourceTolerance()) {
                subspace.forget();
                for (int f = 0; f < n; f++) {
                    source[f] = Math.abs(produced[f]);
                }
                scale(source, n / total(source));
            } else {
                scale(produced, k);
                subspace.improve(source, produced, source);
            }
        }
        throw new SolverException("No answer after " + options.maxOuter() + " steps, k = " + k);
    }

    private static boolean hasFuel(CoreModel model) {
        for (int p : model.cells) {
            if (p >= 0 && model.palette[p].isFissile()) {
                return true;
            }
        }
        return false;
    }

    private static int solveGroup(GroupMatrix matrix, double[] flux, double[] rhs, double tolerance,
                                  double[][] work, boolean cg) {
        return cg ? matrix.solveCg(flux, rhs, tolerance, MAX_INNER, work)
                : matrix.solveSor(flux, rhs, tolerance, MAX_INNER, work[0]);
    }

    private static void production(double[] out, int[] cells, double[] nsf1, double[] nsf2,
                                   double[] flux1, double[] flux2) {
        for (int f = 0; f < out.length; f++) {
            out[f] = nsf1[f] * flux1[cells[f]] + nsf2[f] * flux2[cells[f]];
        }
    }

    private static double total(double[] values) {
        double sum = 0;
        for (double v : values) {
            sum += v;
        }
        return sum;
    }

    private static void scale(double[] values, double factor) {
        for (int c = 0; c < values.length; c++) {
            values[c] *= factor;
        }
    }
}
