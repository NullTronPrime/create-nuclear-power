package com.example.nuclearmod.solver;

import java.util.Arrays;
import java.util.stream.IntStream;

final class NodalMatrix extends GroupMatrix {
    final double[][] out;
    final double[][] in;
    final double[][] edge;
    private final double[] removal;
    private static final double MOST_CURRENT = 0.5;

    private final double hx;
    private final double hz;
    private final int[] step;
    private final double[][] straight;
    private final double[][] scratch;
    private final double[][] plainEdge = new double[6][];
    private final int[] innerFaces;
    private final int[] outerFaces;

    NodalMatrix(CoreModel model, boolean fast) {
        super(model, fast);
        hx = model.h;
        hz = model.hz;
        step = new int[] {1, sy, sz};
        straight = new double[][] {cx, cy, cz};
        out = new double[][] {cx.clone(), cy.clone(), cz.clone()};
        in = new double[][] {cx.clone(), cy.clone(), cz.clone()};
        edge = new double[6][size];
        removal = new double[size];
        scratch = new double[5][size];
        for (int k = 0; k < nz; k++) {
            for (int j = 0; j < ny; j++) {
                for (int i = 0; i < nx; i++) {
                    Material m = model.material(i, j, k);
                    if (m == null) {
                        continue;
                    }
                    int c = at(i, j, k);
                    double d = fast ? m.d1() : m.d2();
                    removal[c] = (fast ? m.sa1() + m.s12() : m.sa2()) + d * model.axialBuckling;
                    for (int side = 0; side < 6; side++) {
                        if (!hasNeighbour(side, c)) {
                            double h = side < 4 ? model.h : model.hz;
                            edge[side][c] = 1.0 / (h * (1.0 / gamma(model, side, i, j, k) + h / (2.0 * d)));
                        }
                    }
                }
            }
        }
        for (int side = 0; side < 6; side++) {
            plainEdge[side] = edge[side].clone();
        }
        innerFaces = IntStream.range(0, 3 * size).filter(f -> straight[f / size][f % size] > 0).toArray();
        outerFaces = IntStream.range(0, 6 * size).filter(f -> edge[f / size][f % size] > 0).toArray();
    }

    boolean hasNeighbour(int side, int c) {
        int direction = side / 2;
        return straight[direction][side % 2 == 0 ? c - step[direction] : c] > 0;
    }

    static double gamma(CoreModel model, int side, int i, int j, int k) {
        boolean atEnd = switch (side) {
            case 0 -> i == 0;
            case 1 -> i == model.nx - 1;
            case 2 -> j == 0;
            case 3 -> j == model.ny - 1;
            case 4 -> k == 0;
            default -> k == model.nz - 1;
        };
        return atEnd ? model.gamma[side] : model.gammaOutside;
    }

    void startFrom(NodalMatrix other) {
        for (int f : innerFaces) {
            int d = f / size;
            int c = f % size;
            if (other.straight[d][c] > 0) {
                setShift(d, c, (other.in[d][c] - other.out[d][c]) / 2 * straight[d][c] / other.straight[d][c]);
            }
        }
        for (int f : outerFaces) {
            int side = f / size;
            int c = f % size;
            if (other.plainEdge[side][c] > 0) {
                setLoss(side, c, other.edge[side][c] * plainEdge[side][c] / other.plainEdge[side][c]);
            }
        }
        rebuild();
    }

    void setFace(int d, int c, double current, double here, double there) {
        if (here > 0 && there > 0) {
            double plain = straight[d][c];
            double shift = (plain * (here - there) - current) / (here + there);
            if (shift > plain) {
                shift = -current / there / 2;
            } else if (shift < -plain) {
                shift = -current / here / 2;
            }
            setShift(d, c, shift);
        }
    }

    void setEdge(int side, int c, double current, double here) {
        if (here > 0) {
            setLoss(side, c, current / here);
        }
    }

    void leakage(int d, double[] flux, double[] result) {
        double[] a = out[d];
        double[] b = in[d];
        double[] low = edge[2 * d];
        double[] high = edge[2 * d + 1];
        int s = step[d];
        for (int c = s; c < size - s; c++) {
            result[c] = (a[c] + b[c - s] + low[c] + high[c]) * flux[c] - b[c] * flux[c + s] - a[c - s] * flux[c - s];
        }
    }

    int faceCount() {
        return innerFaces.length + outerFaces.length;
    }

    void readFaces(double[] list, int at) {
        for (int f : innerFaces) {
            int d = f / size;
            int c = f % size;
            list[at++] = (in[d][c] - out[d][c]) / 2;
        }
        for (int f : outerFaces) {
            list[at++] = edge[f / size][f % size];
        }
    }

    void writeFaces(double[] list, int at) {
        for (int f : innerFaces) {
            setShift(f / size, f % size, list[at++]);
        }
        for (int f : outerFaces) {
            setLoss(f / size, f % size, list[at++]);
        }
        rebuild();
    }

    void weights(double[] list, int at, double[] flux) {
        for (int f : innerFaces) {
            int c = f % size;
            list[at++] = flux[c] + flux[c + step[f / size]];
        }
        for (int f : outerFaces) {
            list[at++] = flux[f % size];
        }
    }

    private void setShift(int d, int c, double shift) {
        double plain = straight[d][c];
        double most = Math.max(2 * plain, MOST_CURRENT / (d < 2 ? hx : hz));
        double s = Math.clamp(shift, -most / 2, most / 2);
        out[d][c] = s >= plain ? 0 : s <= -plain ? -2 * s : plain - s;
        in[d][c] = s <= -plain ? 0 : s >= plain ? 2 * s : plain + s;
    }

    private void setLoss(int side, int c, double loss) {
        double h = side < 4 ? hx : hz;
        edge[side][c] = Math.clamp(loss, 0, Math.max(4 * plainEdge[side][c], MOST_CURRENT / h));
    }

    void rebuild() {
        for (int k = 0; k < nz; k++) {
            for (int j = 0; j < ny; j++) {
                for (int c = at(0, j, k), end = c + nx; c < end; c++) {
                    if (removal[c] == 0 && !used(c)) {
                        continue;
                    }
                    double lost = 0;
                    for (double[] side : edge) {
                        lost += side[c];
                    }
                    edgeLoss[c] = lost;
                    diag[c] = removal[c] + lost + out[0][c] + out[1][c] + out[2][c]
                            + in[0][c - 1] + in[1][c - sy] + in[2][c - sz];
                }
            }
        }
    }

    private boolean used(int c) {
        for (int side = 0; side < 6; side++) {
            if (edge[side][c] > 0 || hasNeighbour(side, c)) {
                return true;
            }
        }
        return false;
    }

    @Override
    double multiply(double[] x, double[] result) {
        final double[] ox = out[0];
        final double[] oy = out[1];
        final double[] oz = out[2];
        final double[] ix = in[0];
        final double[] iy = in[1];
        final double[] iz = in[2];
        double dot = 0;
        for (int k = 0; k < nz; k++) {
            for (int j = 0; j < ny; j++) {
                for (int c = at(0, j, k), end = c + nx; c < end; c++) {
                    double v = diag[c] * x[c]
                            - ix[c] * x[c + 1] - ox[c - 1] * x[c - 1]
                            - iy[c] * x[c + sy] - oy[c - sy] * x[c - sy]
                            - iz[c] * x[c + sz] - oz[c - sz] * x[c - sz];
                    result[c] = v;
                    dot += v * x[c];
                }
            }
        }
        return dot;
    }

    @Override
    int solveSor(double[] x, double[] b, double tolerance, int maxSweeps, double[] work) {
        for (int sweep = 1; sweep <= maxSweeps; sweep++) {
            for (int colour = 0; colour < 2; colour++) {
                for (int k = 0; k < nz; k++) {
                    for (int j = 0; j < ny; j++) {
                        int row = at(0, j, k);
                        for (int c = row + ((colour + j + k) & 1); c < row + nx; c += 2) {
                            x[c] = (b[c] + in[0][c] * x[c + 1] + out[0][c - 1] * x[c - 1]
                                    + in[1][c] * x[c + sy] + out[1][c - sy] * x[c - sy]
                                    + in[2][c] * x[c + sz] + out[2][c - sz] * x[c - sz]) / diag[c];
                        }
                    }
                }
            }
            if (sweep % 5 == 0 && relativeResidual(x, b, work) <= tolerance) {
                return sweep;
            }
        }
        throw new SolverException("The inner solve did not converge in " + maxSweeps + " sweeps");
    }

    @Override
    int solveCg(double[] x, double[] b, double tolerance, int maxIterations, double[][] work) {
        double[] r = work[0];
        double[] p = work[1];
        double[] v = work[2];
        double[] first = scratch[0];
        double[] ps = scratch[1];
        double[] ss = scratch[2];
        double[] t = scratch[3];
        double target = tolerance * tolerance * dot(b, b);
        int done = 0;
        while (done < Math.min(150, maxIterations)) {
            multiply(x, v);
            for (int c = 0; c < size; c++) {
                r[c] = b[c] - v[c];
            }
            System.arraycopy(r, 0, first, 0, size);
            Arrays.fill(p, 0);
            Arrays.fill(v, 0);
            double rho = 1;
            double alpha = 1;
            double omega = 1;
            double rr = dot(r, r);
            double begin = rr;
            while (true) {
                if (rr <= target) {
                    return done;
                }
                if (done++ >= maxIterations) {
                    break;
                }
                double next = dot(first, r);
                if (Math.abs(next) < 1e-14 * Math.sqrt(begin * rr)) {
                    break;
                }
                double beta = next / rho * alpha / omega;
                rho = next;
                for (int c = 0; c < size; c++) {
                    p[c] = r[c] + beta * (p[c] - omega * v[c]);
                    ps[c] = p[c] / diag[c];
                }
                multiply(ps, v);
                alpha = rho / dot(first, v);
                for (int c = 0; c < size; c++) {
                    r[c] -= alpha * v[c];
                    ss[c] = r[c] / diag[c];
                }
                multiply(ss, t);
                double tt = dot(t, t);
                omega = tt > 0 ? dot(t, r) / tt : 0;
                for (int c = 0; c < size; c++) {
                    x[c] += alpha * ps[c] + omega * ss[c];
                    r[c] -= omega * t[c];
                }
                rr = dot(r, r);
                if (omega == 0) {
                    break;
                }
            }
        }
        return done + solveSor(x, b, tolerance, maxIterations, scratch[4]);
    }
}
