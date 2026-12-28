package com.example.nuclearmod.solver;

public record DiscontinuityFactors(
        double fastXMin,
        double fastXMax,
        double fastYMin,
        double fastYMax,
        double fastZMin,
        double fastZMax,
        double thermalXMin,
        double thermalXMax,
        double thermalYMin,
        double thermalYMax,
        double thermalZMin,
        double thermalZMax) {

    public static final DiscontinuityFactors UNIT = new DiscontinuityFactors(
            1.0, 1.0, 1.0, 1.0, 1.0, 1.0,
            1.0, 1.0, 1.0, 1.0, 1.0, 1.0);

    public DiscontinuityFactors {
        double[] values = {
                fastXMin, fastXMax, fastYMin, fastYMax, fastZMin, fastZMax,
                thermalXMin, thermalXMax, thermalYMin, thermalYMax, thermalZMin, thermalZMax
        };
        for (double value : values) {
            if (!(value > 0.0) || !Double.isFinite(value)) {
                throw new IllegalArgumentException(
                        "Discontinuity factors must be positive and finite");
            }
        }
    }

    public static DiscontinuityFactors uniform(double fast, double thermal) {
        return new DiscontinuityFactors(fast, fast, fast, fast, fast, fast,
                thermal, thermal, thermal, thermal, thermal, thermal);
    }

    public double fast(int side) {
        return switch (side) {
            case 0 -> fastXMin;
            case 1 -> fastXMax;
            case 2 -> fastYMin;
            case 3 -> fastYMax;
            case 4 -> fastZMin;
            case 5 -> fastZMax;
            default -> throw new IllegalArgumentException("Side must be between 0 and 5");
        };
    }

    public double thermal(int side) {
        return switch (side) {
            case 0 -> thermalXMin;
            case 1 -> thermalXMax;
            case 2 -> thermalYMin;
            case 3 -> thermalYMax;
            case 4 -> thermalZMin;
            case 5 -> thermalZMax;
            default -> throw new IllegalArgumentException("Side must be between 0 and 5");
        };
    }

    public boolean isUnit() {
        return fastXMin == 1.0 && fastXMax == 1.0 && fastYMin == 1.0
                && fastYMax == 1.0 && fastZMin == 1.0 && fastZMax == 1.0
                && thermalXMin == 1.0 && thermalXMax == 1.0 && thermalYMin == 1.0
                && thermalYMax == 1.0 && thermalZMin == 1.0 && thermalZMax == 1.0;
    }
}
