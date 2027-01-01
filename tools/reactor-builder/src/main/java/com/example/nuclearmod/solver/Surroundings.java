package com.example.nuclearmod.solver;

import java.util.HashMap;
import java.util.Map;

final class Surroundings {
    private static final double BLOCK = 20;

    private final int[] here;
    private final int[] there;
    private final double[] sides;

    Surroundings(CoreModel grid) {
        int n = grid.palette.length;
        double[] volume = new double[n];
        for (int block : grid.cells) {
            if (block >= 0) {
                volume[block] += grid.cellVolume();
            }
        }
        Map<Long, Double> shared = new HashMap<>();
        int[] strides = {1, grid.nx, grid.nx * grid.ny};
        double[] areas = {grid.h * grid.hz, grid.h * grid.hz, grid.h * grid.h};
        for (int k = 0; k < grid.nz; k++) {
            for (int j = 0; j < grid.ny; j++) {
                for (int i = 0; i < grid.nx; i++) {
                    int cell = grid.index(i, j, k);
                    boolean[] more = {i + 1 < grid.nx, j + 1 < grid.ny, k + 1 < grid.nz};
                    for (int d = 0; d < 3; d++) {
                        int a = grid.cells[cell];
                        int b = more[d] ? grid.cells[cell + strides[d]] : -1;
                        if (a >= 0 && b >= 0 && a != b) {
                            shared.merge((long) a * n + b, areas[d], Double::sum);
                            shared.merge((long) b * n + a, areas[d], Double::sum);
                        }
                    }
                }
            }
        }
        long[] pairs = shared.keySet().stream().mapToLong(Long::longValue).sorted().toArray();
        here = new int[pairs.length];
        there = new int[pairs.length];
        sides = new double[pairs.length];
        for (int p = 0; p < pairs.length; p++) {
            here[p] = (int) (pairs[p] / n);
            there[p] = (int) (pairs[p] % n);
            sides[p] = shared.get(pairs[p]) * BLOCK / volume[here[p]];
        }
    }

    Material[] correct(Material[] materials) {
        for (int p = 0; p < here.length; p++) {
            BesideFuel effect = materials[there[p]].beside();
            if (effect != null && materials[here[p]].isFissile() && !materials[there[p]].isFissile()) {
                materials[here[p]] = effect.change(materials[here[p]], sides[p]);
            }
        }
        return materials;
    }
}
