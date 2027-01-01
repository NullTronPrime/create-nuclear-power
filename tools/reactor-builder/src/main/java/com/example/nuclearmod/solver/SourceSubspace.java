package com.example.nuclearmod.solver;

import java.util.ArrayList;
import java.util.List;

final class SourceSubspace {
    private static final int DEPTH = 6;
    private static final double DEPENDENT = 1e-9;

    private List<double[]> sources = new ArrayList<>();
    private List<double[]> results = new ArrayList<>();

    void improve(double[] source, double[] result, double[] next) {
        List<double[]> oldSources = sources;
        List<double[]> oldResults = results;
        sources = new ArrayList<>(DEPTH);
        results = new ArrayList<>(DEPTH);
        add(source.clone(), result.clone());
        for (int s = 0; s < oldSources.size() && sources.size() < DEPTH; s++) {
            add(oldSources.get(s), oldResults.get(s));
        }

        int m = sources.size();
        double[][] h = new double[m][m];
        for (int r = 0; r < m; r++) {
            for (int c = 0; c < m; c++) {
                h[r][c] = GroupMatrix.dot(sources.get(r), results.get(c));
            }
        }
        double[] weights = dominantVector(h);
        double sum = 0;
        for (int c = 0; c < next.length; c++) {
            next[c] = 0;
        }
        for (int s = 0; s < m; s++) {
            addScaled(next, weights[s], results.get(s));
        }
        for (double v : next) {
            sum += v;
        }
        double scale = next.length / sum;
        if (!Double.isFinite(scale)) {
            forget();
            double total = 0;
            for (double v : result) {
                total += v;
            }
            for (int c = 0; c < next.length; c++) {
                next[c] = result[c] * next.length / total;
            }
            return;
        }
        for (int c = 0; c < next.length; c++) {
            next[c] *= scale;
        }
    }

    void forget() {
        sources.clear();
        results.clear();
    }

    private void add(double[] source, double[] result) {
        double before = Math.sqrt(GroupMatrix.dot(source, source));
        for (int pass = 0; pass < 2; pass++) {
            for (int s = 0; s < sources.size(); s++) {
                double overlap = GroupMatrix.dot(sources.get(s), source);
                addScaled(source, -overlap, sources.get(s));
                addScaled(result, -overlap, results.get(s));
            }
        }
        double after = Math.sqrt(GroupMatrix.dot(source, source));
        if (!(after > DEPENDENT * before)) {
            return;
        }
        for (int c = 0; c < source.length; c++) {
            source[c] /= after;
            result[c] /= after;
        }
        sources.add(source);
        results.add(result);
    }

    private static void addScaled(double[] target, double factor, double[] values) {
        for (int c = 0; c < target.length; c++) {
            target[c] += factor * values[c];
        }
    }

    private static double[] dominantVector(double[][] h) {
        int m = h.length;
        double[][] p = h;
        for (int round = 0; round < 40; round++) {
            double[][] square = new double[m][m];
            double largest = 0;
            for (int r = 0; r < m; r++) {
                for (int c = 0; c < m; c++) {
                    for (int i = 0; i < m; i++) {
                        square[r][c] += p[r][i] * p[i][c];
                    }
                    largest = Math.max(largest, Math.abs(square[r][c]));
                }
            }
            for (double[] row : square) {
                for (int c = 0; c < m; c++) {
                    row[c] /= largest;
                }
            }
            p = square;
        }
        int best = 0;
        double bestSize = 0;
        for (int c = 0; c < m; c++) {
            double size = 0;
            for (double[] row : p) {
                size += row[c] * row[c];
            }
            if (size > bestSize) {
                bestSize = size;
                best = c;
            }
        }
        double[] vector = new double[m];
        for (int r = 0; r < m; r++) {
            vector[r] = p[r][best];
        }
        return vector;
    }
}
