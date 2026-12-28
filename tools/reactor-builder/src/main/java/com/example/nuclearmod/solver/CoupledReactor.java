package com.example.nuclearmod.solver;

public final class CoupledReactor {

    private final CoupledCore core;
    private final ReactivityFeedback feedback;
    private final double referencePowerWatts;
    private final double coolantFlowKgPerS;
    private final double inletTemperatureC;
    private PointKinetics.State kinetics;
    private double powerWatts;

    public CoupledReactor(CoupledCore core,
                          double initialPowerWatts,
                         double coolantFlowKgPerS,
                         double inletTemperatureC,
                         ReactivityFeedback feedback) {
        if (!(coolantFlowKgPerS > 0.0)) {
            throw new IllegalArgumentException("coolant flow must be positive");
        }
        if (feedback == null) {
            throw new IllegalArgumentException("feedback must not be null");
        }
        this.core = core;
        this.referencePowerWatts = initialPowerWatts;
        this.powerWatts = initialPowerWatts;
        this.coolantFlowKgPerS = coolantFlowKgPerS;
        this.inletTemperatureC = inletTemperatureC;
        this.feedback = feedback;
        this.kinetics = PointKinetics.steadyState(1.0, core.delayedFractions());
    }

    public StepResult step(double externalReactivity, double seconds, int depletionSteps) {
        Solution solution = core.solve(powerWatts, coolantFlowKgPerS, inletTemperatureC);
        ThermalHydraulics.Result thermal = core.lastThermal();
        double coreReactivity = (solution.k() - 1.0) / solution.k();
        double feedbackReactivity = feedback.reactivity(
                thermal.averageFuelTemperatureC(),
                thermal.averageCoolantOutletC(),
                thermal.averageVoidFraction());
        double totalReactivity = coreReactivity + feedbackReactivity + externalReactivity;
        double[] delayedFractions = core.delayedFractions();
        kinetics = PointKinetics.advance(kinetics, totalReactivity, seconds, delayedFractions);
        double oldPower = powerWatts;
        powerWatts = Math.max(referencePowerWatts * kinetics.neutronPopulation(), 1.0);
        core.advanceFuel(oldPower, seconds, depletionSteps);
        core.advanceXenon(oldPower, seconds);
        return new StepResult(solution.k(), coreReactivity, feedbackReactivity,
                totalReactivity, powerWatts,
                thermal.maxFuelCenterC(), thermal.averageFuelTemperatureC(),
                thermal.averageCoolantOutletC(), thermal.averageVoidFraction(),
                kinetics.neutronPopulation(), kinetics.precursors());
    }

    public CoupledCore core() {
        return core;
    }

    public PointKinetics.State kinetics() {
        return kinetics;
    }

    public double powerWatts() {
        return powerWatts;
    }

    public record StepResult(
            double kEff,
            double coreReactivity,
            double feedbackReactivity,
            double totalReactivity,
            double powerWatts,
            double maxFuelCenterTemperatureC,
            double averageFuelTemperatureC,
            double averageCoolantOutletTemperatureC,
            double averageVoidFraction,
            double neutronPopulation,
            double[] precursors) {
    }
}
