package com.example.nuclearmod.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SteamLoopTest {
    private static final SteamLoop[] TIERS = {SteamLoop.TIER_1, SteamLoop.TIER_2, SteamLoop.TIER_3};

    @Test
    void netOutputOfEachTier() {
        double block = 24_576 * SteamLoop.WATTS_PER_SU;
        int[] blocks = {16, 64, 192};
        double[] net = {70_779, 492_831, 1_811_939};
        for (int t = 0; t < 3; t++) {
            assertEquals(net[t], TIERS[t].stressUnits(blocks[t] * block), 1);
        }
    }

    @Test
    void waterUse() {
        double[] water = {9.6, 5.8, 4.8};
        for (int t = 0; t < 3; t++) {
            double heat = 16_384 * SteamLoop.WATTS_PER_SU / TIERS[t].efficiency();
            assertEquals(water[t], SteamLoop.millibucketsPerTick(heat), 0.05);
        }
        double[] fresh = {4.82, 1.16, 0.24};
        for (int t = 0; t < 3; t++) {
            double heat = 16_384 * SteamLoop.WATTS_PER_SU / TIERS[t].efficiency();
            assertEquals(fresh[t], TIERS[t].freshMillibucketsPerTick(heat), 0.01);
        }
        assertEquals(1, SteamLoop.litresPerSecond(2.59e6), 1e-12);
        assertEquals(0, SteamLoop.litresPerSecond(0));
    }

    @Test
    void coreWaterMustBeHotterThanTheSteam() {
        assertTrue(SteamLoop.hotEnough(287 + 273.15));
        assertFalse(SteamLoop.hotEnough(280 + 273.15));
    }
}
