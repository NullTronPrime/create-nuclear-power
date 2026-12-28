package com.example.nuclearmod.solver;

public record Material(
        String name,
        double d1,
        double d2,
        double s12,
        double sa1,
        double sa2,
        double nsf1,
        double nsf2,
        double sf1,
        double sf2,
        DiscontinuityFactors discontinuityFactors) {

    public static final double DEFAULT_NU = 2.43;

    public Material {
        if (name == null) {
            name = "";
        }
        if (d1 <= 0.0 || d2 <= 0.0) {
            throw new IllegalArgumentException("Diffusion coefficients must be positive: " + name);
        }
        if (s12 < 0.0 || sa1 < 0.0 || sa2 < 0.0 || nsf1 < 0.0 || nsf2 < 0.0) {
            throw new IllegalArgumentException("Cross sections must not be negative: " + name);
        }
        if (discontinuityFactors == null) {
            throw new IllegalArgumentException("Discontinuity factors must not be null");
        }
    }

    public Material(String name, double d1, double d2, double s12,
                    double sa1, double sa2, double nsf1, double nsf2,
                    double sf1, double sf2) {
        this(name, d1, d2, s12, sa1, sa2, nsf1, nsf2, sf1, sf2,
                DiscontinuityFactors.UNIT);
    }

    public static Material withDefaultNu(
            String name, double d1, double d2, double s12,
            double sa1, double sa2, double nsf1, double nsf2) {
        return new Material(name, d1, d2, s12, sa1, sa2, nsf1, nsf2,
                nsf1 / DEFAULT_NU, nsf2 / DEFAULT_NU);
    }

    public boolean isFissile() {
        return nsf1 > 0.0 || nsf2 > 0.0;
    }

    public Material withDiscontinuityFactors(DiscontinuityFactors factors) {
        return new Material(name, d1, d2, s12, sa1, sa2, nsf1, nsf2,
                sf1, sf2, factors);
    }

    public double kInfinity() {
        double denominator = sa1 + s12;
        if (denominator <= 0.0) {
            return 0.0;
        }
        double thermal = 0.0;
        if (nsf2 > 0.0 && s12 > 0.0) {
            if (sa2 <= 0.0) {
                return Double.POSITIVE_INFINITY;
            }
            thermal = nsf2 * s12 / sa2;
        }
        return (nsf1 + thermal) / denominator;
    }
}
