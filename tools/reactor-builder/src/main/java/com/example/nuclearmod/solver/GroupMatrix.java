package com.example.nuclearmod.solver;

import java.util.Arrays;

class GroupMatrix {
    final int nx;
    final int ny;
    final int nz;
    final int sy;
    final int sz;
    final int size;
    final double[] diag;
    final double[] cx;
    final double[] cy;
    final double[] cz;
    final double[] edgeLoss;

    private final double sorOmega;

    GroupMatrix(CoreModel model, boolean fast) {
        nx = model.nx;
        ny = model.ny;
        nz = model.nz;
        sy = nx + 2;
        sz = sy * (ny + 2);
        size = Math.multiplyExact(sz, nz + 2);
        diag = new double[size];
        cx = new double[size];
        cy = new double[size];
        cz = new double[size];
        edgeLoss = new double[size];
        Arrays.fill(diag, 1.0);

        double jacobiRadius = 0;
        double[] neighbour = new double[6];
        for (int k = 0; k < nz; k++) {
            for (int j = 0; j < ny; j++) {
                for (int i = 0; i < nx; i++) {
                    Material m = model.material(i, j, k);
                    if (m == null) {
                        continue;
                    }
                    int c = at(i, j, k);
                    double d = fast ? m.d1() : m.d2();
                    double removal = (fast ? m.sa1() + m.s12() : m.sa2()) + d * model.axialBuckling;
                    neighbour[0] = i > 0 ? inner(model, d, i - 1, j, k, fast, model.h) : -1;
                    neighbour[1] = i < nx - 1 ? inner(model, d, i + 1, j, k, fast, model.h) : -1;
                    neighbour[2] = j > 0 ? inner(model, d, i, j - 1, k, fast, model.h) : -1;
                    neighbour[3] = j < ny - 1 ? inner(model, d, i, j + 1, k, fast, model.h) : -1;
                    neighbour[4] = k > 0 ? inner(model, d, i, j, k - 1, fast, model.hz) : -1;
                    neighbour[5] = k < nz - 1 ? inner(model, d, i, j, k + 1, fast, model.hz) : -1;
                    double coupled = 0;
                    double lost = 0;
                    for (int side = 0; side < 6; side++) {
                        if (neighbour[side] > 0) {
                            coupled += neighbour[side];
                        } else {
                            double gamma = neighbour[side] < 0 ? model.gamma[side] : model.gammaOutside;
                            double h = side < 4 ? model.h : model.hz;
                            lost += 1.0 / (h * (1.0 / gamma + h / (2.0 * d)));
                        }
                    }
                    cx[c] = Math.max(neighbour[1], 0);
                    cy[c] = Math.max(neighbour[3], 0);
                    cz[c] = Math.max(neighbour[5], 0);
                    edgeLoss[c] = lost;
                    diag[c] = coupled + lost + removal;
                    jacobiRadius = Math.max(jacobiRadius, coupled / diag[c]);
                }
            }
        }
        sorOmega = 2.0 / (1.0 + Math.sqrt(Math.max(1e-6, 1.0 - jacobiRadius * jacobiRadius)));
    }

    private static double inner(CoreModel model, double d, int i, int j, int k, boolean fast,
                                double h) {
        Material other = model.material(i, j, k);
        if (other == null) {
            return 0;
        }
        double e = fast ? other.d1() : other.d2();
        return 2.0 * d * e / ((d + e) * h * h);
    }

    int at(int i, int j, int k) {
        return (k + 1) * sz + (j + 1) * sy + i + 1;
    }

    double multiply(double[] x, double[] out) {
        double dot = 0;
        for (int k = 0; k < nz; k++) {
            for (int j = 0; j < ny; j++) {
                int start = at(0, j, k);
                multiplyRow(x, out, start, start + nx);
                dot += dotRow(x, out, start, start + nx);
            }
        }
        return dot;
    }

    private void multiplyRow(double[] x, double[] out, int from, int to) {
        final double[] diag = this.diag;
        final double[] cx = this.cx;
        final double[] cy = this.cy;
        final double[] cz = this.cz;
        final int sy = this.sy;
        final int sz = this.sz;
        for (int c = from; c < to; c++) {
            out[c] = diag[c] * x[c]
                    - cx[c] * x[c + 1] - cx[c - 1] * x[c - 1]
                    - cy[c] * x[c + sy] - cy[c - sy] * x[c - sy]
                    - cz[c] * x[c + sz] - cz[c - sz] * x[c - sz];
        }
    }

    private static double dotRow(double[] a, double[] b, int from, int to) {
        double s0 = 0;
        double s1 = 0;
        double s2 = 0;
        double s3 = 0;
        int c = from;
        for (; c + 3 < to; c += 4) {
            s0 += a[c] * b[c];
            s1 += a[c + 1] * b[c + 1];
            s2 += a[c + 2] * b[c + 2];
            s3 += a[c + 3] * b[c + 3];
        }
        for (; c < to; c++) {
            s0 += a[c] * b[c];
        }
        return s0 + s1 + s2 + s3;
    }

    static double dot(double[] a, double[] b) {
        return dotRow(a, b, 0, a.length);
    }

    double relativeResidual(double[] x, double[] b, double[] work) {
        multiply(x, work);
        double sum = 0;
        for (int c = 0; c < size; c++) {
            double r = b[c] - work[c];
            sum += r * r;
        }
        return Math.sqrt(sum / dot(b, b));
    }

    int solveSor(double[] x, double[] b, double tolerance, int maxSweeps, double[] work) {
        for (int sweep = 1; sweep <= maxSweeps; sweep++) {
            for (int colour = 0; colour < 2; colour++) {
                for (int k = 0; k < nz; k++) {
                    for (int j = 0; j < ny; j++) {
                        int row = at(0, j, k);
                        for (int c = row + ((colour + j + k) & 1); c < row + nx; c += 2) {
                            double in = b[c]
                                    + cx[c] * x[c + 1] + cx[c - 1] * x[c - 1]
                                    + cy[c] * x[c + sy] + cy[c - sy] * x[c - sy]
                                    + cz[c] * x[c + sz] + cz[c - sz] * x[c - sz];
                            x[c] += sorOmega * (in / diag[c] - x[c]);
                        }
                    }
                }
            }
            if (sweep % 5 == 0 && relativeResidual(x, b, work) <= tolerance) {
                return sweep;
            }
        }
        throw new SolverException("SOR did not converge in " + maxSweeps + " sweeps");
    }

    int solveCg(double[] x, double[] b, double tolerance, int maxIterations, double[][] work) {
        double[] r = work[0];
        double[] p = work[1];
        double[] q = work[2];
        double target = tolerance * tolerance * dot(b, b);
        multiply(x, q);
        double rr = 0;
        double rz = 0;
        for (int c = 0; c < size; c++) {
            r[c] = b[c] - q[c];
            p[c] = r[c] / diag[c];
            rr += r[c] * r[c];
            rz += r[c] * p[c];
        }
        for (int iteration = 0; iteration < maxIterations; iteration++) {
            if (rr <= target) {
                return iteration;
            }
            double alpha = rz / multiply(p, q);
            for (int c = 0; c < size; c++) {
                x[c] += alpha * p[c];
                r[c] -= alpha * q[c];
            }
            rr = dot(r, r);
            for (int c = 0; c < size; c++) {
                q[c] = r[c] / diag[c];
            }
            double rzNew = dot(r, q);
            double beta = rzNew / rz;
            rz = rzNew;
            for (int c = 0; c < size; c++) {
                p[c] = q[c] + beta * p[c];
            }
        }
        throw new SolverException("Conjugate gradient did not converge in " + maxIterations + " iterations");
    }
}
