package com.example.nuclearmod.solver;

public final class GameCore {

    private GameCore() {
    }

    public static Material[] builderMaterials() {
        return IaeaBenchmark.PALETTE.clone();
    }

    public static CoreModel build5x5(double[] enrichmentByLayer,
                                      double controlInsertion,
                                      double boronPpm,
                                      double controlVolumeFraction,
                                      boolean reflector) {
        if (enrichmentByLayer == null || enrichmentByLayer.length != 5) {
            throw new IllegalArgumentException("enrichmentByLayer must have five entries");
        }

        Material[] palette = new Material[7];
        for (int layer = 0; layer < 5; layer++) {
            double enrichment = enrichmentByLayer[layer];
            if (enrichment < 0.0) {
                throw new IllegalArgumentException("Enrichment must not be negative");
            }
            double scale = enrichment / 0.04;
            palette[layer] = Material.withDefaultNu("Fuel layer " + (layer + 1),
                    1.5, 0.4, 0.02, 0.010, 0.010 + 0.070 * scale, 0.0, 0.135 * scale);
        }
        int water = 5;
        int control = 6;
        double waterA2 = 0.010 + 0.0426 * (boronPpm / 1000.0);
        palette[water] = Material.withDefaultNu("Water", 2.0, 0.3, 0.04,
                0.0, waterA2, 0.0, 0.0);
        palette[control] = Material.withDefaultNu("Control cell", 2.0, 0.3, 0.04,
                0.0, waterA2 + controlVolumeFraction * 11.3, 0.0, 0.0);

        String[] layout = {
                "FWWWF",
                "WWCWW",
                "WCFCW",
                "WWCWW",
                "FWWWF"
        };
        int n = 5;
        int nz = 5;
        int insertedLayers = Math.max(0, Math.min(nz,
                (int) Math.round(controlInsertion * nz)));
        int size = reflector ? n + 2 : n;
        CoreModel model = new CoreModel(size, size, nz, 20.0, 20.0, palette);
        if (reflector) {
            model.fill(water);
        }
        int offset = reflector ? 1 : 0;
        for (int k = 0; k < nz; k++) {
            for (int j = 0; j < n; j++) {
                for (int i = 0; i < n; i++) {
                    char c = layout[j].charAt(i);
                    int material;
                    if (c == 'F') {
                        material = k;
                    } else if (c == 'C') {
                        material = k >= nz - insertedLayers ? control : water;
                    } else {
                        material = water;
                    }
                    model.set(i + offset, j + offset, k, material);
                }
            }
        }

        return model;
    }

    public static CoreModel fromPattern(String[] rows, int height, int reflector, int refine) {
        String[][] layers = new String[height][];
        for (int k = 0; k < height; k++) {
            layers[k] = rows;
        }
        return fromPattern(layers, reflector, refine);
    }

    public static CoreModel fromPattern(String[][] layerRows, int reflector, int refine) {
        if (layerRows == null || layerRows.length == 0 || layerRows[0] == null
                || layerRows[0].length == 0) {
            throw new IllegalArgumentException("layerRows must not be empty");
        }
        if (reflector < 0) {
            throw new IllegalArgumentException("reflector must not be negative");
        }
        if (refine < 1) {
            throw new IllegalArgumentException("refine must be at least 1");
        }
        int n = layerRows[0][0].length();
        int height = layerRows.length;
        for (String[] layer : layerRows) {
            if (layer == null || layer.length != n) {
                throw new IllegalArgumentException("All layers must have the same row count");
            }
            for (String row : layer) {
                if (row == null || row.length() != n) {
                    throw new IllegalArgumentException("All rows must have the same length");
                }
            }
        }

        int nx = n + 2 * reflector;
        int ny = n + 2 * reflector;
        int nz = height + 2 * reflector;
        int[][][] blocks = new int[nz][ny][nx];
        for (int k = 0; k < nz; k++) {
            for (int j = 0; j < ny; j++) {
                for (int i = 0; i < nx; i++) {
                    blocks[k][j][i] = 3;
                }
            }
        }
        for (int k = 0; k < height; k++) {
            for (int j = 0; j < n; j++) {
                for (int i = 0; i < n; i++) {
                    blocks[k + reflector][j + reflector][i + reflector] =
                            patternMaterial(layerRows[k][j].charAt(i));
                }
            }
        }
        return CoreModel.fromBlocks(blocks, 20.0, refine, IaeaBenchmark.PALETTE);
    }

    private static int patternMaterial(char c) {
        return switch (c) {
            case 'A' -> 0;
            case 'B' -> 1;
            case 'R' -> 2;
            case 'W' -> 3;
            case 'X' -> 4;
            case '.', 'E' -> -1;
            default -> throw new IllegalArgumentException("Unknown pattern block: " + c);
        };
    }
}
