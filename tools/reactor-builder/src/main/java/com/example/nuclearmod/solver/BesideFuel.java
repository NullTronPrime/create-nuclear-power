package com.example.nuclearmod.solver;

public record BesideFuel(double d1, double d2, double s12, double sa1, double sa2, double nsf1, double nsf2,
                         double jump1, double jump2) {

    BesideFuel part(double share) {
        return new BesideFuel(part(d1, share), part(d2, share), part(s12, share), part(sa1, share), part(sa2, share),
                part(nsf1, share), part(nsf2, share), part(jump1, share), part(jump2, share));
    }

    private static double part(double factor, double share) {
        return 1 + (factor - 1) * share;
    }

    Material change(Material fuel, double sides) {
        return new Material(fuel.name(), fuel.d1() * Math.pow(d1, sides), fuel.d2() * Math.pow(d2, sides),
                fuel.s12() * Math.pow(s12, sides), fuel.sa1() * Math.pow(sa1, sides), fuel.sa2() * Math.pow(sa2, sides),
                fuel.nsf1() * Math.pow(nsf1, sides), fuel.nsf2() * Math.pow(nsf2, sides),
                fuel.sf1() * Math.pow(nsf1, sides), fuel.sf2() * Math.pow(nsf2, sides), fuel.beside());
    }
}
