package com.example.nuclearmod.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class SteamCircuitTest {
    private static final double LONG = 1000;

    private record Plant(LiveCore live, SteamCircuit steam, double start) {
        void run(double seconds) {
            live.lookClosely();
            live.advance(seconds, LONG);
        }

        double share() {
            return live.heatToWater() / start;
        }
    }

    private static Plant plant() {
        LiveCoreTest.Run run = LiveCoreTest.run(1);
        Plant plant = new Plant(run.live(), run.live().connectSteam(SteamLoop.TIER_2), run.start());
        plant.steam.setReturned(1);
        return plant;
    }

    @Test
    void steamAtSeventyBar() {
        SteamTable.Boiling b = SteamTable.atPressure(70);
        assertEquals(SteamLoop.STEAM_TEMPERATURE, b.temperature(), 0.05);
        assertEquals(1.5055e6, b.steamEnthalpy() - b.waterEnthalpy(), 2e3);
    }

    @Test
    void vesselStateComesBack() {
        for (double bar : new double[] {2, 30, 70, 120}) {
            SteamTable.Boiling b = SteamTable.atPressure(bar);
            double water = 60;
            double steam = 5;
            double volume = water / b.waterDensity() + steam / b.steamDensity();
            SteamTable.Boiling found = SteamTable.inVessel(water + steam,
                    water * b.waterEnergy() + steam * b.steamEnergy(), volume);
            assertEquals(bar, found.pressure(), 1e-3 * bar);
            assertEquals(steam, SteamTable.steamMass(found, water + steam, volume), 0.01);
        }
    }

    @Test
    void steadyStaysSteadyAndMatchesTheSimpleLoop() {
        Plant p = plant();
        p.run(600);
        assertEquals(1, p.share(), 0.005);
        assertEquals(SteamCircuit.PRESSURE, p.steam.pressure(), 0.1);
        assertEquals(1, p.steam.level(), 0.001);
        assertEquals(1, p.steam.flow(), 0.001);
        assertEquals(1, SteamLoop.litresPerSecond(p.start) / p.steam.turbineSteam(), 0.005);
        assertEquals(1, SteamLoop.TIER_2.stressUnits(p.start) / p.steam.stressUnits(SteamLoop.TIER_2), 0.005);
        assertEquals(0, p.steam.supplied(), 1e-3 * p.steam.turbineSteam() * 600);
    }

    @Test
    void vesselKeepsItsBooks() {
        WaterTable water = WaterTable.pwr();
        double into = water.enthalpy(560.15);
        double out = water.enthalpy(588.15);
        SteamCircuit c = new SteamCircuit(water, 500, 80, into, out);
        double mass = c.mass();
        double energy = c.energy();
        c.setTurbine(0.3);
        c.setReturned(0.5);
        double added = 0;
        double kept = 0;
        for (int n = 0; n < 3000; n++) {
            double steam = c.steamEnthalpy();
            c.step(0.1, out);
            double gone = c.turbineSteam() + c.reliefSteam();
            kept += 0.1 * (c.feed() - gone);
            added += 0.1 * (c.heat() + c.feed() * c.feedEnthalpy() - gone * steam);
        }
        assertEquals(kept, c.mass() - mass, 1e-6 * mass);
        assertEquals(added, c.energy() - energy, 1e-6 * energy);
        assertTrue(c.vented() > 0);
        assertTrue(c.supplied() > c.vented());
    }

    @Test
    void coreFollowsTheTurbine() {
        Plant less = plant();
        less.steam.setTurbine(0.6);
        less.run(600);
        assertTrue(less.steam.pressure() > 72, "bar " + less.steam.pressure());
        assertEquals(0.73, less.share(), 0.05);
        Plant more = plant();
        more.steam.setTurbine(1.1);
        more.run(600);
        assertTrue(more.steam.pressure() < 70);
        assertEquals(1.08, more.share(), 0.03);
    }

    @Test
    void reliefValvesLimitThePressure() {
        Plant p = plant();
        p.steam.setTurbine(0);
        for (int n = 0; n < 60; n++) {
            p.run(5);
            assertTrue(p.steam.pressure() < 84, "bar " + p.steam.pressure());
        }
        assertTrue(p.steam.reliefSteam() > 0);
        assertEquals(0, p.steam.stressUnits(SteamLoop.TIER_1));
        assertEquals(p.steam.reliefSteam(), p.steam.freshWater(), 0.02 * p.steam.reliefSteam());
    }

    @Test
    void hotWaterRisesWithoutPumps() {
        Plant p = plant();
        p.live.aimRods(1);
        p.live.aimBoron(p.live.boron() + 1000);
        p.steam.setPumps(0);
        p.run(1800);
        assertFalse(p.live.melted());
        assertTrue(p.steam.flow() > 0.01 && p.steam.flow() < 0.05, "flow " + p.steam.flow());
        assertEquals(1, p.steam.heat() / p.live.heatToWater(), 0.05);
        assertTrue(Arrays.stream(p.live.water()).allMatch(w -> w.quality() == 0));
    }

    @Test
    void boilsDryAndFillsAgain() {
        Plant p = plant();
        p.steam.setFeedPump(false);
        p.run(300);
        assertTrue(p.steam.level() < 0.05, "level " + p.steam.level());
        assertTrue(p.live.inlet() > 575, "K " + p.live.inlet());
        p.steam.setFeedPump(true);
        p.run(900);
        assertEquals(1, p.steam.level(), 0.05);
        assertFalse(Double.isNaN(p.live.power()));
    }

    @Test
    void openCircuitUsesWater() {
        Plant p = plant();
        p.steam.setReturned(0);
        p.run(100);
        assertEquals(1, p.steam.supplied() / (SteamLoop.litresPerSecond(p.start) * 100), 0.01);
    }

    @Test
    void tierDecidesHowMuchComesBack() {
        for (SteamLoop tier : new SteamLoop[] {SteamLoop.TIER_1, SteamLoop.TIER_2, SteamLoop.TIER_3}) {
            LiveCoreTest.Run run = LiveCoreTest.run(1);
            SteamCircuit steam = run.live().connectSteam(tier);
            run.live().advance(60, LONG);
            assertEquals(1, steam.freshWater() * 50 / tier.freshMillibucketsPerTick(run.start()), 0.02);
        }
    }

    @Test
    void sameInSmallAndLargeSteps() {
        Plant small = plant();
        Plant large = plant();
        small.steam.setTurbine(0.7);
        large.steam.setTurbine(0.7);
        small.live.lookClosely();
        for (int n = 0; n < 480; n++) {
            small.live.advance(0.25, LONG);
        }
        large.run(120);
        assertEquals(1, small.live.power() / large.live.power(), 0.01);
        assertEquals(small.steam.pressure(), large.steam.pressure(), 0.1);
    }

    @Test
    void coldCoreMakesNoSteam() {
        WaterTable water = WaterTable.pwr();
        assertThrows(IllegalArgumentException.class,
                () -> new SteamCircuit(water, 500, 80, water.enthalpy(400), water.enthalpy(420)));
        SteamCircuit low = new SteamCircuit(water, 500, 80, water.enthalpy(520), water.enthalpy(550));
        assertTrue(low.pressure() < 40);
    }
}
