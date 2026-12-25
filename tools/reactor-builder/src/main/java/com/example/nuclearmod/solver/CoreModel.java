package com.example.nuclearmod.solver;

import java.util.Arrays;

public final class CoreModel {

    public static final double MIRROR = 0.0;

    public static final double VACUUM = 0.5;

    public static final double ZERO_FLUX = Double.POSITIVE_INFINITY;

    private static final short OUTSIDE = -1;

    final int nx;
    final int ny;
    final int nz;
    final double h;
    final double hz;
    final Material[] palette;
    final short[] cells;
    final double[] gamma;
    double gammaOutside;
    double axialBuckling;

    public CoreModel(int nx, int ny, int nz, double h, Material... palette) {
        this(nx, ny, nz, h, h, palette);
    }

    public CoreModel(int nx, int ny, int nz, double h, double hz, Material... palette) {
        if (nx < 1 || ny < 1 || nz < 1) {
            throw new IllegalArgumentException(
                    "Grid dimensions must be positive: " + nx + "x" + ny + "x" + nz);
        }
        if (!(h > 0.0) || !(hz > 0.0)) {
            throw new IllegalArgumentException("Cell sizes must be positive: " + h + ", " + hz);
        }
        if (palette == null) {
            throw new IllegalArgumentException("palette must not be null");
        }
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        this.h = h;
        this.hz = hz;
        this.palette = palette.clone();
        this.cells = new short[Math.multiplyExact(Math.multiplyExact(nx, ny), nz)];
        Arrays.fill(this.cells, OUTSIDE);
        this.gamma = new double[6];
        Arrays.fill(this.gamma, VACUUM);
        this.gammaOutside = VACUUM;
    }

    public static CoreModel fromBlocks(int[][][] blocks, double blockSize, int refine,
                                       Material... palette) {
        if (blocks == null || blocks.length == 0 || blocks[0] == null || blocks[0].length == 0
                || blocks[0][0] == null || blocks[0][0].length == 0) {
            throw new IllegalArgumentException("blocks must not be empty");
        }
        if (refine < 1) {
            throw new IllegalArgumentException("refine must be at least 1");
        }
        int nz = blocks.length;
        int ny = blocks[0].length;
        int nx = blocks[0][0].length;
        CoreModel model = new CoreModel(nx * refine, ny * refine, nz * refine,
                blockSize / refine, palette);
        for (int k = 0; k < model.nz; k++) {
            for (int j = 0; j < model.ny; j++) {
                for (int i = 0; i < model.nx; i++) {
                    int material = blocks[k / refine][j / refine][i / refine];
                    if (material >= 0) {
                        model.set(i, j, k, material);
                    }
                }
            }
        }
        return model;
    }

    public void set(int i, int j, int k, int material) {
        if (material < 0 || material >= palette.length) {
            throw new IndexOutOfBoundsException(
                    "Material index " + material + " is outside the palette of "
                            + palette.length + " entries");
        }
        cells[index(i, j, k)] = (short) material;
    }

    public void fill(int material) {
        for (int k = 0; k < nz; k++) {
            for (int j = 0; j < ny; j++) {
                for (int i = 0; i < nx; i++) {
                    set(i, j, k, material);
                }
            }
        }
    }

    public CoreModel edge(Side side, double value) {
        gamma[side.ordinal()] = checkGamma(value);
        return this;
    }

    public CoreModel allEdges(double value) {
        double checked = checkGamma(value);
        Arrays.fill(gamma, checked);
        gammaOutside = checked;
        return this;
    }

    public CoreModel axialBuckling(double buckling) {
        if (Double.isNaN(buckling) || buckling < 0.0) {
            throw new IllegalArgumentException("Axial buckling must be non-negative: " + buckling);
        }
        this.axialBuckling = buckling;
        return this;
    }

    private static double checkGamma(double value) {
        if (Double.isNaN(value) || value < 0.0) {
            throw new IllegalArgumentException("Boundary gamma must be non-negative: " + value);
        }
        return value;
    }

    public int nx() {
        return nx;
    }

    public int ny() {
        return ny;
    }

    public int nz() {
        return nz;
    }

    public double cellSize() {
        return h;
    }

    public double cellHeight() {
        return hz;
    }

    public double cellVolume() {
        return h * h * hz;
    }

    public int cellCount() {
        return nx * ny * nz;
    }

    public Material material(int i, int j, int k) {
        if (i < 0 || j < 0 || k < 0 || i >= nx || j >= ny || k >= nz) {
            return null;
        }
        int material = cells[index(i, j, k)];
        if (material < 0) {
            return null;
        }
        return palette[material];
    }

    int index(int i, int j, int k) {
        return i + nx * (j + ny * k);
    }

    public enum Side {
        X_MIN,
        X_MAX,
        Y_MIN,
        Y_MAX,
        Z_MIN,
        Z_MAX
    }
}
