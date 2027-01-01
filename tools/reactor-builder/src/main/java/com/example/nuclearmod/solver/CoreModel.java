package com.example.nuclearmod.solver;

import java.util.Arrays;

public final class CoreModel {
    public static final double MIRROR = 0.0;
    public static final double VACUUM = 0.5;
    public static final double ZERO_FLUX = Double.POSITIVE_INFINITY;

    public enum Side { X_MIN, X_MAX, Y_MIN, Y_MAX, Z_MIN, Z_MAX }

    private static final int OUTSIDE = -1;

    final int nx;
    final int ny;
    final int nz;
    final double h;
    final double hz;
    final Material[] palette;
    final int[] cells;
    final double[] gamma = new double[6];
    double gammaOutside = VACUUM;
    double axialBuckling;

    public CoreModel(int nx, int ny, int nz, double h, Material... palette) {
        this(nx, ny, nz, h, h, palette);
    }

    public CoreModel(int nx, int ny, int nz, double h, double hz, Material... palette) {
        if (nx < 1 || ny < 1 || nz < 1 || !(h > 0 && hz > 0)) {
            throw new IllegalArgumentException(
                    "Bad grid: " + nx + " x " + ny + " x " + nz + " cells of " + h + " x " + hz + " cm");
        }
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        this.h = h;
        this.hz = hz;
        this.palette = palette.clone();
        this.cells = new int[Math.multiplyExact(Math.multiplyExact(nx, ny), nz)];
        Arrays.fill(cells, OUTSIDE);
        Arrays.fill(gamma, VACUUM);
    }

    public static CoreModel fromBlocks(int[][][] blocks, double blockSize, int m, Material... palette) {
        int bz = blocks.length;
        int by = blocks[0].length;
        int bx = blocks[0][0].length;
        CoreModel model = new CoreModel(bx * m, by * m, bz * m, blockSize / m, palette);
        for (int k = 0; k < model.nz; k++) {
            for (int j = 0; j < model.ny; j++) {
                for (int i = 0; i < model.nx; i++) {
                    int material = blocks[k / m][j / m][i / m];
                    if (material >= 0) {
                        model.set(i, j, k, material);
                    }
                }
            }
        }
        return model;
    }

    CoreModel withMaterials(Material... materials) {
        if (materials.length != palette.length) {
            throw new IllegalArgumentException("Expected " + palette.length + " materials");
        }
        return new CoreModel(this, materials);
    }

    private CoreModel(CoreModel other, Material[] materials) {
        nx = other.nx;
        ny = other.ny;
        nz = other.nz;
        h = other.h;
        hz = other.hz;
        palette = materials.clone();
        cells = other.cells;
        System.arraycopy(other.gamma, 0, gamma, 0, gamma.length);
        gammaOutside = other.gammaOutside;
        axialBuckling = other.axialBuckling;
    }

    public void set(int i, int j, int k, int material) {
        if (material < 0 || material >= palette.length) {
            throw new IndexOutOfBoundsException("No material " + material);
        }
        cells[index(i, j, k)] = material;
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

    public CoreModel edge(Side side, double gammaValue) {
        gamma[side.ordinal()] = checkGamma(gammaValue);
        return this;
    }

    public CoreModel allEdges(double gammaValue) {
        Arrays.fill(gamma, checkGamma(gammaValue));
        gammaOutside = gammaValue;
        return this;
    }

    public CoreModel axialBuckling(double bz2) {
        axialBuckling = bz2;
        return this;
    }

    private static double checkGamma(double value) {
        if (!(value >= 0)) {
            throw new IllegalArgumentException("gamma must be zero or more: " + value);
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
        return cells.length;
    }

    public Material material(int i, int j, int k) {
        int c = cells[index(i, j, k)];
        return c == OUTSIDE ? null : palette[c];
    }

    int index(int i, int j, int k) {
        if (i < 0 || j < 0 || k < 0 || i >= nx || j >= ny || k >= nz) {
            throw new IndexOutOfBoundsException("Cell " + i + ", " + j + ", " + k);
        }
        return (k * ny + j) * nx + i;
    }
}
