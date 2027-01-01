package com.example.nuclearmod.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class SolidBlocksTest {
    private static final double PITCH = 14.7;
    private static final Material[] VVER = {
            material(1.3466, 0.37169, 2.5255e-2, 6.4277e-2, 1.6893e-2, 4.4488e-3, 7.3753e-2),
            material(1.3377, 0.36918, 2.4709e-2, 7.9361e-2, 1.5912e-2, 5.5337e-3, 1.0581e-1),
            material(1.3322, 0.36502, 2.4350e-2, 1.0010e-1, 1.4888e-2, 7.0391e-3, 1.4964e-1),
            SolidBlocks.ABSORBER,
            material(1.4485, 0.25176, 3.3184e-2, 3.2839e-2, 3.2262e-2, 0, 0),
            material(1.3413, 0.24871, 2.9301e-2, 6.4655e-2, 2.7148e-2, 0, 0)};
    private static final int[][] MAP = {{4, 1, 2, 2, 1, 1, 4, 2, 3, 2, 5}, {2, 1, 2, 2, 2, 1, 1, 3, 3, 5},
            {2, 1, 1, 2, 2, 3, 3, 5}, {2, 1, 1, 1, 3, 5}, {2, 2, 3, 3, 5}, {2, 3, 5}, {5}};

    private static Material material(double d1, double d2, double removal, double a2, double s12, double n1, double n2) {
        return Material.withDefaultNu("", d1, d2, s12, removal - s12, a2, n1, n2);
    }

    private static int hexagon(double x, double y) {
        double r = y / (PITCH * Math.sqrt(3) / 2);
        double q = x / PITCH - r / 2;
        double s = -q - r;
        long a = Math.round(q);
        long b = Math.round(r);
        long c = Math.round(s);
        double ea = Math.abs(a - q);
        double eb = Math.abs(b - r);
        double ec = Math.abs(c - s);
        if (ea > eb && ea > ec) {
            a = -b - c;
        } else if (eb > ec) {
            b = -a - c;
        } else {
            c = -a - b;
        }
        long[] sorted = {Math.abs(a), Math.abs(b), Math.abs(c)};
        Arrays.sort(sorted);
        int row = (int) sorted[0];
        int place = (int) (sorted[1] - sorted[0]);
        return row < MAP.length && place < MAP[row].length ? MAP[row][place] : 0;
    }

    private static double k(boolean rods) {
        double h = PITCH / 5;
        int n = 55;
        CoreModel core = new CoreModel(n, n, 24, h, 12.5, VVER).allEdges(0.46948)
                .edge(CoreModel.Side.X_MIN, CoreModel.MIRROR).edge(CoreModel.Side.Y_MIN, CoreModel.MIRROR);
        for (int z = 0; z < 24; z++) {
            for (int y = 0; y < n; y++) {
                for (int x = 0; x < n; x++) {
                    int kind = hexagon((x + 0.5) * h, (y + 0.5) * h);
                    if (kind == 0) {
                        continue;
                    }
                    if (z < 2 || z >= 22) {
                        kind = 6;
                    } else if (kind == 4 && (z < 12 || !rods)) {
                        kind = 2;
                    }
                    core.set(x, y, z, kind - 1);
                }
            }
        }
        return DiffusionSolver.solve(core, SolverOptions.NODAL, null).k();
    }

    @Test
    void matchesTheVverCore() {
        double in = k(true);
        assertEquals(1.01132, in, 0.0012);
        assertTrue(k(false) - in > 0.005, "the rods must matter");
    }

    @Test
    void neighboursMatchParticleByParticle() {
        CrossSections[] walls = {SolidBlocks.water(), SolidBlocks.casing(), SolidBlocks.beryllium(), SolidBlocks.graphite()};
        double[][] expected = {{1.15000, 1.16346, 1.25345, 1.20725}, {1.23566, 1.25420, 1.34376, 1.29397}};
        for (int fuel = 0; fuel < 2; fuel++) {
            for (int wall = 0; wall < 4; wall++) {
                double t = wall == 0 ? 580 : 560;
                Material[] blocks = {
                        BlockFuel.of(3 + 2 * fuel).at(new CrossSections.Condition(900, 580, 0.7125, 0, 0, 0)),
                        walls[wall].at(new CrossSections.Condition(t, t, 0.7125, 0, 0, 0))};
                for (int cells = 1; cells <= 2; cells++) {
                    CoreModel m = CoreModel.fromBlocks(new int[][][] {{{0, 1}}}, 20.16, cells, blocks)
                            .allEdges(CoreModel.MIRROR).edge(CoreModel.Side.X_MAX, CoreModel.VACUUM);
                    double off = Math.log(corrected(m, blocks).k() / expected[fuel][wall]);
                    assertEquals(0, off, 0.002, "fuel " + fuel + ", wall " + wall + ", cells " + cells);
                }
            }
        }
    }

    private static Solution corrected(CoreModel m, Material[] blocks) {
        return DiffusionSolver.solve(m.withMaterials(new Surroundings(m).correct(blocks.clone())), SolverOptions.NODAL, null);
    }

    @Test
    void wholeCoresMatchParticleByParticle() {
        CrossSections.Condition hot = new CrossSections.Condition(900, 580, 0.7125, 0, 0, 0);
        CrossSections.Condition solid = new CrossSections.Condition(560, 560, 0.7125, 0, 0, 0);
        Material water = SolidBlocks.water().at(hot);
        Material[] around = {water, water, SolidBlocks.casing().at(solid), SolidBlocks.graphite().at(solid)};
        double[] expected = {1.0728, 1.0084, 1.0812, 1.1229};
        for (int core = 0; core < 4; core++) {
            int[][][] places = new int[6][5][5];
            Material[] blocks = new Material[150];
            for (int b = 0; b < 150; b++) {
                int x = b % 5;
                int y = b / 5 % 5;
                int z = b / 25;
                places[z][y][x] = b;
                boolean inside = x % 4 > 0 && y % 4 > 0 && z % 5 > 0;
                boolean hole = core == 1 && x == 2 && y == 2;
                blocks[b] = inside && !hole ? BlockFuel.of(3).at(hot) : around[core];
            }
            double off = Math.log(corrected(CoreModel.fromBlocks(places, 20.16, 1, blocks), blocks).k() / expected[core]);
            assertEquals(0, off, 0.008, "core " + core);
        }
    }

    @Test
    void onlyFuelChangesNextToAnotherBlock() {
        CrossSections.Condition hot = new CrossSections.Condition(900, 580, 0.7125, 0, 0, 0);
        Material fuel = BlockFuel.of(3).at(hot);
        Material water = SolidBlocks.water().at(hot);
        CoreModel row = CoreModel.fromBlocks(new int[][][] {{{0, 1, 2, 3}}}, 20, 2, fuel, fuel, water, water);
        Material[] after = new Surroundings(row).correct(new Material[] {fuel, fuel, water, water});
        assertEquals(fuel, after[0]);
        assertEquals(fuel.s12() * water.beside().s12(), after[1].s12(), 1e-12);
        assertEquals(water, after[2]);
        assertEquals(water, after[3]);
    }

    @Test
    void anEmptyRodChannelIsWater() {
        CrossSections.Condition out = new CrossSections.Condition(560, 560, 0.75, 500, 0, 0);
        assertEquals(SolidBlocks.water().at(out), SolidBlocks.controlRod().at(out));
        CrossSections.Condition in = new CrossSections.Condition(560, 560, 0.75, 500, 0, 1);
        assertEquals(SolidBlocks.ABSORBER.sa2(), SolidBlocks.controlRod().at(in).sa2(), 1e-15);
        assertEquals(SolidBlocks.ABSORBER.d2(), SolidBlocks.controlRod().at(in).d2(), 1e-15);
    }

    @Test
    void waterFollowsItsDensityAndBoron() {
        CrossSections water = SolidBlocks.water();
        Material calculated = water.at(new CrossSections.Condition(580, 580, 0.7125, 0, 0, 0));
        assertEquals(1.6194, calculated.d1(), 1e-9);
        assertEquals(9.8061e-3, calculated.sa2(), 1e-9);
        Material published = water.at(new CrossSections.Condition(551, 551, 0.766, 0, 0, 0));
        Material thin = water.at(new CrossSections.Condition(551, 551, 0.383, 0, 0, 0));
        assertEquals(published.s12() / 2, thin.s12(), 1e-12);
        assertEquals(published.d2() * 2, thin.d2(), 1e-12);
        Material borated = water.at(new CrossSections.Condition(551, 551, 0.766, 1000, 0, 0));
        assertEquals(0.0372376 - 0.0162750, borated.sa2() - published.sa2(), 0.0012);
    }

    @Test
    void solidBlocksAbsorbLessWhenHot() {
        for (CrossSections solid : new CrossSections[] {SolidBlocks.graphite(), SolidBlocks.beryllium(), SolidBlocks.casing()}) {
            double cold = solid.at(new CrossSections.Condition(293, 293, 1, 0, 0, 0)).sa2();
            double hot = solid.at(new CrossSections.Condition(586, 586, 0.7, 0, 0, 0)).sa2();
            assertTrue(cold > hot, solid.at(new CrossSections.Condition(293, 293, 1, 0, 0, 0)).name());
        }
        for (double[] c : new double[][] {{300, 2.2033e-4}, {800, 1.6840e-4}}) {
            assertEquals(c[1], SolidBlocks.graphite().at(new CrossSections.Condition(c[0], c[0], 0.7, 0, 0, 0)).sa2(), 6e-6);
        }
    }
}
