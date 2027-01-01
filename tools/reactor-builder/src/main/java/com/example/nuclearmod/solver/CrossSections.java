package com.example.nuclearmod.solver;

public interface CrossSections {
    record Condition(double fuelTemperature, double waterTemperature, double waterDensity, double boron,
                     double burnup, double rod) {
    }

    Material at(Condition condition);

    default boolean covers(Condition condition) {
        return true;
    }
}
