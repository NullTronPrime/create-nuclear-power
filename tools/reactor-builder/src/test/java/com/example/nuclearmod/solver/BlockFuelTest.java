package com.example.nuclearmod.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BlockFuelTest {
    private static final double HOT_WATER = 309.9 + 273.15;
    private static final double REFERENCE_DENSITY = 0.7125;

    private static CrossSections.Condition at(double fuel, double boron) {
        WaterTable water = WaterTable.pwr();
        return new CrossSections.Condition(fuel, HOT_WATER, water.at(water.enthalpy(HOT_WATER)).density() / 1000,
                boron, 0, 0);
    }

    private static CrossSections.Condition used(double burnup) {
        return new CrossSections.Condition(900, 580, REFERENCE_DENSITY, 500, burnup, 0);
    }

    private static double k(double enrichment, CrossSections.Condition c) {
        return BlockFuel.of(enrichment).at(c).kInfinity();
    }

    @Test
    void matchesOtherCodesForTheSameEnrichment() {
        double[][] cases = {{2.6, 913.15, 1.287706, 1.147984}, {2.6, 1113.15, 1.281188, 1.143860},
                {3.1, 913.15, 1.328142, 1.200068}, {3.1, 1113.15, 1.321486, 1.194020}};
        for (double[] c : cases) {
            String name = c[0] + "% at " + c[1] + " K";
            assertEquals(0, (1 / c[2] - 1 / k(c[0], at(c[1], 0))) * 1e5, 600, name);
            double stronger = (1 / c[3] - 1 / k(c[0], at(c[1], 1000))) * 1e5;
            assertTrue(stronger > 0 && stronger < 1300, name + " with boron: " + stronger);
        }
    }

    @Test
    void matchesPublishedPins() {
        double[][] cases = {{2.1, 1.0584}, {3.1, 1.1739}, {3.6, 1.2134}, {4.6, 1.2709}};
        for (double[] c : cases) {
            assertEquals(c[1], k(c[0], new CrossSections.Condition(900, 580, 0.700, 1300, 0, 0)), 0.003, c[0] + "%");
        }
    }

    @Test
    void curvesHoldBetweenTheirPoints() {
        double[][] cases = {{3.5, 1200, 0.66, 1500, 0, 1.17701}, {4.5, 700, 0.74, 500, 0, 1.35653}, {4.5, 1100, 0.15, 0, 0, 1.01183},
                {5, 400, 0.9, 2000, 0, 1.24393}, {3.5, 600, 0.375, 1000, 0, 1.17207},
                {2.1, 900, 0.7125, 0, 0, 1.24051}, {2.6, 900, 0.7, 1300, 0, 1.12123}, {3.1, 900, 0.7, 1300, 0, 1.17368},
                {4.6, 900, 0.7, 1300, 0, 1.27296}, {4, 1100, 0.45, 500, 4.5, 1.17240},
                {3, 700, 0.66, 1500, 12.5, 1.01067}, {5, 1200, 0.2, 0, 4.5, 1.03627}};
        for (double[] c : cases) {
            double k = k(c[0], new CrossSections.Condition(c[1], 580, c[2], c[3], c[4], 0));
            assertEquals(0, Math.log(k / c[5]) * 1e5, c[4] > 0 ? 300 : 250, java.util.Arrays.toString(c));
        }
    }

    @Test
    void nothingTurnsAroundPastTheData() {
        for (double e : new double[] {2.1, 3, 4, 5}) {
            double last = 2;
            for (double t = 300; t <= 5000; t += 50) {
                double k = k(e, new CrossSections.Condition(t, 580, REFERENCE_DENSITY, 500, 0, 0));
                assertTrue(k < last, e + "% at " + t + " K");
                last = k;
            }
            last = 2;
            for (double boron = 0; boron <= 8000; boron += 100) {
                double k = k(e, new CrossSections.Condition(900, 580, REFERENCE_DENSITY, boron, 0, 0));
                assertTrue(k < last, e + "% at " + boron + " ppm");
                last = k;
            }
            last = 0;
            for (double density = 0.05; density <= 0.8; density += 0.01) {
                double k = k(e, new CrossSections.Condition(900, 580, density, 0, 0, 0));
                assertTrue(k > last, e + "% at " + density + " g/cm3");
                last = k;
            }
        }
    }

    @Test
    void betterPelletsAreStronger() {
        for (double burnup : new double[] {0, 10, 17.5, 30}) {
            double last = 0;
            for (double e = 2.1; e <= 5; e += 0.1) {
                double k = k(e, used(burnup));
                assertTrue(k > last, e + "% at " + burnup);
                last = k;
            }
        }
        assertThrows(IllegalArgumentException.class, () -> BlockFuel.of(2));
        assertThrows(IllegalArgumentException.class, () -> BlockFuel.of(5.1));
    }

    @Test
    void boronLeavesWithTheWater() {
        BlockFuel fuel = BlockFuel.of(3);
        double boronWorthDense = 1 / fuel.at(new CrossSections.Condition(900, 580, 0.75, 1000, 0, 0)).kInfinity()
                - 1 / fuel.at(new CrossSections.Condition(900, 580, 0.75, 0, 0, 0)).kInfinity();
        double boronWorthThin = 1 / fuel.at(new CrossSections.Condition(900, 580, 0.66, 1000, 0, 0)).kInfinity()
                - 1 / fuel.at(new CrossSections.Condition(900, 580, 0.66, 0, 0, 0)).kInfinity();
        assertTrue(boronWorthThin < 0.95 * boronWorthDense, boronWorthThin + " and " + boronWorthDense);
    }

    @Test
    void usedFuelAgreesWithTheTables() {
        CrossSections.Condition c = new CrossSections.Condition(900, 580, REFERENCE_DENSITY, 0, 17.5, 0);
        assertEquals(FuelTable.fuel45().at(c).kInfinity(), k(4.5, c), 0.005);
        assertEquals(FuelTable.fuel42().at(c).kInfinity(), k(4.2, c), 0.005);
        assertEquals(k(4.5, used(17.5)), k(4.5, used(17.5001)), 1e-5, "no step where the tables take over");
    }

    @Test
    void weakFuelWearsOutSooner() {
        double three = 1 / k(3, used(33)) - 1 / k(3, used(5));
        double four = 1 / k(4, used(33)) - 1 / k(4, used(5));
        assertTrue(three / four > 1.08 && three / four < 1.25, "ratio " + three / four);
        for (double e : new double[] {3, 4, 5}) {
            double last = Double.MAX_VALUE;
            for (double burnup = 0; burnup <= 37.5; burnup += 2.5) {
                double k = k(e, used(burnup));
                assertTrue(k < last, e + "% at " + burnup);
                last = k;
            }
        }
    }

    @Test
    void saysWhenTheDataStops() {
        BlockFuel fuel = BlockFuel.of(3);
        assertTrue(fuel.covers(at(900, 0)));
        assertTrue(fuel.covers(used(20)));
        assertFalse(fuel.covers(used(40)));
        assertTrue(fuel.covers(new CrossSections.Condition(900, 618, 0.05, 0, 0, 0)));
        assertTrue(fuel.covers(new CrossSections.Condition(900, 618, 0.45, 0, 10, 0)));
        assertFalse(fuel.covers(new CrossSections.Condition(900, 618, 0.45, 0, 20, 0)));
        assertFalse(fuel.covers(new CrossSections.Condition(1400, 580, 0.7, 0, 0, 0)));
    }
}
