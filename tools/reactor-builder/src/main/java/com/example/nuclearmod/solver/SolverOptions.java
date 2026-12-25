package com.example.nuclearmod.solver;

public record SolverOptions(
        Method method,
        double kTolerance,
        double sourceTolerance,
        int maxOuter,
        FaceAveraging faceAveraging) {

    public enum Method {
        PLAIN,
        FAST
    }

    public static final SolverOptions FAST = new SolverOptions(
            Method.FAST, 1.0e-7, 1.0e-6, 500, FaceAveraging.HARMONIC);

    public static final SolverOptions PLAIN = new SolverOptions(
            Method.PLAIN, 1.0e-7, 1.0e-5, 5000, FaceAveraging.HARMONIC);

    public SolverOptions {
        if (method == null) {
            throw new IllegalArgumentException("method must not be null");
        }
        if (faceAveraging == null) {
            throw new IllegalArgumentException("faceAveraging must not be null");
        }
        if (!(kTolerance > 0.0) || !(sourceTolerance > 0.0)) {
            throw new IllegalArgumentException("Tolerances must be positive");
        }
        if (maxOuter < 1) {
            throw new IllegalArgumentException("maxOuter must be positive");
        }
    }

    public SolverOptions(Method method, double kTolerance, double sourceTolerance, int maxOuter) {
        this(method, kTolerance, sourceTolerance, maxOuter, FaceAveraging.HARMONIC);
    }

    public SolverOptions withTolerances(double kTolerance, double sourceTolerance) {
        return new SolverOptions(method, kTolerance, sourceTolerance, maxOuter, faceAveraging);
    }

    public SolverOptions withMaxOuter(int maxOuter) {
        return new SolverOptions(method, kTolerance, sourceTolerance, maxOuter, faceAveraging);
    }

    public SolverOptions withFaceAveraging(FaceAveraging faceAveraging) {
        return new SolverOptions(method, kTolerance, sourceTolerance, maxOuter, faceAveraging);
    }

    public SolverOptions withMethod(Method method) {
        return new SolverOptions(method, kTolerance, sourceTolerance, maxOuter, faceAveraging);
    }
}
