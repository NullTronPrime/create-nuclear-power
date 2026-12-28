package com.example.nuclearmod.solver;

final class MatrixExp {

    private MatrixExp() {
    }

    static double[][] expm(double[][] a) {
        int n = a.length;
        double norm = infinityNorm(a);
        int scaling = 0;
        while (norm > 0.5) {
            norm *= 0.5;
            scaling++;
        }
        double scale = Math.scalb(1.0, -scaling);
        double[][] b = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                b[i][j] = a[i][j] * scale;
            }
        }
        double[][] result = identity(n);
        double[][] term = identity(n);
        for (int k = 1; k <= 40; k++) {
            term = multiply(term, b);
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    term[i][j] /= k;
                }
            }
            addTo(result, term);
            double termNorm = infinityNorm(term);
            if (termNorm < 1.0e-18) {
                break;
            }
        }
        for (int i = 0; i < scaling; i++) {
            result = multiply(result, result);
        }
        return result;
    }

    private static double[][] identity(int n) {
        double[][] result = new double[n][n];
        for (int i = 0; i < n; i++) {
            result[i][i] = 1.0;
        }
        return result;
    }

    private static double infinityNorm(double[][] a) {
        double max = 0.0;
        for (double[] row : a) {
            double sum = 0.0;
            for (double value : row) {
                sum += Math.abs(value);
            }
            max = Math.max(max, sum);
        }
        return max;
    }

    private static void addTo(double[][] target, double[][] add) {
        for (int i = 0; i < target.length; i++) {
            for (int j = 0; j < target.length; j++) {
                target[i][j] += add[i][j];
            }
        }
    }

    static double[][] multiply(double[][] a, double[][] b) {
        int n = a.length;
        double[][] result = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int k = 0; k < n; k++) {
                double aik = a[i][k];
                if (aik == 0.0) {
                    continue;
                }
                for (int j = 0; j < n; j++) {
                    result[i][j] += aik * b[k][j];
                }
            }
        }
        return result;
    }

    static double[] multiply(double[][] a, double[] x) {
        int n = a.length;
        double[] result = new double[n];
        for (int i = 0; i < n; i++) {
            double sum = 0.0;
            for (int j = 0; j < n; j++) {
                sum += a[i][j] * x[j];
            }
            result[i] = sum;
        }
        return result;
    }
}
