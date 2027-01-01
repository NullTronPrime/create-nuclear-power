package com.example.nuclearmod.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ReactorBuilderTest {
    private static final String POWER = " 1 0.075 70 287 0 0 1";
    private static final String EIGHT = "WWWWWWWWWWWWWWWW333WWWW333WWWW33WWWWWWWWWWWWWWWWW".repeat(4);

    private static double k(String json) {
        return Double.parseDouble(json.substring(5, json.indexOf(',')));
    }

    @Test
    void tierOneCoreRuns() {
        assertEquals(1.063, k(ReactorBuilder.heat("7 7 4 1 1 " + EIGHT + POWER)), 0.003);
    }

    @Test
    void everyFuelCodeIsItsOwnMaterial() {
        double last = 0;
        for (String fuel : new String[] {"3", "4", "e", "5"}) {
            double k = k(ReactorBuilder.solve("1 1 1 1 1 " + fuel));
            assertTrue(k > last, fuel);
            last = k;
        }
    }

    @Test
    void everyBlockCanBeCalculated() {
        String request = "3 3 1 1 1 GG4C35SRW";
        assertTrue(k(ReactorBuilder.solve(request)) > 0);
        assertTrue(k(ReactorBuilder.heat(request + POWER)) > 0);
        assertTrue(ReactorBuilder.life(request + " 1 0.075 70 287 0 0 50").startsWith("[["));
    }

    @Test
    void reflectorsThatCountAsWaterAreNamed() {
        assertTrue(ReactorBuilder.solve("3 3 3 1 0 " + "3".repeat(13) + "R" + "3".repeat(13)).contains("\"idle\":[13]"));
        assertTrue(ReactorBuilder.solve("3 1 1 1 1 R3R").contains("\"idle\":[]"));
    }

    @Test
    void controlRodBlockStopsTheTierOneCore() {
        String tank = "RRRRRRRRWWWWWRRW333WRRW3C3WRRW333WRRWWWWWRRRRRRRR".repeat(4);
        assertTrue(k(ReactorBuilder.solve("7 7 4 1 1 " + tank)) < 0.995);
        double in = k(ReactorBuilder.heat("7 7 4 1 1 " + tank + POWER));
        double out = k(ReactorBuilder.heat("7 7 4 1 1 " + tank.replace('C', 'W') + POWER));
        assertTrue(in < 0.985 && out - in > 0.05, out + " to " + in);
    }

    @Test
    void berylliumTouchingTheFuelBeatsWater() {
        String water = "5 5 4 1 1 " + "WWWWWW333WW333WW333WWWWWW".repeat(4) + POWER;
        assertTrue(k(ReactorBuilder.heat(water.replace('W', 'R'))) > k(ReactorBuilder.heat(water)) + 0.05);
    }

    @Test
    void aControlRodBlockCanBeMovedInARun() {
        String tank = "RRRRRRRRWWWWWRRW333WRRW3C3WRRW333WRRWWWWWRRRRRRRR".repeat(4);
        String start = "7 7 4 1 1 " + tank + " 1 0.075 70 287 0 0 0 ";
        double out = kOf(ReactorBuilder.run(start + "0"));
        double half = kOf(ReactorBuilder.run(start + "0.5"));
        double in = kOf(ReactorBuilder.run(start + "1"));
        assertTrue(out > half && half > in, out + ", " + half + ", " + in);
        assertEquals(k(ReactorBuilder.heat("7 7 4 1 1 " + tank + " 1 0.075 70 287 0 0 0")), in, 1e-3);
    }

    private static double kOf(String json) {
        return Double.parseDouble(json.replaceAll("^.*?\"k\":([0-9.]+).*", "$1"));
    }

    @Test
    void onlyDrawnCasingCloses() {
        assertTrue(ReactorBuilder.solve("3 3 3 1 0 " + "3".repeat(27)).contains("\"enclosed\":false"));
        String closed = "S".repeat(13) + "3" + "S".repeat(13);
        assertTrue(ReactorBuilder.solve("3 3 3 1 0 " + closed).contains("\"enclosed\":true"));
    }

    @Test
    void unknownBlocksAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> ReactorBuilder.solve("1 1 1 1 1 a"));
        assertThrows(IllegalArgumentException.class, () -> ReactorBuilder.solve("1 1 1 1 1 0"));
    }
}
