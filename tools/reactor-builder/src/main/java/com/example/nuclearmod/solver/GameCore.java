package com.example.nuclearmod.solver;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class GameCore {

    private GameCore() {
    }

    public static Material[] builderMaterials() {
        return LatticeLibrary.acp100().builderPalette();
    }

    public static CoreModel build5x5(double[] enrichmentByLayer,
                                      double controlInsertion,
                                      double boronPpm,
                                      double controlVolumeFraction,
                                      boolean reflector) {
        if (enrichmentByLayer == null || enrichmentByLayer.length != 5) {
            throw new IllegalArgumentException("enrichmentByLayer must have five entries");
        }
        double[][][] enrichmentByBlock = new double[5][5][5];
        for (int k = 0; k < 5; k++) {
            for (int j = 0; j < 5; j++) {
                for (int i = 0; i < 5; i++) {
                    enrichmentByBlock[k][j][i] = enrichmentByLayer[k];
                }
            }
        }
        return build5x5(enrichmentByBlock, controlInsertion, boronPpm,
                controlVolumeFraction, reflector);
    }

    public static CoreModel build5x5(double[][][] enrichmentByBlock,
                                      double controlInsertion,
                                      double boronPpm,
                                      double controlVolumeFraction,
                                      boolean reflector) {
        if (enrichmentByBlock == null || enrichmentByBlock.length != 5) {
            throw new IllegalArgumentException("enrichmentByBlock must be 5x5x5");
        }
        for (int k = 0; k < 5; k++) {
            if (enrichmentByBlock[k] == null || enrichmentByBlock[k].length != 5) {
                throw new IllegalArgumentException("enrichmentByBlock must be 5x5x5");
            }
            for (int j = 0; j < 5; j++) {
                if (enrichmentByBlock[k][j] == null
                        || enrichmentByBlock[k][j].length != 5) {
                    throw new IllegalArgumentException("enrichmentByBlock must be 5x5x5");
                }
            }
        }

        FuelMaterialModel fuelModel = new FuelMaterialModel(LatticeLibrary.acp100(), 0.04);
        String[] layout = {
                "FWWWF",
                "WWCWW",
                "WCFCW",
                "WWCWW",
                "FWWWF"
        };
        Material[][][] fuelMaterials = new Material[5][5][5];
        for (int k = 0; k < 5; k++) {
            for (int j = 0; j < 5; j++) {
                for (int i = 0; i < 5; i++) {
                    if (layout[j].charAt(i) != 'F') {
                        continue;
                    }
                    double enrichment = enrichmentByBlock[k][j][i];
                    if (!Double.isFinite(enrichment) || enrichment < 0.0 || enrichment > 1.0) {
                        throw new IllegalArgumentException(
                                "Fuel enrichment must be between 0 and 1: " + enrichment);
                    }
                    fuelMaterials[k][j][i] = fuelModel.materialFor(enrichment);
                }
            }
        }
        return build5x5FromFuelMaterials(fuelMaterials, controlInsertion, boronPpm,
                controlVolumeFraction, reflector);
    }

    public static CoreModel build5x5FromFuelMaterials(Material[][][] fuelMaterials,
                                                      double controlInsertion,
                                                      double boronPpm,
                                                      double controlVolumeFraction,
                                                      boolean reflector) {
        if (fuelMaterials == null || fuelMaterials.length != 5) {
            throw new IllegalArgumentException("fuelMaterials must be 5x5x5");
        }
        for (int k = 0; k < 5; k++) {
            if (fuelMaterials[k] == null || fuelMaterials[k].length != 5) {
                throw new IllegalArgumentException("fuelMaterials must be 5x5x5");
            }
            for (int j = 0; j < 5; j++) {
                if (fuelMaterials[k][j] == null || fuelMaterials[k][j].length != 5) {
                    throw new IllegalArgumentException("fuelMaterials must be 5x5x5");
                }
            }
        }
        String[] layout = {
                "FWWWF",
                "WWCWW",
                "WCFCW",
                "WWCWW",
                "FWWWF"
        };
        Map<Material, Integer> fuelIndex = new LinkedHashMap<>();
        List<Material> materials = new ArrayList<>();
        for (int k = 0; k < 5; k++) {
            for (int j = 0; j < 5; j++) {
                for (int i = 0; i < 5; i++) {
                    if (layout[j].charAt(i) != 'F') {
                        continue;
                    }
                    Material material = fuelMaterials[k][j][i];
                    if (material == null) {
                        throw new IllegalArgumentException("Missing fuel material at cell "
                                + i + "," + j + "," + k);
                    }
                    if (!fuelIndex.containsKey(material)) {
                        fuelIndex.put(material, materials.size());
                        materials.add(material);
                    }
                }
            }
        }
        int water = materials.size();
        LatticeLibrary library = LatticeLibrary.acp100();
        Material waterBase = library.radialWater();
        double waterA2 = waterBase.sa2() + 0.0426 * (boronPpm / 1000.0);
        materials.add(new Material("Water",
                waterBase.d1(), waterBase.d2(), waterBase.s12(),
                waterBase.sa1(), waterA2,
                0.0, 0.0, 0.0, 0.0, waterBase.discontinuityFactors()));
        int control = materials.size();
        materials.add(new Material("Control cell",
                waterBase.d1(), waterBase.d2(), waterBase.s12(),
                waterBase.sa1() + controlVolumeFraction * LatticeLibrary.AGINCD_FAST_ABSORPTION,
                waterA2 + controlVolumeFraction * LatticeLibrary.AGINCD_THERMAL_ABSORPTION,
                0.0, 0.0, 0.0, 0.0, waterBase.discontinuityFactors()));
        Material[] palette = materials.toArray(new Material[0]);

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
                        material = fuelIndex.get(fuelMaterials[k][j][i]);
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
        return CoreModel.fromBlocks(blocks, 20.0, refine,
                LatticeLibrary.acp100().builderPalette());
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
