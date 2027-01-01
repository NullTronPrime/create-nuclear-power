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
    private NodalMatrix nodal1;
    private NodalMatrix nodal2;

    private Solution(CoreModel model, double k, double[] flux1, double[] flux2, int outerSteps, int innerSteps,
                     double residual, double balanceK) {
        this.model = model;
        this.k = k;
        this.flux1 = flux1;
        this.flux2 = flux2;
        this.outerSteps = outerSteps;
        this.innerSteps = innerSteps;
        this.residual = residual;
        this.balanceK = balanceK;
    }

    static Solution create(CoreModel model, GroupMatrix m1, GroupMatrix m2, double k,
                           double[] padded1, double[] padded2, int outerSteps, int innerSteps) {
        double[] f1 = new double[model.cellCount()];
        double[] f2 = new double[model.cellCount()];
        double[] left1 = new double[m1.size];
        double[] left2 = new double[m2.size];
        m1.multiply(padded1, left1);
        m2.multiply(padded2, left2);
        double error = 0;
        double size = 0;
        double made = 0;
        double lost = 0;
        for (int z = 0; z < model.nz; z++) {
            for (int y = 0; y < model.ny; y++) {
                for (int x = 0; x < model.nx; x++) {
                    Material m = model.material(x, y, z);
                    if (m == null) {
                        continue;
                    }
                    int c = m1.at(x, y, z);
                    int out = model.index(x, y, z);
                    double a = padded1[c];
                    double b = padded2[c];
                    f1[out] = a;
                    f2[out] = b;
                    double fission = m.nsf1() * a + m.nsf2() * b;
                    double slowed = m.s12() * a;
                    double e1 = left1[c] - fission / k;
                    double e2 = left2[c] - slowed;
                    error += e1 * e1 + e2 * e2;
                    size += fission / k * (fission / k) + slowed * slowed;
                    made += fission;
                    lost += (m.sa1() + m.d1() * model.axialBuckling + m1.edgeLoss[c]) * a
                            + (m.sa2() + m.d2() * model.axialBuckling + m2.edgeLoss[c]) * b;
                }
            }
        }
        Solution s = new Solution(model, k, f1, f2, outerSteps, innerSteps, Math.sqrt(error / size), made / lost);
        if (m1 instanceof NodalMatrix n1 && m2 instanceof NodalMatrix n2) {
            s.nodal1 = n1;
            s.nodal2 = n2;
        }
        return s;
    }

    public boolean isNodal() {
        return nodal1 != null;
    }

    NodalMatrix nodal1() {
        return nodal1;
    }

    NodalMatrix nodal2() {
        return nodal2;
    }

    Solution afterSteps(int outer, int inner) {
        Solution s = new Solution(model, k, flux1, flux2, outer, inner, residual, balanceK);
        s.nodal1 = nodal1;
        s.nodal2 = nodal2;
        return s;
    }

    double sourceChange(Solution other, double negligible) {
        double[] here = source();
        double[] there = other.source();
        double worst = 0;
        for (int c = 0; c < here.length; c++) {
            worst = Math.max(worst, Math.abs(here[c] - there[c]) / Math.max(there[c], negligible));
        }
        return worst;
    }

    private double[] source() {
        double[] made = new double[model.cells.length];
        double sum = 0;
        int count = 0;
        for (int c = 0; c < made.length; c++) {
            if (model.cells[c] >= 0 && model.palette[model.cells[c]].isFissile()) {
                Material m = model.palette[model.cells[c]];
                made[c] = m.nsf1() * flux1[c] + m.nsf2() * flux2[c];
                sum += made[c];
                count++;
            }
        }
        for (int c = 0; c < made.length; c++) {
            made[c] *= count / sum;
        }
        return made;
    }

    void copyFluxInto(CoreModel target, double[] padded1, double[] padded2) {
        if (target.nx != model.nx || target.ny != model.ny || target.nz != model.nz) {
            throw new IllegalArgumentException("The starting solution is for a different grid");
        }
        int sy = target.nx + 2;
        int sz = sy * (target.ny + 2);
        for (int z = 0; z < target.nz; z++) {
            for (int y = 0; y < target.ny; y++) {
                for (int x = 0; x < target.nx; x++) {
                    int from = target.index(x, y, z);
                    if (target.material(x, y, z) != null && flux1[from] > 0) {
                        int to = (z + 1) * sz + (y + 1) * sy + x + 1;
                        padded1[to] = flux1[from];
                        padded2[to] = flux2[from];
                    }
                }
            }
        }
    }

    public double k() {
        return k;
    }

    public double reactivity() {
        return (k - 1) / k;
    }

    public double fastFlux(int i, int j, int cellZ) {
        return flux1[model.index(i, j, cellZ)];
    }

    public double slowFlux(int i, int j, int cellZ) {
        return flux2[model.index(i, j, cellZ)];
    }

    public double fissionRate(int i, int j, int cellZ) {
        Material m = model.material(i, j, cellZ);
        return m == null ? 0 : m.sf1() * fastFlux(i, j, cellZ) + m.sf2() * slowFlux(i, j, cellZ);
    }

    public double scaleForPower(double watts) {
        double sum = 0;
        for (int z = 0; z < model.nz; z++) {
            for (int y = 0; y < model.ny; y++) {
                for (int x = 0; x < model.nx; x++) {
                    sum += fissionRate(x, y, z);
                }
            }
        }
        return watts / (ENERGY_PER_FISSION * sum * model.cellVolume());
    }

    public double[] relativePower(RegionMap region, int regions) {
        double[] power = new double[regions];
        long[] cells = new long[regions];
        for (int z = 0; z < model.nz; z++) {
            for (int y = 0; y < model.ny; y++) {
                for (int x = 0; x < model.nx; x++) {
                    Material m = model.material(x, y, z);
                    int r = m != null && m.isFissile() ? region.of(x, y, z) : -1;
                    if (r >= 0) {
                        power[r] += fissionRate(x, y, z);
                        cells[r]++;
                    }
                }
            }
        }
        double sum = 0;
        long count = 0;
        for (int r = 0; r < regions; r++) {
            sum += power[r];
            count += cells[r];
        }
        for (int r = 0; r < regions; r++) {
            power[r] = cells[r] == 0 ? 0 : power[r] / cells[r] / (sum / count);
        }
        return power;
    }

    @FunctionalInterface
    public interface RegionMap {
        int of(int i, int j, int k);
    }

    double[][] totalsByMaterial() {
        double[][] totals = new double[2][model.palette.length];
        double volume = model.cellVolume();
        for (int c = 0; c < model.cells.length; c++) {
            int m = model.cells[c];
            if (m >= 0) {
                Material material = model.palette[m];
                totals[0][m] += (material.sf1() * flux1[c] + material.sf2() * flux2[c]) * volume;
                totals[1][m] += flux2[c] * volume;
            }
        }
        return totals;
    }

    double generationTime() {
        double neutrons = 0;
        double made = 0;
        for (int c = 0; c < model.cells.length; c++) {
            if (model.cells[c] >= 0) {
                Material m = model.palette[model.cells[c]];
                neutrons += flux1[c] / 2.8e7 + flux2[c] / 4.4e5;
                made += m.nsf1() * flux1[c] + m.nsf2() * flux2[c];
            }
        }
        return neutrons / made;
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
}
