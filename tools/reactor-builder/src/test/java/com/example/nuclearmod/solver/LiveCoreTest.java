package com.example.nuclearmod.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class LiveCoreTest {
    private static final double LONG = 1000;

    record Run(OperatingCore core, OperatingCore.Settings settings, LiveCore live, double start) {
    }

    private static double[] rods(double depth) {
        double[] rods = new double[7 * 7 * 6];
        for (int z = 1; z <= 4; z++) {
            rods[z * 49 + 24] = Math.clamp(depth * 4 - (4 - z), 0.0, 1.0);
        }
        return rods;
    }

    static Run run(double power) {
        HeatTest.Box box = HeatTest.box();
        OperatingCore.Settings at = box.at(power, 1);
        OperatingCore.Settings find = new OperatingCore.Settings(at.watts(), at.inlet(), at.flow(), 500, true);
        box.core().setRods(rods(0.5));
        CoreLife life = box.life();
        OperatingCore.State state = life.settle(find);
        assertEquals(1, state.solution().k(), 1e-5);
        return new Run(box.core(), find,
                new LiveCore(box.core(), find, state, life.xenon(), LiveCoreTest::rods, 80, 0.5), at.watts());
    }

    @Test
    void growthRate() {
        double generation = 2e-5;
        for (double period : new double[] {100, 10, 1}) {
            double rho = PointKinetics.reactivityForPeriod(period, generation);
            PointKinetics kinetics = new PointKinetics(1);
            double t = 0;
            double from = 0;
            double fromTime = 0;
            while (t < 8 * period + 60) {
                t += kinetics.step(rho, generation, 0.01 * Math.min(1, period));
                if (from == 0 && t > 5 * period + 50) {
                    from = kinetics.power();
                    fromTime = t;
                }
            }
            assertEquals(period, (t - fromTime) / Math.log(kinetics.power() / from), 0.02 * period);
        }
    }

    @Test
    void decayHeatFollowsTheCurve() {
        DecayHeat decay = new DecayHeat(1);
        double t = 0;
        for (double until : new double[] {10, 100, 1e3, 1e4, 1e5}) {
            decay.step(0, until - t);
            t = until;
            double threeYears = 1e8;
            double curve = 0.066 * (Math.pow(t, -0.2) - Math.pow(t + threeYears, -0.2));
            assertEquals(1, decay.watts() / curve, 0.1, t + " s");
        }
    }

    @Test
    void steadyStaysSteady() {
        Run run = run(1);
        assertEquals(600, run.live().advance(600, LONG), 1e-6);
        assertEquals(1, run.live().power() / run.start(), 0.005);
        assertEquals(1, run.live().heatToWater() / run.start(), 0.005);
        assertEquals(1, run.live().k(), 1e-5);
    }

    @Test
    void settlesWhereTheSteadySolverSays() {
        Run run = run(0.8);
        run.live().aimBoron(run.live().boron() - 15);
        run.live().advance(5, LONG);
        assertTrue(run.live().k() > 1.0001);
        run.live().advance(900, LONG);
        double power = run.live().power();
        assertTrue(power > 1.05 * run.start(), "power " + power / run.start());
        run.core().setXenon(run.live().xenon());
        OperatingCore.State steady = run.core().solve(new OperatingCore.Settings(power, run.settings().inlet(),
                run.settings().flow(), run.live().boron(), false));
        assertEquals(1, steady.solution().k(), 1e-4);
        double hottest = Arrays.stream(steady.fuel()).filter(f -> f != null).mapToDouble(f -> f.centre()).max().orElse(0);
        assertEquals(hottest, Arrays.stream(run.live().fuelCentres()).max().orElse(0), 5);
    }

    @Test
    void rodsStopItAndDecayHeatRemains() {
        Run run = run(1);
        run.live().aimRods(1);
        run.live().aimBoron(run.live().boron() + 1000);
        run.live().advance(600, LONG);
        assertEquals(1, run.live().rodDepth(), 1e-12);
        assertTrue(run.live().k() < 0.97);
        assertTrue(run.live().power() < 0.01 * run.start());
        double left = run.live().heatToWater() / run.start();
        assertTrue(left > 0.015 && left < 0.04, "heat left " + left);
    }

    @Test
    void sameInSmallAndLargeSteps() {
        Run small = run(1);
        Run large = run(1);
        small.live().aimRods(0.45);
        large.live().aimRods(0.45);
        for (int n = 0; n < 240; n++) {
            small.live().advance(0.25, LONG);
        }
        large.live().advance(60, LONG);
        assertEquals(60, large.live().time(), 1e-6);
        assertEquals(1, small.live().power() / large.live().power(), 0.01);
    }

    @Test
    void meltingStopsTheClock() {
        Run run = run(1.5);
        run.live().aimBoron(0);
        run.live().aimRods(0);
        double passed = run.live().advance(3000, LONG);
        assertTrue(run.live().melted());
        assertTrue(passed < 3000);
        assertEquals(0, run.live().advance(1, LONG));
        assertFalse(Double.isNaN(run.live().power()));
    }
}
