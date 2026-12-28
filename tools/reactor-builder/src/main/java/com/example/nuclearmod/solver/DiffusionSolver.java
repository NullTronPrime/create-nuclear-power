package com.example.nuclearmod.solver;

import java.util.Arrays;

public final class DiffusionSolver {

    private static final int MAX_INNER = 1000;
    private static final double NEGLIGIBLE = 1.0e-13;

    private DiffusionSolver() {
    }

    public static Solution solve(CoreModel model) {
        return solve(model, SolverOptions.FAST, null);
    }

    public static Solution solve(CoreModel model, SolverOptions options, Solution previous) {
        if (model == null) {
            throw new IllegalArgumentException("model must not be null");
        }
        if (options == null) {
            options = SolverOptions.FAST;
        }
        boolean fastMethod = options.method() == SolverOptions.Method.FAST;

        GroupMatrix fastGroup = new GroupMatrix(model, true, options.faceAveraging());
        GroupMatrix slowGroup = new GroupMatrix(model, false, options.faceAveraging());
        boolean nonsymmetric = fastGroup.hasDiscontinuityFactors()
                || slowGroup.hasDiscontinuityFactors();
        int size = fastGroup.size;

        int[] fuelIndex = new int[model.cellCount()];
        double[] nsf1 = new double[model.cellCount()];
        double[] nsf2 = new double[model.cellCount()];
        int fuelCount = 0;
        double[] s12 = new double[size];
        for (int z = 0; z < model.nz; z++) {
            for (int y = 0; y < model.ny; y++) {
                for (int x = 0; x < model.nx; x++) {
                    Material material = model.material(x, y, z);
                    if (material == null) {
                        continue;
                    }
                    int q = fastGroup.at(x, y, z);
                    s12[q] = material.s12();
                    if (material.isFissile()) {
                        fuelIndex[fuelCount] = q;
                        nsf1[fuelCount] = material.nsf1();
                        nsf2[fuelCount] = material.nsf2();
                        fuelCount++;
                    }
                }
            }
        }
        if (fuelCount == 0) {
            throw new SolverException("There is no fuel in this layout");
        }
        fuelIndex = Arrays.copyOf(fuelIndex, fuelCount);
        nsf1 = Arrays.copyOf(nsf1, fuelCount);
        nsf2 = Arrays.copyOf(nsf2, fuelCount);

        double[] flux1 = new double[size];
        double[] flux2 = new double[size];
        double k = 1.0;
        if (previous != null) {
            previous.copyFluxInto(model, flux1, flux2);
            k = previous.k();
        } else {
            for (int z = 0; z < model.nz; z++) {
                for (int y = 0; y < model.ny; y++) {
                    for (int x = 0; x < model.nx; x++) {
                        if (model.material(x, y, z) != null) {
                            int q = fastGroup.at(x, y, z);
                            flux1[q] = 1.0;
                            flux2[q] = 1.0;
                        }
                    }
                }
            }
        }

        double[] source = new double[fuelCount];
        double[] produced = new double[fuelCount];
        double[] nextSource = new double[fuelCount];
        double[] rhs = new double[size];
        double[][] scratch = new double[5][size];

        production(flux1, flux2, fuelIndex, nsf1, nsf2, source);
        double initialAverage = total(source) / fuelCount;
        if (!Double.isFinite(initialAverage)) {
            throw new SolverException("The starting flux makes no fission");
        }
        if (initialAverage <= 0.0) {

            Arrays.fill(source, 1.0);
            initialAverage = 1.0;
        }
        scale(source, 1.0 / initialAverage);
        scale(flux1, 1.0 / initialAverage);
        scale(flux2, 1.0 / initialAverage);

        double residual = 1.0;
        int outerSteps = 0;
        int innerSteps = 0;
        SourceSubspace accelerator = fastMethod ? new SourceSubspace() : null;

        for (int outer = 1; outer <= options.maxOuter(); outer++) {
            outerSteps = outer;
            double innerTolerance = Math.max(NEGLIGIBLE,
                    Math.min(0.01, (outer < 120 ? 0.02 : 0.001) * residual));

            Arrays.fill(rhs, 0.0);
            for (int i = 0; i < fuelCount; i++) {
                rhs[fuelIndex[i]] = source[i];
            }
            innerSteps += nonsymmetric
                    ? fastGroup.solveBicgstab(rhs, flux1, innerTolerance, MAX_INNER)
                    : fastGroup.solveCg(rhs, flux1, innerTolerance, MAX_INNER, scratch);

            Arrays.fill(rhs, 0.0);
            for (int q = 0; q < size; q++) {
                if (s12[q] != 0.0) {
                    rhs[q] = s12[q] * flux1[q];
                }
            }
            innerSteps += nonsymmetric
                    ? slowGroup.solveBicgstab(rhs, flux2, innerTolerance, MAX_INNER)
                    : slowGroup.solveCg(rhs, flux2, innerTolerance, MAX_INNER, scratch);

            production(flux1, flux2, fuelIndex, nsf1, nsf2, produced);
            double producedTotal = total(produced);
            double sourceTotal = total(source);
            double newK = producedTotal / sourceTotal;
            if (!Double.isFinite(newK) || newK <= 0.0) {
                throw new SolverException("Outer iteration " + outer
                        + " produced an invalid k: " + newK);
            }
            double average = producedTotal / fuelCount;
            if (!Double.isFinite(average) || average <= 0.0) {
                throw new SolverException("Outer iteration " + outer
                        + " produced an invalid fission source: " + average);
            }
            for (int i = 0; i < fuelCount; i++) {
                produced[i] /= average;
            }

            double difference2 = 0.0;
            double norm2 = 0.0;
            boolean negative = false;
            for (int i = 0; i < fuelCount; i++) {
                double d = produced[i] - source[i];
                difference2 += d * d;
                norm2 += produced[i] * produced[i];
                if (produced[i] < -0.001) {
                    negative = true;
                }
            }
            residual = Math.sqrt(difference2 / Math.max(norm2, 1.0e-300));
            double dk = Math.abs(newK - k);
            k = newK;

            if (!Double.isFinite(residual)) {
                throw new SolverException("Outer iteration " + outer
                        + " produced a non-finite source residual");
            }
            if (!negative && dk < options.kTolerance() && residual < options.sourceTolerance()) {
                return Solution.create(model, fastGroup, slowGroup, k,
                        flux1, flux2, outerSteps, innerSteps);
            }

            if (accelerator != null) {
                if (negative && residual < options.sourceTolerance()) {
                    accelerator.forget();
                    for (int i = 0; i < fuelCount; i++) {
                        nextSource[i] = Math.abs(produced[i]);
                    }
                } else if (negative) {
                    accelerator.forget();
                    System.arraycopy(produced, 0, nextSource, 0, fuelCount);
                } else {
                    accelerator.improve(source, produced, nextSource);
                }
                double nextTotal = total(nextSource);
                boolean usable = Double.isFinite(nextTotal) && nextTotal > 0.0;
                if (usable) {
                    for (int i = 0; i < fuelCount; i++) {
                        if (!Double.isFinite(nextSource[i]) || nextSource[i] < -0.05) {
                            usable = false;
                            break;
                        }
                    }
                }
                if (usable) {
                    scale(nextSource, fuelCount / nextTotal);
                } else {
                    accelerator.forget();
                    System.arraycopy(produced, 0, nextSource, 0, fuelCount);
                }
            } else {
                System.arraycopy(produced, 0, nextSource, 0, fuelCount);
            }

            double[] swap = source;
            source = nextSource;
            nextSource = swap;
        }

        throw new SolverException("Did not converge in " + options.maxOuter()
                + " outer iterations (k=" + k + ", residual=" + residual + ")");
    }

    private static void production(double[] flux1, double[] flux2, int[] fuelIndex,
                                   double[] nsf1, double[] nsf2, double[] out) {
        for (int i = 0; i < fuelIndex.length; i++) {
            int q = fuelIndex[i];
            out[i] = nsf1[i] * flux1[q] + nsf2[i] * flux2[q];
        }
    }

    private static double total(double[] values) {
        double sum = 0.0;
        for (double value : values) {
            sum += value;
        }
        return sum;
    }

    private static void scale(double[] values, double factor) {
        for (int i = 0; i < values.length; i++) {
            values[i] *= factor;
        }
    }
}
