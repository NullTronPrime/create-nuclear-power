package com.example.nuclearmod.solver;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;

class ReactorTest {
    private static Block[][][] blocks(String... layers) {
        return Arrays.stream(layers).map(layer -> Arrays.stream(layer.split("/")).map(row -> row.chars()
                .mapToObj(c -> switch (c) {
                    case 'F' -> Block.fuel(3);
                    case 'H' -> Block.fuel(5);
                    case 'C' -> Block.CONTROL_ROD;
                    case 'W' -> Block.WATER;
                    case 'G' -> Block.GRAPHITE;
                    case 'R' -> Block.REFLECTOR;
                    case 'S' -> Block.CASING;
                    default -> null;
                }).toArray(Block[]::new)).toArray(Block[][]::new)).toArray(Block[][][]::new);
    }

    private static Block[][][] tall(int height, String layer) {
        String[] layers = new String[height];
        Arrays.fill(layers, layer);
        return blocks(layers);
    }

    private static double k(Block[][][] blocks) {
        return DiffusionSolver.solve(new Reactor(blocks, 1, null).uniform(560, 0), SolverOptions.NODAL, null).k();
    }

    private static Block[][][] map(Block[][][] blocks, int nz, int ny, int nx, UnaryOperator<int[]> from) {
        Block[][][] result = new Block[nz][ny][nx];
        for (int z = 0; z < nz; z++) {
            for (int y = 0; y < ny; y++) {
                for (int x = 0; x < nx; x++) {
                    int[] at = from.apply(new int[] {z, y, x});
                    result[z][y][x] = blocks[at[0]][at[1]][at[2]];
                }
            }
        }
        return result;
    }

    @Test
    void turningChangesNothing() {
        Block[][][] b = blocks("SSSSS/SWGWS/SWWRS/SSSSS", "SSSSS/SFHWS/SFCRS/SSSSS", "SSSSS/SFFWS/SWFGS/SSSSS",
                "SSSSS/SWFWS/SFHRS/SSSSS", "SSSSS/SSSSS/SSSSS/SSSSS");
        double k = k(b);
        assertEquals(k, k(map(b, 5, 4, 5, a -> new int[] {4 - a[0], a[1], a[2]})), 1e-6);
        assertEquals(k, k(map(b, 5, 4, 5, a -> new int[] {a[0], 3 - a[1], a[2]})), 1e-6);
        assertEquals(k, k(map(b, 5, 5, 4, a -> new int[] {a[0], a[2], a[1]})), 1e-6);
        assertEquals(k, k(map(b, 4, 5, 5, a -> new int[] {a[1], a[0], a[2]})), 1e-6);
    }

    @Test
    void anyShapeCanBeSolved() {
        Block[][][][] shapes = {tall(1, "F"), tall(1, "FFFFFFFFFFFFFFFFFFFFFFFFF"), tall(30, "FF/FF"),
                tall(1, "HHHHHHHHHHHHHHHH/HHHHHHHHHHHHHHHH/HHHHHHHHHHHHHHHH/HHHHHHHHHHHHHHHH"),
                tall(4, "FFFFF/F...F/F...F/F...F/FFFFF"), tall(3, "FF.../FFF../.FFF./..FFF/...FF"),
                tall(3, "FFF..FFF/FFF..FFF/FFF..FFF"), tall(6, "HGHGHGH/GHGHGHG/HGHGHGH/GHGHGHG/HGHGHGH")};
        for (Block[][][] shape : shapes) {
            Reactor reactor = new Reactor(shape, 1, Block.WATER);
            OperatingCore.State s = reactor.core().solve(
                    new OperatingCore.Settings(1e5 * reactor.fuelBlocks(), 560, 70, 0, false));
            assertTrue(s.solution().k() > 0.05 && s.solution().k() < 1.45, "k " + s.solution().k());
            assertEquals(1e5 * reactor.fuelBlocks(), Arrays.stream(s.watts()).sum(), 1);
        }
    }

    @Test
    void largerThanTheLargestTier() {
        String row = "F".repeat(24);
        Block[][][] big = tall(24, String.join("/", java.util.Collections.nCopies(24, row)));
        double k = k(big);
        double endless = BlockFuel.of(3).at(new CrossSections.Condition(560, 560, 0.752, 0, 0, 0)).kInfinity();
        assertTrue(k < endless && k > endless - 0.02, k + " of " + endless);
    }

    @Test
    void numbersMoreThan32767Blocks() {
        String row = "F".repeat(33);
        Reactor reactor = new Reactor(tall(33, String.join("/", java.util.Collections.nCopies(33, row))), 1, null);
        assertEquals(33 * 33 * 33, reactor.core().blocks());
        assertEquals("Uranium 3.0%", reactor.uniform(560, 0).material(32, 32, 32).name());
    }

    @Test
    void reflectorInTheMiddleIsWater() {
        String with = "SSSSSSS/SFFFFFS/SFFFFFS/SFFRFFS/SFFFFFS/SFFFFFS/SSSSSSS";
        String lid = "SSSSSSS/SSSSSSS/SSSSSSS/SSSSSSS/SSSSSSS/SSSSSSS/SSSSSSS";
        String full = with.replace('R', 'F');
        Block[][][] reflector = blocks(lid, full, with, with, full, lid);
        Block[][][] water = blocks(lid, full, with.replace('R', 'W'), with.replace('R', 'W'), full, lid);
        assertEquals(k(water), k(reflector), 1e-12);
    }

    @Test
    void reflectorWorksAtTheEdge() {
        Block[][][] b = Reactor.withoutInnerReflectors(blocks("SSSSS/SSSSS/SSSSS/SSSSS/SSSSS",
                "SSSSS/SWRWS/SWRWS/SWFWS/SSSSS", "SSSSS/SWRWS/SWRWS/SWFWS/SSSSS", "SSSSS/SWWWS/SWWWS/SWWWS/SSSSS",
                "SSSSS/SSSSS/SSSSS/SSSSS/SSSSS"));
        assertSame(Block.REFLECTOR, b[2][1][2]);
        assertSame(Block.WATER, b[2][2][2]);
        assertSame(Block.REFLECTOR, b[1][2][2], "it stands on the casing below");
        assertSame(Block.REFLECTOR, Reactor.withoutInnerReflectors(blocks("RF"))[0][0][0]);
        String solid = "FFFFF/FFFFF/FFFFF/FFFFF/FFFFF";
        Block[][][] hole = blocks(solid, solid, "FFFFF/FFFFF/F.RFF/FFFFF/FFFFF", solid, solid);
        assertSame(Block.WATER, Reactor.withoutInnerReflectors(hole)[2][2][2]);
        String core = "SSSSS/SRRRS/SRFRS/SRRRS/SSSSS";
        assertTrue(k(tall(4, core)) > k(tall(4, core.replace('R', 'W'))) + 0.05);
    }

    @Test
    void controlRodOnlyActsInItsOwnBlock() {
        Reactor reactor = new Reactor(blocks("FFF/FFF/FFF", "FFF/FCF/FFF", "FFF/FCF/FFF", "FFF/FFF/FFF"), 1, Block.WATER);
        double[][] expected = {{0, 0}, {0, 0.5}, {0.5, 1}, {1, 1}};
        double[] depths = {0, 0.25, 0.75, 1};
        for (int n = 0; n < depths.length; n++) {
            double[] rods = reactor.rods(depths[n]);
            double[] inside = new double[2];
            for (int b = 0; b < rods.length; b++) {
                if (reactor.block(b).kind() == Block.Kind.CONTROL_ROD) {
                    inside[reactor.place(b) / 9 - 1] = rods[b];
                } else {
                    assertEquals(0, rods[b], reactor.block(b).toString());
                }
            }
            assertArrayEquals(expected[n], inside, 1e-12);
        }
        assertEquals(40, reactor.rodLength(), 1e-12);
    }

    @Test
    void aWithdrawnRodIsWater() {
        Reactor rods = new Reactor(tall(4, "FFF/FCF/FFF"), 1, Block.WATER);
        Reactor water = new Reactor(tall(4, "FFF/FWF/FFF"), 1, Block.WATER);
        OperatingCore.Settings at = new OperatingCore.Settings(1e6, 560, 70, 300, false);
        double in = rods.core().solve(at).solution().k();
        rods.core().setRods(rods.rods(0));
        double out = rods.core().solve(at).solution().k();
        assertEquals(water.core().solve(at).solution().k(), out, 1e-6);
        assertTrue(in < out - 0.03, out + " to " + in);
    }

    @Test
    void waterGoesPastSolidBlocks() {
        Reactor reactor = new Reactor(blocks("S", "F", "G", "F", "W", "S"), 1, null);
        OperatingCore.State s = reactor.core().solve(new OperatingCore.Settings(1e6, 560, 70, 0, false));
        assertEquals(-1, reactor.below(1));
        assertEquals(1, reactor.below(3));
        WaterTable water = WaterTable.pwr();
        double expected = water.at(water.enthalpy(560) + 1e6 / 70).temperature();
        assertEquals(expected, s.water()[4].temperature(), 1e-9);
        assertEquals(560, s.water()[0].temperature(), 1e-9);
    }

    @Test
    void casedCoreRunsLive() {
        String lid = "SSSSSSS/SSSSSSS/SSSSSSS/SSSSSSS/SSSSSSS/SSSSSSS/SSSSSSS";
        String core = "SSSSSSS/SRRRRRS/SRFFFRS/SRFCFRS/SRFFFRS/SRRRRRS/SSSSSSS";
        Reactor reactor = new Reactor(blocks(lid, core, core, core, core, lid), 1, null);
        reactor.core().setRods(reactor.rods(0.5));
        OperatingCore.Settings find = new OperatingCore.Settings(0.075e6 * 32, 560, 15, 500, true);
        CoreLife life = reactor.life();
        OperatingCore.State state = life.settle(find);
        assertEquals(1, state.solution().k(), 1e-5);
        LiveCore live = new LiveCore(reactor.core(), find, state, life.xenon(), reactor::rods, reactor.rodLength(), 0.5);
        live.connectSteam(SteamLoop.TIER_1);
        live.advance(300, 1000);
        assertEquals(1, live.power() / (0.075e6 * 32), 0.01);
        live.aimRods(1);
        live.aimBoron(state.boron() + 1000);
        live.advance(300, 1000);
        assertTrue(live.k() < 0.99 && live.power() < 0.05 * 0.075e6 * 32, live.k() + ", " + live.power());
    }

    @Test
    void findsTheBoronOfEveryPellet() {
        for (double e : new double[] {3, 4, 5}) {
            for (double watts : new double[] {0.075e6, 0.8e6}) {
                for (double flow : new double[] {15, 70}) {
                    Block[][][] blocks = tall(4, "WWWWW/WFFFW/WFFFW/WFFWW/WWWWW");
                    for (Block[][] layer : blocks) {
                        for (Block[] row : layer) {
                            Arrays.setAll(row, x -> row[x].isFuel() ? Block.fuel(e) : row[x]);
                        }
                    }
                    Reactor reactor = new Reactor(blocks, 1, Block.WATER);
                    OperatingCore.State s = reactor.life().settle(
                            new OperatingCore.Settings(watts * 32, 560, flow, 500, true));
                    assertTrue(Math.abs(s.solution().k() - 1) < 1e-5 || s.boron() == 0 && s.solution().k() < 1,
                            e + "%: k " + s.solution().k() + " with " + s.boron() + " ppm");
                    assertTrue(s.steps() < 100, s.steps() + " rounds");
                }
            }
        }
    }

    @Test
    void casingMustCloseEverySide() {
        String lid = "SSS/SSS/SSS";
        String wall = "SSS/SFS/SSS";
        assertTrue(Reactor.isEnclosed(blocks(lid, wall, wall, lid)));
        assertTrue(Reactor.isEnclosed(blocks("WWW/WSW/WWW".replace('W', '.'), ".S./SFS/.S.", ".../.S./...")), "no corners");
        assertFalse(Reactor.isEnclosed(blocks(wall, wall, lid)), "open below");
        assertFalse(Reactor.isEnclosed(blocks(lid, "SSS/SFW/SSS", lid)), "a hole in the side");
        assertFalse(Reactor.isEnclosed(tall(3, "WWW/WFW/WWW")), "no casing at all");
    }

    @Test
    void addedCasingIsLikeDrawnCasing() {
        String lid = "SSSSS/SSSSS/SSSSS/SSSSS/SSSSS";
        String wall = "SSSSS/SRFWS/SFCFS/SWFFS/SSSSS";
        double drawn = k(blocks(lid, wall, wall, lid));
        double added = DiffusionSolver.solve(new Reactor(tall(2, "RFW/FCF/WFF"), 1, Block.CASING).uniform(560, 0),
                SolverOptions.NODAL, null).k();
        assertEquals(drawn, added, 1e-9);
    }

    @Test
    void needsFuel() {
        assertThrows(IllegalArgumentException.class, () -> new Reactor(tall(2, "WC"), 1, Block.WATER));
    }
}
