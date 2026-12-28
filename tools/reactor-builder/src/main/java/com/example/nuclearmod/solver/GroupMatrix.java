package com.example.nuclearmod.solver;

import java.util.Arrays;

final class GroupMatrix {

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
    final double[] cxMinus;
    final double[] cyMinus;
    final double[] czMinus;
    final double[] edgeLoss;
    final FaceAveraging faceAveraging;
    private final boolean hasDiscontinuityFactors;
    private final double sorOmega;

    GroupMatrix(CoreModel model, boolean fast) {
        this(model, fast, FaceAveraging.HARMONIC);
    }

    GroupMatrix(CoreModel model, boolean fast, FaceAveraging faceAveraging) {
        this.nx = model.nx;
        this.ny = model.ny;
        this.nz = model.nz;
        this.sy = nx + 2;
        this.sz = sy * (ny + 2);
        this.size = Math.multiplyExact(sz, nz + 2);
        this.faceAveraging = faceAveraging;
        this.diag = new double[size];
        this.cx = new double[size];
        this.cy = new double[size];
        this.cz = new double[size];
        this.cxMinus = new double[size];
        this.cyMinus = new double[size];
        this.czMinus = new double[size];
        this.edgeLoss = new double[size];
        Arrays.fill(diag, 1.0);

        double maxRatio = 0.0;
        boolean discontinuity = false;
        for (int k = 0; k < nz; k++) {
            for (int j = 0; j < ny; j++) {
                for (int i = 0; i < nx; i++) {
                    Material material = model.material(i, j, k);
                    if (material == null) {
                        continue;
                    }
                    int p = at(i, j, k);
                    double d = fast ? material.d1() : material.d2();
                    double base = fast ? material.sa1() + material.s12() : material.sa2();
                    base += d * model.axialBuckling;

                    double diagonal = base;
                    double leakage = 0.0;

                    for (int dir = 0; dir < 6; dir++) {
                        int ni = i + (dir == 0 ? -1 : dir == 1 ? 1 : 0);
                        int nj = j + (dir == 2 ? -1 : dir == 3 ? 1 : 0);
                        int nk = k + (dir == 4 ? -1 : dir == 5 ? 1 : 0);
                        double spacing = dir < 4 ? model.h : model.hz;

                        Material neighbour;
                        if (ni < 0 || nj < 0 || nk < 0
                                || ni >= nx || nj >= ny || nk >= nz) {
                            neighbour = null;
                        } else {
                            neighbour = model.material(ni, nj, nk);
                        }

                        if (neighbour == null) {

                            double gamma;
                            if (ni < 0 || nj < 0 || nk < 0
                                    || ni >= nx || nj >= ny || nk >= nz) {
                                gamma = model.gamma[dir];
                            } else {
                                gamma = model.gammaOutside;
                            }
                            leakage += edgeLoss(d, spacing, gamma);
                            continue;
                        }

                        double dn = fast ? neighbour.d1() : neighbour.d2();
                        double face;
                        if (faceAveraging == FaceAveraging.HARMONIC) {
                            face = 2.0 * d * dn / (d + dn);
                        } else {
                            face = 0.5 * (d + dn);
                        }
                        double coefficient = face / (spacing * spacing);
                        diagonal += coefficient;
                        double currentFactor = fast
                                ? material.discontinuityFactors().fast(dir)
                                : material.discontinuityFactors().thermal(dir);
                        double neighbourFactor = fast
                                ? neighbour.discontinuityFactors().fast(dir ^ 1)
                                : neighbour.discontinuityFactors().thermal(dir ^ 1);
                        double ratio = neighbourFactor / currentFactor;
                        if (ratio != 1.0) {
                            discontinuity = true;
                        }
                        if (dir == 0) {
                            cxMinus[p] = coefficient * ratio;
                        } else if (dir == 1) {
                            cx[p] = coefficient * ratio;
                        } else if (dir == 2) {
                            cyMinus[p] = coefficient * ratio;
                        } else if (dir == 3) {
                            cy[p] = coefficient * ratio;
                        } else if (dir == 4) {
                            czMinus[p] = coefficient * ratio;
                        } else {
                            cz[p] = coefficient * ratio;
                        }
                    }

                    diag[p] = diagonal + leakage;
                    edgeLoss[p] = leakage;
                    if (diagonal > 0.0) {
                        maxRatio = Math.max(maxRatio, leakage / diagonal);
                    }
                }
            }
        }
        this.hasDiscontinuityFactors = discontinuity;
        this.sorOmega = 2.0 / (1.0 + Math.sqrt(Math.max(1.0 - maxRatio * maxRatio, 1.0e-6)));
    }

    private static double edgeLoss(double d, double spacing, double gamma) {
        if (gamma == 0.0) {
            return 0.0;
        }
        if (Double.isInfinite(gamma)) {
            return 2.0 * d / (spacing * spacing);
        }
        return 1.0 / (spacing * (1.0 / gamma + spacing / (2.0 * d)));
    }

    int at(int i, int j, int k) {
        return (i + 1) + sy * ((j + 1) + (ny + 2) * (k + 1));
    }

    double multiply(double[] x, double[] out) {
        Arrays.fill(out, 0.0);
        double result = 0.0;
        for (int k = 0; k < nz; k++) {
            for (int j = 0; j < ny; j++) {
                int row = at(0, j, k);
                for (int i = 0; i < nx; i++, row++) {
                    int p = row;
                    double v = diag[p] * x[p];
                    if (cx[p] != 0.0) {
                        v -= cx[p] * x[p + 1];
                    }
                    if (cy[p] != 0.0) {
                        v -= cy[p] * x[p + sy];
                    }
                    if (cz[p] != 0.0) {
                        v -= cz[p] * x[p + sz];
                    }
                    if (i > 0) {
                        v -= cxMinus[p] * x[p - 1];
                    }
                    if (j > 0) {
                        v -= cyMinus[p] * x[p - sy];
                    }
                    if (k > 0) {
                        v -= czMinus[p] * x[p - sz];
                    }
                    out[p] = v;
                    result += x[p] * v;
                }
            }
        }

        for (int p = 0; p < size; p++) {
            if (isPad(p)) {
                out[p] = x[p];
                result += x[p] * x[p];
            }
        }
        return result;
    }

    private boolean isPad(int p) {
        int x = p % sy;
        int y = (p / sy) % (ny + 2);
        int z = p / sz;
        return x == 0 || x == nx + 1 || y == 0 || y == ny + 1
                || z == 0 || z == nz + 1;
    }

    static double dot(double[] a, double[] b) {
        double s = 0.0;
        for (int i = 0; i < a.length; i++) {
            s += a[i] * b[i];
        }
        return s;
    }

    double relativeResidual(double[] x, double[] ax, double[] b) {
        double r2 = 0.0;
        double b2 = 0.0;
        for (int i = 0; i < size; i++) {
            double r = b[i] - ax[i];
            r2 += r * r;
            b2 += b[i] * b[i];
        }
        return Math.sqrt(r2 / Math.max(b2, 1.0e-300));
    }

    int solveCg(double[] b, double[] x, double tolerance, int maxIter, double[][] scratch) {
        double[] r = scratch.length > 0 && scratch[0] != null ? scratch[0] : new double[size];
        double[] z = scratch.length > 1 && scratch[1] != null ? scratch[1] : new double[size];
        double[] p = scratch.length > 2 && scratch[2] != null ? scratch[2] : new double[size];
        double[] ap = scratch.length > 3 && scratch[3] != null ? scratch[3] : new double[size];
        double[] ax = scratch.length > 4 && scratch[4] != null ? scratch[4] : new double[size];

        multiply(x, ax);
        for (int i = 0; i < size; i++) {
            r[i] = b[i] - ax[i];
        }
        double bnorm = Math.sqrt(dot(b, b));
        if (bnorm <= 1.0e-300) {
            return 0;
        }
        for (int i = 0; i < size; i++) {
            z[i] = Math.abs(diag[i]) > 1.0e-300 ? r[i] / diag[i] : r[i];
            p[i] = z[i];
        }
        double rz = dot(r, z);
        for (int it = 0; it < maxIter; it++) {
            multiply(p, ap);
            double pap = dot(p, ap);
            if (!(pap > 0.0)) {
                return it;
            }
            double alpha = rz / pap;
            for (int i = 0; i < size; i++) {
                x[i] += alpha * p[i];
                r[i] -= alpha * ap[i];
            }
            double rnorm = Math.sqrt(dot(r, r));
            if (rnorm <= tolerance * bnorm) {
                return it + 1;
            }
            for (int i = 0; i < size; i++) {
                z[i] = Math.abs(diag[i]) > 1.0e-300 ? r[i] / diag[i] : r[i];
            }
            double rzNew = dot(r, z);
            if (rz == 0.0) {
                return it + 1;
            }
            double beta = rzNew / rz;
            for (int i = 0; i < size; i++) {
                p[i] = z[i] + beta * p[i];
            }
            rz = rzNew;
        }
        return maxIter;
    }

    int solveBicgstab(double[] b, double[] x, double tolerance, int maxIter) {
        double[] r = new double[size];
        double[] rHat = new double[size];
        double[] p = new double[size];
        double[] pHat = new double[size];
        double[] v = new double[size];
        double[] s = new double[size];
        double[] sHat = new double[size];
        double[] t = new double[size];
        double[] ax = new double[size];

        multiply(x, ax);
        for (int i = 0; i < size; i++) {
            r[i] = b[i] - ax[i];
        }
        double bnorm = Math.sqrt(dot(b, b));
        if (bnorm <= 1.0e-300) {
            return 0;
        }
        System.arraycopy(r, 0, rHat, 0, size);
        double rho = 1.0;
        double alpha = 1.0;
        double omega = 1.0;
        for (int it = 0; it < maxIter; it++) {
            double rhoNew = dot(rHat, r);
            if (Math.abs(rhoNew) <= 1.0e-300) {
                return it;
            }
            if (it == 0) {
                System.arraycopy(r, 0, p, 0, size);
            } else {
                double beta = (rhoNew / rho) * (alpha / omega);
                for (int i = 0; i < size; i++) {
                    p[i] = r[i] + beta * (p[i] - omega * v[i]);
                }
            }
            for (int i = 0; i < size; i++) {
                pHat[i] = p[i] / diag[i];
            }
            multiply(pHat, v);
            double denominator = dot(rHat, v);
            if (Math.abs(denominator) <= 1.0e-300) {
                return it;
            }
            alpha = rhoNew / denominator;
            for (int i = 0; i < size; i++) {
                s[i] = r[i] - alpha * v[i];
            }
            double snorm = Math.sqrt(dot(s, s));
            if (snorm <= tolerance * bnorm) {
                for (int i = 0; i < size; i++) {
                    x[i] += alpha * pHat[i];
                }
                return it + 1;
            }
            for (int i = 0; i < size; i++) {
                sHat[i] = s[i] / diag[i];
            }
            multiply(sHat, t);
            double tt = dot(t, t);
            if (!(tt > 0.0)) {
                for (int i = 0; i < size; i++) {
                    x[i] += alpha * pHat[i];
                }
                return it + 1;
            }
            omega = dot(t, s) / tt;
            for (int i = 0; i < size; i++) {
                x[i] += alpha * pHat[i] + omega * sHat[i];
            }
            for (int i = 0; i < size; i++) {
                r[i] = s[i] - omega * t[i];
            }
            if (Math.sqrt(dot(r, r)) <= tolerance * bnorm) {
                return it + 1;
            }
            if (Math.abs(omega) <= 1.0e-300) {
                return it + 1;
            }
            rho = rhoNew;
        }
        return maxIter;
    }

    int solveSor(double[] b, double[] x, double omega, int maxIter, double[] scratch) {
        double[] ax = scratch != null && scratch.length > 0 ? scratch : new double[size];
        for (int it = 0; it < maxIter; it++) {
            multiply(x, ax);
            double rnorm = 0.0;
            double bnorm = Math.sqrt(dot(b, b));
            for (int i = 0; i < size; i++) {
                double r = b[i] - ax[i];
                rnorm += r * r;
            }
            if (Math.sqrt(rnorm) <= 1.0e-12 * Math.max(bnorm, 1.0e-300)) {
                return it;
            }
            for (int k = 0; k < nz; k++) {
                for (int j = 0; j < ny; j++) {
                    for (int i = 0; i < nx; i++) {
                        int p = at(i, j, k);
                        double sum = b[p];
                        if (cx[p] != 0.0) {
                            sum += cx[p] * x[p + 1];
                        }
                        if (cy[p] != 0.0) {
                            sum += cy[p] * x[p + sy];
                        }
                        if (cz[p] != 0.0) {
                            sum += cz[p] * x[p + sz];
                        }
                        if (i > 0) {
                            sum += cxMinus[p] * x[p - 1];
                        }
                        if (j > 0) {
                            sum += cyMinus[p] * x[p - sy];
                        }
                        if (k > 0) {
                            sum += czMinus[p] * x[p - sz];
                        }
                        if (diag[p] != 0.0) {
                            x[p] = (1.0 - omega) * x[p] + omega * sum / diag[p];
                        }
                    }
                }
            }
        }
        return maxIter;
    }

    double sorOmega() {
        return sorOmega;
    }

    boolean hasDiscontinuityFactors() {
        return hasDiscontinuityFactors;
    }
}
