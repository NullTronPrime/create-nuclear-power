package com.example.nuclearmod.solver;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

final class Mixer {
    private static final int DEPTH = 6;
    private static final double LONGEST = 2;

    private final Deque<double[]> steps = new ArrayDeque<>();
    private final Deque<double[]> results = new ArrayDeque<>();
    private double[] lastStep;
    private double[] lastResult;

    void improve(double[] x, double[] result, double[] next, double[] weight) {
        int n = x.length;
        double[] step = new double[n];
        for (int i = 0; i < n; i++) {
            step[i] = (result[i] - x[i]) * weight[i];
        }
        double[] plain = result.clone();
        System.arraycopy(result, 0, next, 0, n);
        if (lastStep != null) {
            double[] ds = new double[n];
            double[] dr = new double[n];
            for (int i = 0; i < n; i++) {
                ds[i] = step[i] - lastStep[i];
                dr[i] = result[i] - lastResult[i];
            }
            steps.addLast(ds);
            results.addLast(dr);
            if (steps.size() > DEPTH) {
                steps.removeFirst();
                results.removeFirst();
            }
        }
        lastStep = step;
        lastResult = plain;
        int m = steps.size();
        double[][] q = new double[m][];
        double[][] r = new double[m][];
        int used = 0;
        double[] rest = step.clone();
        Iterator<double[]> s = steps.descendingIterator();
        Iterator<double[]> g = results.descendingIterator();
        while (s.hasNext()) {
            double[] a = s.next().clone();
            double[] b = g.next().clone();
            double before = Math.sqrt(GroupMatrix.dot(a, a));
            for (int p = 0; p < used; p++) {
                double f = GroupMatrix.dot(q[p], a);
                for (int i = 0; i < n; i++) {
                    a[i] -= f * q[p][i];
                    b[i] -= f * r[p][i];
                }
            }
            double size = Math.sqrt(GroupMatrix.dot(a, a));
            if (!(size > 1e-3 * before)) {
                continue;
            }
            for (int i = 0; i < n; i++) {
                a[i] /= size;
                b[i] /= size;
            }
            double f = GroupMatrix.dot(a, rest);
            for (int i = 0; i < n; i++) {
                rest[i] -= f * a[i];
                next[i] -= f * b[i];
            }
            q[used] = a;
            r[used++] = b;
        }
        double far = 0;
        for (int i = 0; i < n; i++) {
            double d = (next[i] - x[i]) * weight[i];
            far += d * d;
        }
        double limit = LONGEST * Math.sqrt(GroupMatrix.dot(step, step) / far);
        if (limit < 1) {
            for (int i = 0; i < n; i++) {
                next[i] = x[i] + limit * (next[i] - x[i]);
            }
        }
    }
}
