package com.example.nuclearmod.solver;

public final class CoreLife {
    private static final double HOUR = 3600;
    private static final double DAY = 24 * HOUR;

    private final OperatingCore core;
    private final double[] uranium;
    private final Xenon.Amount[] xenon;
    private OperatingCore.State state;

    public CoreLife(OperatingCore core, double[] uranium) {
        this.core = core;
        this.uranium = uranium.clone();
        xenon = new Xenon.Amount[core.blocks()];
        java.util.Arrays.fill(xenon, Xenon.Amount.NONE);
    }

    public OperatingCore.State state() {
        return state;
    }

    public Xenon.Amount[] xenon() {
        return xenon.clone();
    }

    public OperatingCore.State startClean(OperatingCore.Settings settings) {
        java.util.Arrays.fill(xenon, Xenon.Amount.NONE);
        return hold(settings);
    }

    public OperatingCore.State settle(OperatingCore.Settings settings) {
        core.useSteadyXenon();
        state = core.solve(settings, state);
        for (int b = 0; b < xenon.length; b++) {
            xenon[b] = Xenon.steady(state.fissions()[b], state.slowFlux()[b]);
        }
        return state;
    }

    public OperatingCore.State hold(OperatingCore.Settings settings) {
        core.setXenon(xenon);
        state = core.solve(settings, state);
        return state;
    }

    public OperatingCore.State passHours(OperatingCore.Settings settings, double hours) {
        OperatingCore.State before = hold(settings);
        Xenon.Amount[] start = xenon.clone();
        change(start, before, before, hours);
        OperatingCore.State after = hold(settings);
        change(start, before, after, hours);
        return hold(settings);
    }

    private void change(Xenon.Amount[] start, OperatingCore.State before, OperatingCore.State after, double hours) {
        for (int b = 0; b < xenon.length; b++) {
            Xenon.Amount half = Xenon.after(start[b], before.fissions()[b], before.slowFlux()[b], hours / 2 * HOUR);
            xenon[b] = Xenon.after(half, after.fissions()[b], after.slowFlux()[b], hours / 2 * HOUR);
        }
    }

    public OperatingCore.State burnDays(OperatingCore.Settings settings, double days) {
        OperatingCore.State before = settle(settings);
        double[] start = core.burnup();
        core.setBurnup(burned(start, before.watts(), before.watts(), days));
        OperatingCore.State after = settle(settings);
        core.setBurnup(burned(start, before.watts(), after.watts(), days));
        return settle(settings);
    }

    private double[] burned(double[] start, double[] before, double[] after, double days) {
        double[] end = start.clone();
        for (int b = 0; b < end.length; b++) {
            if (uranium[b] > 0) {
                end[b] += (before[b] + after[b]) / 2 * days * DAY / uranium[b] / (1e6 * DAY);
            }
        }
        return end;
    }

    public double averageBurnup() {
        double[] burnup = core.burnup();
        double sum = 0;
        double mass = 0;
        for (int b = 0; b < burnup.length; b++) {
            sum += burnup[b] * uranium[b];
            mass += uranium[b];
        }
        return sum / mass;
    }
}
