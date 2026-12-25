package com.example.nuclearmod.solver;

import java.util.ArrayList;
import java.util.List;

final class SourceSubspace {

    private static final int DEPTH = 4;

    private final List<double[]> sources = new ArrayList<>(DEPTH);
    private final List<double[]> residuals = new ArrayList<>(DEPTH);

    SourceSubspace() {
    }

    void improve(double[] x, double[] g, double[] out) {
        int n = x.length;
        double[] f = new double[n];
        for (int i = 0; i < n; i++) {
            f[i] = g[i] - x[i];
        }
        sources.add(x.clone());
        residuals.add(f);
        while (sources.size() > DEPTH) {
            sources.remove(0);
            residuals.remove(0);
        }

        int m = sources.size();
        if (m == 1) {
            System.arraycopy(g, 0, out, 0, n);
            return;
        }

        int k = m - 1;
        double[][] normal = new double[k][k];
        double[] rhs = new double[k];
        double[] last = residuals.get(m - 1);
        for (int a = 0; a < k; a++) {
            double[] da = new double[n];
            double[] fa = residuals.get(a);
            for (int i = 0; i < n; i++) {
                da[i] = fa[i] - last[i];
            }
            for (int b = 0; b < k; b++) {
                double[] db = new double[n];
                double[] fb = residuals.get(b);
                for (int i = 0; i < n; i++) {
                    db[i] = fb[i] - last[i];
                }
                normal[a][b] = GroupMatrix.dot(da, db);
            }
            rhs[a] = -GroupMatrix.dot(da, last);
        }
        double trace = 0.0;
        for (int a = 0; a < k; a++) {
            trace += normal[a][a];
        }
        double regularisation = Math.max(trace, 1.0) * 1.0e-14;
        for (int a = 0; a < k; a++) {
            normal[a][a] += regularisation;
        }

        double[] beta = new double[k];
        if (!solve(normal, rhs, beta)) {
            System.arraycopy(g, 0, out, 0, n);
            return;
        }
        double[] alpha = new double[m];
        double sum = 0.0;
        for (int a = 0; a < k; a++) {
            alpha[a] = beta[a];
            sum += beta[a];
        }
        alpha[m - 1] = 1.0 - sum;

        java.util.Arrays.fill(out, 0.0);
        for (int a = 0; a < m; a++) {
            double c = alpha[a];
            if (!Double.isFinite(c)) {
                System.arraycopy(g, 0, out, 0, n);
                return;
            }
            double[] xa = sources.get(a);
            double[] fa = residuals.get(a);
            for (int i = 0; i < n; i++) {
                out[i] += c * (xa[i] + fa[i]);
            }
        }
    }

    void forget() {
        sources.clear();
        residuals.clear();
    }

    private static boolean solve(double[][] a, double[] b, double[] x) {
        int n = b.length;
        double[][] m = new double[n][n + 1];
        for (int i = 0; i < n; i++) {
            System.arraycopy(a[i], 0, m[i], 0, n);
            m[i][n] = b[i];
        }
        for (int col = 0; col < n; col++) {
            int pivot = col;
            for (int row = col + 1; row < n; row++) {
                if (Math.abs(m[row][col]) > Math.abs(m[pivot][col])) {
                    pivot = row;
                }
            }
            if (!(Math.abs(m[pivot][col]) > 1.0e-30)) {
                return false;
            }
            double[] tmp = m[col];
            m[col] = m[pivot];
            m[pivot] = tmp;
            double d = m[col][col];
            for (int c = col; c <= n; c++) {
                m[col][c] /= d;
            }
            for (int row = 0; row < n; row++) {
                if (row == col) {
                    continue;
                }
                double factor = m[row][col];
                if (factor == 0.0) {
                    continue;
                }
                for (int c = col; c <= n; c++) {
                    m[row][c] -= factor * m[col][c];
                }
            }
        }
        for (int i = 0; i < n; i++) {
            x[i] = m[i][n];
            if (!Double.isFinite(x[i])) {
                return false;
            }
        }
        return true;
    }
}
