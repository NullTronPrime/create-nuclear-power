package com.example.nuclearmod.solver;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public final class Reactor {
    public static final double BLOCK = 0.2;
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private final CoreModel grid;
    private final CrossSections[] data;
    private final Block[] solved;
    private final int[] place;
    private final int[] below;
    private final boolean[] flows;
    private final int[] above;
    private final int[] stack;
    private final int fuelBlocks;
    private final OperatingCore core;
    private final double[] uranium;

    public Reactor(Block[][][] blocks, int cells, Block around) {
        Block[][][] real = withoutInnerReflectors(blocks);
        int rim = around == null ? 0 : 1;
        int nz = real.length;
        int ny = real[0].length;
        int nx = real[0][0].length;
        int[][][] number = new int[nz + 2 * rim][ny + 2 * rim][nx + 2 * rim];
        int[][] lastFlowing = new int[ny + 2 * rim][nx + 2 * rim];
        List<Block> kinds = new ArrayList<>();
        List<Integer> places = new ArrayList<>();
        List<Integer> under = new ArrayList<>();
        for (int z = 0; z < number.length; z++) {
            for (int y = 0; y < number[0].length; y++) {
                for (int x = 0; x < number[0][0].length; x++) {
                    boolean inside = inside(real, z - rim, y - rim, x - rim);
                    Block block = inside ? real[z - rim][y - rim][x - rim] : around;
                    number[z][y][x] = -1;
                    if (block == null) {
                        continue;
                    }
                    int id = kinds.size();
                    number[z][y][x] = id;
                    kinds.add(block);
                    places.add(inside ? ((z - rim) * ny + y - rim) * nx + x - rim : -1);
                    under.add(lastFlowing[y][x] - 1);
                    if (block.kind().flows) {
                        lastFlowing[y][x] = id + 1;
                    }
                }
            }
        }
        int n = kinds.size();
        solved = kinds.toArray(Block[]::new);
        place = places.stream().mapToInt(Integer::intValue).toArray();
        below = under.stream().mapToInt(Integer::intValue).toArray();
        fuelBlocks = (int) kinds.stream().filter(Block::isFuel).count();
        if (fuelBlocks == 0) {
            throw new IllegalArgumentException("There is no fuel");
        }
        Map<Block, CrossSections> tables = new HashMap<>();
        data = new CrossSections[n];
        flows = new boolean[n];
        uranium = new double[n];
        double[] share = new double[n];
        for (int b = 0; b < n; b++) {
            data[b] = tables.computeIfAbsent(solved[b], Block::data);
            flows[b] = solved[b].kind().flows;
            uranium[b] = solved[b].isFuel() ? BLOCK * BLOCK * BLOCK * FuelPin.BLOCK.uraniumDensity() : 0;
            share[b] = 1;
        }
        above = new int[n];
        stack = new int[n];
        findRods(number);
        grid = CoreModel.fromBlocks(number, BLOCK * 100, cells, new Material[n]);
        core = new OperatingCore(grid, data, below, share, flows, BLOCK, WaterTable.pwr(), FuelPin.BLOCK);
        core.setRods(rods(1));
    }

    private static boolean inside(Block[][][] blocks, int z, int y, int x) {
        return z >= 0 && y >= 0 && x >= 0 && z < blocks.length && y < blocks[0].length && x < blocks[0][0].length;
    }

    public static boolean isEnclosed(Block[][][] blocks) {
        boolean[][][] outside = reached(blocks, block -> block == null || block.kind() != Block.Kind.CASING);
        boolean something = false;
        for (int z = 0; z < blocks.length; z++) {
            for (int y = 0; y < blocks[0].length; y++) {
                for (int x = 0; x < blocks[0][0].length; x++) {
                    Block block = blocks[z][y][x];
                    if (block != null && block.kind() != Block.Kind.CASING) {
                        something = true;
                        if (outside[z + 1][y + 1][x + 1]) {
                            return false;
                        }
                    }
                }
            }
        }
        return something;
    }

    public static Block[][][] withoutInnerReflectors(Block[][][] blocks) {
        int nz = blocks.length;
        int ny = blocks[0].length;
        int nx = blocks[0][0].length;
        boolean[][][] outside = reached(blocks, block -> block == null || block.kind() == Block.Kind.CASING);
        Block[][][] result = new Block[nz][ny][nx];
        for (int z = 0; z < nz; z++) {
            for (int y = 0; y < ny; y++) {
                for (int x = 0; x < nx; x++) {
                    Block block = blocks[z][y][x];
                    if (block != null && block.kind() == Block.Kind.REFLECTOR) {
                        boolean edge = false;
                        for (int[] side : SIDES) {
                            edge |= outside[z + 1 + side[0]][y + 1 + side[1]][x + 1 + side[2]];
                        }
                        block = edge ? block : Block.WATER;
                    }
                    result[z][y][x] = block;
                }
            }
        }
        return result;
    }

    private static boolean[][][] reached(Block[][][] blocks, Predicate<Block> passes) {
        int nz = blocks.length;
        int ny = blocks[0].length;
        int nx = blocks[0][0].length;
        boolean[][][] outside = new boolean[nz + 2][ny + 2][nx + 2];
        Deque<int[]> open = new ArrayDeque<>();
        outside[0][0][0] = true;
        open.add(new int[] {0, 0, 0});
        while (!open.isEmpty()) {
            int[] at = open.remove();
            for (int[] side : SIDES) {
                int z = at[0] + side[0];
                int y = at[1] + side[1];
                int x = at[2] + side[2];
                if (z < 0 || y < 0 || x < 0 || z > nz + 1 || y > ny + 1 || x > nx + 1 || outside[z][y][x]) {
                    continue;
                }
                if (!inside(blocks, z - 1, y - 1, x - 1) || passes.test(blocks[z - 1][y - 1][x - 1])) {
                    outside[z][y][x] = true;
                    open.add(new int[] {z, y, x});
                }
            }
        }
        return outside;
    }

    private void findRods(int[][][] number) {
        for (int y = 0; y < number[0].length; y++) {
            for (int x = 0; x < number[0][0].length; x++) {
                int length = 0;
                for (int z = number.length - 1; z >= -1; z--) {
                    int b = z < 0 ? -1 : number[z][y][x];
                    if (b >= 0 && solved[b].kind() == Block.Kind.CONTROL_ROD) {
                        above[b] = length++;
                        continue;
                    }
                    for (int up = 1; up <= length; up++) {
                        stack[number[z + up][y][x]] = length;
                    }
                    length = 0;
                }
            }
        }
    }

    public double[] rods(double depth) {
        double[] rods = new double[solved.length];
        for (int b = 0; b < rods.length; b++) {
            rods[b] = stack[b] == 0 ? 0 : Math.clamp(depth * stack[b] - above[b], 0.0, 1.0);
        }
        return rods;
    }

    public double rodLength() {
        return Math.max(1, java.util.Arrays.stream(stack).max().orElse(1)) * BLOCK * 100;
    }

    public CoreModel uniform(double temperature, double boron) {
        WaterTable water = WaterTable.pwr();
        double density = water.at(water.enthalpy(temperature)).density() / 1000;
        CrossSections.Condition c = new CrossSections.Condition(temperature, temperature, density, boron, 0, 1);
        return grid.withMaterials(new Surroundings(grid).correct(
                java.util.Arrays.stream(data).map(d -> d.at(c)).toArray(Material[]::new)));
    }

    public OperatingCore core() {
        return core;
    }

    public CoreLife life() {
        return new CoreLife(core, uranium);
    }

    public int fuelBlocks() {
        return fuelBlocks;
    }

    public Block block(int b) {
        return solved[b];
    }

    public int place(int b) {
        return place[b];
    }

    public int below(int b) {
        return below[b];
    }

    public boolean flows(int b) {
        return flows[b];
    }
}
