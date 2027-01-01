package com.example.nuclearmod.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class HeatTest {
    private static final double FULL = 0.83e6;
    private static final double INLET = 560;
    private static final double SHARE = 1;
    private static final double FLOW = 71.6;
    private static final int ACROSS = 5;
    private static final int HIGH = 4;

    record Box(OperatingCore core, double[] uranium, int blocks) {
        CoreLife life() {
            return new CoreLife(core, uranium);
        }

        OperatingCore.Settings at(double power, double flow) {
            return new OperatingCore.Settings(blocks * FULL * power, INLET, FLOW * flow, 0, false);
        }
    }

    static Box box() {
        int side = ACROSS + 2;
        int layers = HIGH + 2;
        int n = side * side * layers;
        CrossSections[] kinds = new CrossSections[n];
        int[] below = new int[n];
        double[] share = new double[n];
        double[] uranium = new double[n];
        int[][][] number = new int[layers][side][side];
        CrossSections fuel = BlockFuel.of(4);
        CrossSections water = SolidBlocks.water();
        for (int b = 0; b < n; b++) {
            int x = b % side;
            int y = b / side % side;
            int z = b / side / side;
            boolean inside = x > 0 && x <= ACROSS && y > 0 && y <= ACROSS && z > 0 && z <= HIGH;
            number[z][y][x] = b;
            kinds[b] = inside ? fuel : water;
            below[b] = z == 0 ? -1 : b - side * side;
            share[b] = SHARE;
            uranium[b] = inside ? 0.008 * FuelPin.BLOCK.uraniumDensity() : 0;
        }
        OperatingCore core = new OperatingCore(CoreModel.fromBlocks(number, 20, 1, new Material[n]), kinds, below, share,
                0.2, WaterTable.pwr(), FuelPin.BLOCK);
        return new Box(core, uranium, ACROSS * ACROSS * HIGH);
    }

    @Test
    void waterTable() {
        WaterTable water = WaterTable.pwr();
        WaterTable.State s = water.at(water.enthalpy(560));
        assertEquals(560, s.temperature(), 1e-9);
        assertEquals(752.06, s.density(), 1e-6);
        s = water.at(water.boilingEnthalpy() + water.heatOfBoiling() / 2);
        assertEquals(0.5, s.quality(), 1e-12);
        assertEquals(174.02, s.density(), 0.01);
        assertEquals(617.94, s.temperature(), 1e-9);
        assertTrue(water.at(water.boilingEnthalpy() + water.heatOfBoiling() * 1.1).dry());
    }

    @Test
    void pelletTemperature() {
        WaterTable water = WaterTable.pwr();
        double watts = 20_000;
        FuelPin.Temperatures t = FuelPin.PWR.temperatures(watts, water.at(water.enthalpy(580)), FLOW, water);
        int rings = 20_000;
        double r = FuelPin.PWR.fuelRadius();
        double at = t.surface();
        for (int i = rings; i > 0; i--) {
            double middle = r * (i - 0.5) / rings;
            double slope = watts / (Math.PI * r * r) * middle / 2 / (1.05 + 2150 / (at - 73.15));
            at += slope * r / rings;
        }
        assertEquals(at, t.centre(), 0.5);
        assertEquals(0.7 * t.surface() + 0.3 * t.centre(), t.doppler(), 1e-9);
    }

    @Test
    void fuelTableGivesItsOwnNumbers() {
        Material m = FuelTable.fuel42().at(new CrossSections.Condition(560, 560, 0.66114, 0, 0.15, 0));
        assertEquals(1 / (3 * 2.29048e-1), m.d1(), 1e-9);
        assertEquals(1.04767e-1, m.sa2(), 1e-12);
        assertEquals(1.54901e-1, m.nsf2(), 1e-12);
        assertEquals(1.48663e-2, m.s12(), 1e-12);
        double root = (Math.sqrt(560) + Math.sqrt(900)) / 2;
        m = FuelTable.fuel42().at(new CrossSections.Condition(root * root, 560, 0.66114, 0, 0.15, 0));
        assertEquals((9.43867e-3 + 9.62608e-3) / 2, m.sa1(), 1e-9);
    }

    @Test
    void dataStaysUsableEverywhere() {
        for (CrossSections table : new CrossSections[] {FuelTable.fuel42(), FuelTable.fuel45(), BlockFuel.of(2.1), BlockFuel.of(3),
                BlockFuel.of(4), BlockFuel.of(5), SolidBlocks.water(), SolidBlocks.controlRod()}) {
            for (double t : new double[] {300, 560, 1500, 5000}) {
                for (double density : new double[] {0.01, 0.1, 0.4, 0.7, 1.0}) {
                    for (double boron : new double[] {0, 1500, 4000}) {
                        for (double burnup : new double[] {0, 18, 55}) {
                            for (double rod : new double[] {0, 1}) {
                                table.at(new CrossSections.Condition(t, 600, density, boron, burnup, rod));
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void heatInEqualsHeatOut() {
        Box box = box();
        OperatingCore.State s = box.core().solve(box.at(1, 0.3));
        assertEquals(box.blocks() * FULL, Arrays.stream(s.watts()).sum(), 1);
        int side = ACROSS + 2;
        int top = side * side * (HIGH + 1) + side * (side / 2) + side / 2;
        double column = 0;
        for (int b = top; b >= 0; b -= side * side) {
            column += s.watts()[b];
        }
        WaterTable water = WaterTable.pwr();
        WaterTable.State expected = water.at(water.enthalpy(INLET) + column / (FLOW * 0.3 * SHARE));
        assertEquals(expected.temperature(), s.water()[top].temperature(), 1e-9);
        assertEquals(expected.quality(), s.water()[top].quality(), 1e-12);
    }

    @Test
    void heatAndSteamSlowTheReactor() {
        Box box = box();
        double last = Double.MAX_VALUE;
        for (double power : new double[] {0, 0.5, 1, 1.5}) {
            double k = box.core().solve(box.at(power, 1)).solution().k();
            assertTrue(k < last);
            last = k;
        }
        OperatingCore.State wet = box.core().solve(box.at(1, 1));
        OperatingCore.State boiling = box.core().solve(box.at(1, 0.15));
        assertTrue(Arrays.stream(wet.water()).allMatch(w -> w.quality() == 0));
        assertTrue(Arrays.stream(boiling.water()).anyMatch(w -> w.quality() > 0.05));
        assertTrue(boiling.solution().k() < wet.solution().k() - 0.01);
        assertFalse(boiling.outOfRange()[0] && wet.outOfRange()[0]);
    }

    @Test
    void sameAnswerFromAnyStart() {
        Box box = box();
        OperatingCore.State fresh = box.core().solve(box.at(1, 0.3));
        OperatingCore.State other = box.core().solve(box.at(1, 0.3), box.core().solve(box.at(0.1, 1)));
        assertEquals(fresh.solution().k(), other.solution().k(), 1e-5);
    }

    @Test
    void neacrpCriticalBoron() {
        for (NeacrpBenchmark.Case which : NeacrpBenchmark.Case.values()) {
            double coarse = plainBoron(which, 2);
            double fine = plainBoron(which, 4);
            assertEquals(which.boron, fine + (fine - coarse) / 3, 25, which + " ppm");
        }
    }

    private static double plainBoron(NeacrpBenchmark.Case which, int m) {
        OperatingCore core = NeacrpBenchmark.build(which, m).core();
        core.useMethod(SolverOptions.Method.FAST);
        return core.solve(NeacrpBenchmark.settings(which)).boron();
    }

    @Test
    void xenonAgainstSmallSteps() {
        double fissions = 3e12;
        double flux = 4e13;
        Xenon.Amount exact = Xenon.after(new Xenon.Amount(1e15, 3e15), fissions, flux, 5 * 3600);
        double i = 1e15;
        double x = 3e15;
        double dt = 0.05;
        for (int n = 0; n < 5 * 3600 / dt; n++) {
            double di = Xenon.IODINE_YIELD * fissions - Xenon.IODINE_DECAY * i;
            double dx = Xenon.XENON_YIELD * fissions + Xenon.IODINE_DECAY * i
                    - (Xenon.XENON_DECAY + Xenon.ABSORPTION * flux) * x;
            i += di * dt;
            x += dx * dt;
        }
        assertEquals(1, exact.iodine() / i, 1e-5);
        assertEquals(1, exact.xenon() / x, 1e-5);
        Xenon.Amount settled = Xenon.after(Xenon.Amount.NONE, fissions, flux, 3600 * 1000);
        assertEquals(1, settled.xenon() / Xenon.steady(fissions, flux).xenon(), 1e-9);
    }

    @Test
    void xenonRisesAfterStopping() {
        Box box = box();
        CoreLife life = box.life();
        double clean = life.startClean(box.at(1, 1)).solution().reactivity();
        double settled = life.settle(box.at(1, 1)).solution().reactivity();
        assertEquals(0.0275, clean - settled, 0.005);
        double lowest = Double.MAX_VALUE;
        int hour = 0;
        for (int h = 1; h <= 40; h++) {
            double k = life.passHours(box.at(1e-6, 1), 1).solution().k();
            if (k < lowest) {
                lowest = k;
                hour = h;
            }
        }
        assertTrue(hour >= 7 && hour <= 11, "lowest after " + hour + " h");
    }

    @Test
    void burnupIsEnergyPerMass() {
        Box box = box();
        CoreLife life = box.life();
        double before = life.settle(box.at(1, 1)).solution().k();
        for (int n = 0; n < 5; n++) {
            life.burnDays(box.at(1, 1), 100);
        }
        double megawattDays = box.blocks() * FULL / 1e6 * 500;
        double mass = Arrays.stream(box.uranium()).sum();
        assertEquals(megawattDays / mass, life.averageBurnup(), 1e-6 * megawattDays / mass);
        assertTrue(life.state().solution().k() < before - 0.02);
        Box again = box();
        CoreLife fine = again.life();
        for (int n = 0; n < 10; n++) {
            fine.burnDays(again.at(1, 1), 50);
        }
        assertEquals(fine.state().solution().k(), life.state().solution().k(), 3e-4);
    }
}
