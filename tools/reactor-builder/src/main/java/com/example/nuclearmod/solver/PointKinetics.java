package com.example.nuclearmod.solver;

public final class PointKinetics {
    private static final double[] SHARE = {0.0002584, 0.00152, 0.0013908, 0.0030704, 0.001102, 0.0002584};
    private static final double[] DECAY = {0.0128, 0.0318, 0.119, 0.3181, 1.4027, 3.9286};
    public static final double DELAYED = java.util.Arrays.stream(SHARE).sum();
    private static final double GENTLE = 0.03;

    private double power;
    private final double[] waiting = new double[6];
    private final double source;

    public PointKinetics(double watts) {
        power = watts;
        source = 5e-11 * watts;
        for (int g = 0; g < 6; g++) {
            waiting[g] = SHARE[g] / DECAY[g] * watts;
        }
    }

    public double power() {
        return power;
    }

    public double step(double reactivity, double generation, double seconds) {
        for (double dt = seconds; ; dt /= 2) {
            double top = power + dt / generation * source;
            double bottom = 1 - dt / generation * (reactivity - DELAYED);
            for (int g = 0; g < 6; g++) {
                double part = dt / generation * DECAY[g] / (1 + DECAY[g] * dt);
                top += part * waiting[g];
                bottom -= part * dt * SHARE[g];
            }
            double next = top / bottom;
            boolean gentle = bottom > 0 && Math.abs(next - power) <= GENTLE * power;
            if (gentle || bottom > 0 && dt < 1e-7) {
                for (int g = 0; g < 6; g++) {
                    waiting[g] = (waiting[g] + dt * SHARE[g] * next) / (1 + DECAY[g] * dt);
                }
                power = next;
                return dt;
            }
        }
    }

    static double reactivityForPeriod(double period, double generation) {
        double rho = generation / period;
        for (int g = 0; g < 6; g++) {
            rho += SHARE[g] / (1 + DECAY[g] * period);
        }
        return rho;
    }
}
