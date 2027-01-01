package com.example.nuclearmod.solver;

public record Material(String name, double d1, double d2, double s12, double sa1, double sa2,
                       double nsf1, double nsf2, double sf1, double sf2, BesideFuel beside) {

    public static final double DEFAULT_NU = 2.43;

    public Material {
        if (!(d1 > 0 && d2 > 0)) {
            throw new IllegalArgumentException(name + ": diffusion coefficients must be positive");
        }
        if (!(s12 >= 0 && sa1 + s12 >= 0 && sa2 >= 0 && nsf1 >= 0 && nsf2 >= 0 && sf1 >= 0 && sf2 >= 0)) {
            throw new IllegalArgumentException(name + ": cross-sections cannot be negative");
        }
    }

    public Material(String name, double d1, double d2, double s12, double sa1, double sa2,
                    double nsf1, double nsf2, double sf1, double sf2) {
        this(name, d1, d2, s12, sa1, sa2, nsf1, nsf2, sf1, sf2, null);
    }

    public static Material withDefaultNu(String name, double d1, double d2, double s12, double sa1, double sa2,
                                         double nsf1, double nsf2) {
        return new Material(name, d1, d2, s12, sa1, sa2, nsf1, nsf2, nsf1 / DEFAULT_NU, nsf2 / DEFAULT_NU);
    }

    Material with(BesideFuel effect) {
        return new Material(name, d1, d2, s12, sa1, sa2, nsf1, nsf2, sf1, sf2, effect);
    }

    public boolean isFissile() {
        return nsf1 > 0 || nsf2 > 0;
    }

    public double kInfinity() {
        return (nsf1 + nsf2 * s12 / sa2) / (sa1 + s12);
    }
}
