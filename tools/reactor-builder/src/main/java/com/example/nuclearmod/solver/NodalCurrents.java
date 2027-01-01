package com.example.nuclearmod.solver;

final class NodalCurrents {
    private static final double MOST_CURVED = -6;

    private static final class Node {
        boolean usable;
        final double[] toShapes = new double[4];
        final double[] fromLeakage = new double[4];
        final double[] toCurrent = new double[4];
        final double[] face = new double[4];
        final double[] kappa = new double[2];
        final double[] ch = new double[2];
        final double[] sh = new double[2];
        final double[] t = new double[2];
        final double[] e1 = new double[2];
        final double[] e2 = new double[2];
        final double[] e3 = new double[2];
        final double[] e4 = new double[2];
        double d1;
        double d2;
        boolean fuel;
        double jump1 = 1;
        double jump2 = 1;
    }

    private final CoreModel model;
    private final NodalMatrix m1;
    private final NodalMatrix m2;
    private final double[][] sides1;
    private final double[][] sides2;
    private final double[][] free = new double[4][];

    NodalCurrents(CoreModel model, NodalMatrix m1, NodalMatrix m2) {
        this.model = model;
        this.m1 = m1;
        this.m2 = m2;
        sides1 = new double[3][m1.size];
        sides2 = new double[3][m1.size];
        for (int n = 0; n < 4; n++) {
            free[n] = new double[m1.size];
        }
    }

    void update(double[] flux1, double[] flux2, double k) {
        for (int d = 0; d < 3; d++) {
            m1.leakage(d, flux1, sides1[d]);
            m2.leakage(d, flux2, sides2[d]);
        }
        Node[] flat = nodes(model.h, k);
        Node[] tall = model.hz == model.h ? flat : nodes(model.hz, k);
        for (int d = 0; d < 3; d++) {
            sweep(d, d < 2 ? flat : tall, d < 2 ? model.h : model.hz, flux1, flux2);
        }
    }

    private Node[] nodes(double h, double k) {
        Node[] nodes = new Node[model.palette.length];
        for (int p = 0; p < nodes.length; p++) {
            nodes[p] = model.palette[p] == null ? null : node(model.palette[p], h, k);
        }
        return nodes;
    }

    private Node node(Material m, double h, double k) {
        Node n = new Node();
        n.d1 = m.d1();
        n.d2 = m.d2();
        n.fuel = m.isFissile();
        if (m.beside() != null) {
            n.jump1 = m.beside().jump1();
            n.jump2 = m.beside().jump2();
        }
        double a11 = (m.sa1() + m.s12() - m.nsf1() / k) / m.d1() + model.axialBuckling;
        double a12 = -m.nsf2() / (k * m.d1());
        double a21 = -m.s12() / m.d2();
        double a22 = m.sa2() / m.d2() + model.axialBuckling;
        double half = (a11 - a22) / 2;
        double least = 1e-7 * (Math.abs(a11) + Math.abs(a22) + 1e-6);
        if (half * half + a12 * a21 < least * least) {
            a11 += 2 * least;
            half += least;
        }
        double root = Math.sqrt(half * half + a12 * a21);
        double middle = (a11 + a22) / 2;
        double[] mu = {middle + root, middle - root};
        double[] r = new double[4];
        for (int s = 0; s < 2; s++) {
            double x = mu[s] - a22;
            double y = a21;
            if (Math.abs(a12) + Math.abs(mu[s] - a11) > Math.abs(x) + Math.abs(y)) {
                x = a12;
                y = mu[s] - a11;
            }
            double size = Math.hypot(x, y);
            r[s] = x / size;
            r[2 + s] = y / size;
        }
        double det = r[0] * r[3] - r[1] * r[2];
        n.toShapes[0] = r[3] / det;
        n.toShapes[1] = -r[1] / det;
        n.toShapes[2] = -r[2] / det;
        n.toShapes[3] = r[0] / det;
        n.usable = true;
        for (int s = 0; s < 2; s++) {
            double kappa = mu[s] * h * h / 4;
            n.usable &= kappa > MOST_CURVED && kappa < 1e5;
            n.kappa[s] = kappa;
            functions(n, s, kappa);
            n.fromLeakage[2 * s] = -h * h / 4 * n.toShapes[2 * s] / m.d1();
            n.fromLeakage[2 * s + 1] = -h * h / 4 * n.toShapes[2 * s + 1] / m.d2();
            n.toCurrent[s] = -2 / h * m.d1() * r[s];
            n.toCurrent[2 + s] = -2 / h * m.d2() * r[2 + s];
        }
        for (int g = 0; g < 2; g++) {
            for (int o = 0; o < 2; o++) {
                n.face[2 * g + o] = -(n.toCurrent[2 * g] * n.t[0] * n.toShapes[o]
                        + n.toCurrent[2 * g + 1] * n.t[1] * n.toShapes[2 + o]);
            }
        }
        return n;
    }

    private static void functions(Node n, int s, double kappa) {
        if (Math.abs(kappa) < 1) {
            double e4 = 0;
            double e3 = 0;
            for (int i = 8; i >= 0; i--) {
                e3 = 1 / factorial(2 * i + 4) + kappa * e3;
                e4 = 1 / factorial(2 * i + 5) + kappa * e4;
            }
            n.e3[s] = e3;
            n.e4[s] = e4;
            n.e1[s] = 0.5 + kappa * e3;
            n.e2[s] = 1 / 6.0 + kappa * e4;
            n.ch[s] = 1 + kappa * n.e1[s];
            n.sh[s] = 1 + kappa * n.e2[s];
        } else {
            double q = Math.sqrt(Math.abs(kappa));
            n.ch[s] = kappa > 0 ? Math.cosh(q) : Math.cos(q);
            n.sh[s] = (kappa > 0 ? Math.sinh(q) : Math.sin(q)) / q;
            n.e1[s] = (n.ch[s] - 1) / kappa;
            n.e2[s] = (n.sh[s] - 1) / kappa;
            n.e3[s] = (n.e1[s] - 0.5) / kappa;
            n.e4[s] = (n.e2[s] - 1 / 6.0) / kappa;
        }
        n.t[s] = n.ch[s] / n.sh[s];
    }

    private static double factorial(int n) {
        double f = 1;
        for (int i = 2; i <= n; i++) {
            f *= i;
        }
        return f;
    }

    private void sweep(int d, Node[] nodes, double h, double[] flux1, double[] flux2) {
        int step = d == 0 ? 1 : d == 1 ? m1.sy : m1.sz;
        int a = d == 0 ? 1 : 0;
        int b = d == 2 ? 1 : 2;
        int cell = 0;
        for (int k = 0; k < model.nz; k++) {
            for (int j = 0; j < model.ny; j++) {
                for (int i = 0; i < model.nx; i++, cell++) {
                    int p = model.cells[cell];
                    if (p < 0 || !nodes[p].usable) {
                        continue;
                    }
                    int c = m1.at(i, j, k);
                    boolean low = m1.hasNeighbour(2 * d, c);
                    boolean high = m1.hasNeighbour(2 * d + 1, c);
                    double here1 = sides1[a][c] + sides1[b][c];
                    double here2 = sides2[a][c] + sides2[b][c];
                    freeCurrents(nodes[p], c, flux1[c], flux2[c],
                            low ? sides1[a][c - step] + sides1[b][c - step] : here1, here1,
                            high ? sides1[a][c + step] + sides1[b][c + step] : here1,
                            low ? sides2[a][c - step] + sides2[b][c - step] : here2, here2,
                            high ? sides2[a][c + step] + sides2[b][c + step] : here2);
                }
            }
        }
        cell = 0;
        for (int k = 0; k < model.nz; k++) {
            for (int j = 0; j < model.ny; j++) {
                for (int i = 0; i < model.nx; i++, cell++) {
                    int p = model.cells[cell];
                    if (p < 0 || !nodes[p].usable) {
                        continue;
                    }
                    int c = m1.at(i, j, k);
                    double[] f = nodes[p].face;
                    if (m1.hasNeighbour(2 * d + 1, c)) {
                        int stride = d == 0 ? 1 : d == 1 ? model.nx : model.nx * model.ny;
                        Node other = nodes[model.cells[cell + stride]];
                        if (other.usable) {
                            double[] g = other.face;
                            int o = c + step;
                            double r1 = free[2][c] - free[0][o];
                            double r2 = free[3][c] - free[1][o];
                            boolean meets = nodes[p].fuel != other.fuel;
                            double a1 = meets ? 1 / nodes[p].jump1 : 1;
                            double a2 = meets ? 1 / nodes[p].jump2 : 1;
                            double b1 = meets ? 1 / other.jump1 : 1;
                            double b2 = meets ? 1 / other.jump2 : 1;
                            double m11 = f[0] * a1 + g[0] * b1;
                            double m12 = f[1] * a2 + g[1] * b2;
                            double m21 = f[2] * a1 + g[2] * b1;
                            double m22 = f[3] * a2 + g[3] * b2;
                            double det = m11 * m22 - m12 * m21;
                            double s1 = (r1 * m22 - r2 * m12) / det;
                            double s2 = (r2 * m11 - r1 * m21) / det;
                            m1.setFace(d, c, (free[2][c] - f[0] * a1 * s1 - f[1] * a2 * s2) / h, flux1[c], flux1[o]);
                            m2.setFace(d, c, (free[3][c] - f[2] * a1 * s1 - f[3] * a2 * s2) / h, flux2[c], flux2[o]);
                        }
                    } else {
                        edge(d, 1, c, NodalMatrix.gamma(model, 2 * d + 1, i, j, k), f, free[2][c], free[3][c], h,
                                flux1, flux2);
                    }
                    if (!m1.hasNeighbour(2 * d, c)) {
                        edge(d, 0, c, NodalMatrix.gamma(model, 2 * d, i, j, k), f, -free[0][c], -free[1][c], h,
                                flux1, flux2);
                    }
                }
            }
        }
    }

    private void edge(int d, int end, int c, double gamma, double[] f, double out1, double out2, double h,
                      double[] flux1, double[] flux2) {
        double j1 = out1;
        double j2 = out2;
        if (gamma == 0) {
            j1 = 0;
            j2 = 0;
        } else if (!Double.isInfinite(gamma)) {
            double m11 = gamma + f[0];
            double m22 = gamma + f[3];
            double det = m11 * m22 - f[1] * f[2];
            j1 = gamma * (out1 * m22 - out2 * f[1]) / det;
            j2 = gamma * (out2 * m11 - out1 * f[2]) / det;
        }
        m1.setEdge(2 * d + end, c, j1 / h, flux1[c]);
        m2.setEdge(2 * d + end, c, j2 / h, flux2[c]);
    }

    private void freeCurrents(Node n, int c, double flux1, double flux2, double low1, double here1, double high1,
                              double low2, double here2, double high2) {
        double lin1 = (high1 - low1) / 4;
        double lin2 = (high2 - low2) / 4;
        double par1 = (high1 + low1 - 2 * here1) / 8;
        double par2 = (high2 + low2 - 2 * here2) / 8;
        double con1 = here1 - par1 / 3;
        double con2 = here2 - par2 / 3;
        double lowOne = 0;
        double lowTwo = 0;
        double highOne = 0;
        double highTwo = 0;
        for (int s = 0; s < 2; s++) {
            double average = n.toShapes[2 * s] * flux1 + n.toShapes[2 * s + 1] * flux2;
            double l1 = n.fromLeakage[2 * s];
            double l2 = n.fromLeakage[2 * s + 1];
            double constant = l1 * con1 + l2 * con2;
            double linear = l1 * lin1 + l2 * lin2;
            double parabola = l1 * par1 + l2 * par2;
            double size = (average + constant * n.e2[s] + 2 * parabola * n.e4[s]) / n.sh[s];
            double even = size * n.ch[s] - constant * n.e1[s] - 2 * parabola * n.e3[s];
            double evenSlope = size * n.kappa[s] * n.sh[s] - constant * n.sh[s] - 2 * parabola * n.e2[s];
            double odd = linear * (n.t[s] * n.e2[s] - n.e1[s]);
            double high = evenSlope - n.t[s] * even + odd;
            double low = -evenSlope + n.t[s] * even + odd;
            highOne += n.toCurrent[s] * high;
            highTwo += n.toCurrent[2 + s] * high;
            lowOne += n.toCurrent[s] * low;
            lowTwo += n.toCurrent[2 + s] * low;
        }
        free[0][c] = lowOne;
        free[1][c] = lowTwo;
        free[2][c] = highOne;
        free[3][c] = highTwo;
    }
}
