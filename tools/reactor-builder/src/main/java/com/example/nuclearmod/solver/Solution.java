package com.example.nuclearmod.solver;

public final class Solution {

    public static final double ENERGY_PER_FISSION = 3.204e-11;

    private final CoreModel model;
    private final double k;
    private final double[] flux1;
    private final double[] flux2;
    private final int outerSteps;
    private final int innerSteps;
    private final double residual;
    private final double balanceK;

    private Solution(CoreModel model, double k, double[] flux1, double[] flux2,
                     int outerSteps, int innerSteps, double residual, double balanceK) {
        this.model = model;
        this.k = k;
        this.flux1 = flux1;
        this.flux2 = flux2;
        this.outerSteps = outerSteps;
        this.innerSteps = innerSteps;
        this.residual = residual;
        this.balanceK = balanceK;
    }

    static Solution create(CoreModel model, GroupMatrix fastGroup, GroupMatrix slowGroup,
                           double k, double[] paddedFast, double[] paddedSlow,
                           int outerSteps, int innerSteps) {
        int n = model.cellCount();
        double[] fast = new double[n];
        double[] slow = new double[n];
        for (int z = 0; z < model.nz; z++) {
            for (int y = 0; y < model.ny; y++) {
                for (int x = 0; x < model.nx; x++) {
                    int p = model.index(x, y, z);
                    int q = fastGroup.at(x, y, z);
                    fast[p] = paddedFast[q];
                    slow[p] = paddedSlow[q];
                }
            }
        }

        double[] ax1 = new double[fastGroup.size];
        double[] ax2 = new double[slowGroup.size];
        fastGroup.multiply(paddedFast, ax1);
        slowGroup.multiply(paddedSlow, ax2);
        double production = 0.0;
        double loss = 0.0;
        double residualNumerator = 0.0;
        double residualDenominator = 0.0;
        for (int z = 0; z < model.nz; z++) {
            for (int y = 0; y < model.ny; y++) {
                for (int x = 0; x < model.nx; x++) {
                    Material material = model.material(x, y, z);
                    if (material == null) {
                        continue;
                    }
                    int q = fastGroup.at(x, y, z);
                    double f1 = material.nsf1() * paddedFast[q];
                    double f2 = material.nsf2() * paddedSlow[q];
                    production += f1 + f2;
                    loss += ax1[q] + ax2[q] - material.s12() * paddedFast[q];
                    double source = (f1 + f2) / Math.max(k, 1.0e-300);
                    double r = ax1[q] - source;
                    residualNumerator += r * r;
                    residualDenominator += source * source;
                }
            }
        }
        double residual = Math.sqrt(residualNumerator / Math.max(residualDenominator, 1.0e-300));
        double balanceK = loss > 0.0 ? production / loss : k;
        return new Solution(model, k, fast, slow, outerSteps, innerSteps, residual, balanceK);
    }

    void copyFluxInto(CoreModel target, double[] paddedFast, double[] paddedSlow) {
        java.util.Arrays.fill(paddedFast, 0.0);
        java.util.Arrays.fill(paddedSlow, 0.0);
        for (int z = 0; z < target.nz; z++) {
            for (int y = 0; y < target.ny; y++) {
                for (int x = 0; x < target.nx; x++) {
                    int src = model.index(x, y, z);
                    int dst = (x + 1) + (target.nx + 2) * ((y + 1) + (target.ny + 2) * (z + 1));
                    paddedFast[dst] = flux1[src];
                    paddedSlow[dst] = flux2[src];
                }
            }
        }
    }

    public double k() {
        return k;
    }

    public CoreModel model() {
        return model;
    }

    public double reactivity() {
        return (k - 1.0) / k;
    }

    public double fastFlux(int i, int j, int k) {
        return flux1[model.index(i, j, k)];
    }

    public double slowFlux(int i, int j, int k) {
        return flux2[model.index(i, j, k)];
    }

    public double fissionRate(int i, int j, int k) {
        Material material = model.material(i, j, k);
        if (material == null) {
            return 0.0;
        }
        int p = model.index(i, j, k);
        return material.sf1() * flux1[p] + material.sf2() * flux2[p];
    }

    public double scaleForPower(double powerWatts) {
        double sum = 0.0;
        for (int z = 0; z < model.nz; z++) {
            for (int y = 0; y < model.ny; y++) {
                for (int x = 0; x < model.nx; x++) {
                    sum += fissionRate(x, y, z);
                }
            }
        }
        return powerWatts / (ENERGY_PER_FISSION * sum * model.cellVolume());
    }

    public double[] relativePower(RegionMap map, int regions) {
        double[] sums = new double[regions];
        long[] counts = new long[regions];
        for (int z = 0; z < model.nz; z++) {
            for (int y = 0; y < model.ny; y++) {
                for (int x = 0; x < model.nx; x++) {
                    Material material = model.material(x, y, z);
                    if (material == null || !material.isFissile()) {
                        continue;
                    }
                    int region = map.of(x, y, z);
                    if (region < 0) {
                        continue;
                    }
                    if (region >= regions) {
                        throw new IllegalArgumentException(
                                "Region map returned " + region + " outside 0.." + (regions - 1));
                    }
                    sums[region] += fissionRate(x, y, z);
                    counts[region]++;
                }
            }
        }
        double total = 0.0;
        long totalCount = 0;
        for (int r = 0; r < regions; r++) {
            total += sums[r];
            totalCount += counts[r];
        }
        double average = totalCount == 0 ? 0.0 : total / totalCount;
        double[] result = new double[regions];
        for (int r = 0; r < regions; r++) {
            if (counts[r] != 0 && average != 0.0) {
                result[r] = (sums[r] / counts[r]) / average;
            }
        }
        return result;
    }

    public int outerSteps() {
        return outerSteps;
    }

    public int innerSteps() {
        return innerSteps;
    }

    public double residual() {
        return residual;
    }

    public double balanceK() {
        return balanceK;
    }

    public interface RegionMap {
        int of(int i, int j, int k);
    }
}
