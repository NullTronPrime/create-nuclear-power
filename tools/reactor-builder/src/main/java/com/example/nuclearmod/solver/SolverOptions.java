package com.example.nuclearmod.solver;

public record SolverOptions(Method method, double kTolerance, double sourceTolerance, int maxOuter) {

    public enum Method {
        PLAIN,
        FAST,
        NODAL
    }

    public static final SolverOptions FAST = new SolverOptions(Method.FAST, 1e-7, 1e-6, 500);
    public static final SolverOptions NODAL = new SolverOptions(Method.NODAL, 1e-7, 1e-6, 500);
    public static final SolverOptions PLAIN = new SolverOptions(Method.PLAIN, 1e-7, 1e-5, 5000);

    public SolverOptions withTolerances(double k, double source) {
        return new SolverOptions(method, k, source, maxOuter);
    }
}
