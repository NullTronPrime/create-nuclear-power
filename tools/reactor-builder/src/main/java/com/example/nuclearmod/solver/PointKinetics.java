package com.example.nuclearmod.solver;

public final class PointKinetics {

    public static final double PROMPT_NEUTRON_GENERATION_TIME = 2.0e-5;
    public static final double[] DELAYED_FRACTION = {
            0.000215, 0.001424, 0.001274, 0.002568, 0.000748, 0.000273
    };
    public static final double[] DECAY_CONSTANT = {
            0.0124, 0.0305, 0.111, 0.301, 1.14, 3.01
    };
    public static final double BETA = sum(DELAYED_FRACTION);

    private PointKinetics() {
    }

    private static double sum(double[] values) {
        double result = 0.0;
        for (double value : values) {
            result += value;
        }
        return result;
    }

    public static State steadyState(double neutronPopulation) {
        return steadyState(neutronPopulation, DELAYED_FRACTION);
    }

    public static State steadyState(double neutronPopulation, double[] delayedFraction) {
        if (delayedFraction.length != DELAYED_FRACTION.length) {
            throw new IllegalArgumentException("Expected six delayed-neutron groups");
        }
        double[] precursors = new double[delayedFraction.length];
        for (int i = 0; i < precursors.length; i++) {
            precursors[i] = delayedFraction[i] * neutronPopulation
                    / (DECAY_CONSTANT[i] * PROMPT_NEUTRON_GENERATION_TIME);
        }
        return new State(neutronPopulation, precursors);
    }

    public static State advance(State state, double reactivity, double seconds) {
        return advance(state, reactivity, seconds, DELAYED_FRACTION);
    }

    public static State advance(State state, double reactivity, double seconds,
                                double[] delayedFraction) {
        if (delayedFraction.length != DELAYED_FRACTION.length) {
            throw new IllegalArgumentException("Expected six delayed-neutron groups");
        }
        int groups = delayedFraction.length;
        int size = groups + 1;
        double[][] matrix = new double[size][size];
        matrix[0][0] = (reactivity - sum(delayedFraction)) / PROMPT_NEUTRON_GENERATION_TIME;
        for (int i = 0; i < groups; i++) {
            matrix[0][i + 1] = DECAY_CONSTANT[i];
            matrix[i + 1][0] = delayedFraction[i] / PROMPT_NEUTRON_GENERATION_TIME;
            matrix[i + 1][i + 1] = -DECAY_CONSTANT[i];
        }
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                matrix[i][j] *= seconds;
            }
        }
        double[] vector = new double[size];
        vector[0] = state.neutronPopulation();
        double[] precursors = state.precursors();
        for (int i = 0; i < groups; i++) {
            vector[i + 1] = precursors[i];
        }
        double[] next = MatrixExp.multiply(MatrixExp.expm(matrix), vector);
        double[] nextPrecursors = new double[groups];
        System.arraycopy(next, 1, nextPrecursors, 0, groups);
        return new State(next[0], nextPrecursors);
    }

    public record State(double neutronPopulation, double[] precursors) {
        public State {
            precursors = precursors.clone();
        }

        public double[] precursors() {
            return precursors.clone();
        }
    }
}
