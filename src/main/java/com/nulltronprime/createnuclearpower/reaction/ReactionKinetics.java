package com.nulltronprime.createnuclearpower.reaction;

import com.nulltronprime.createnuclearpower.CNPConfig;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import net.neoforged.neoforge.fluids.FluidStack;

public final class ReactionKinetics {

    public static final double REFERENCE_TEMPERATURE_K = 298.15;
    public static final double REFERENCE_PRESSURE_KPA = 101.325;
    public static final double MAX_CONCENTRATION_FACTOR = 4.0;
    public static final double MAX_TEMPERATURE_FACTOR = 64.0;
    public static final double DEFAULT_ACTIVATION_ENERGY_KJ = 50.0;

    private static final double GAS_CONSTANT = 8.314462618;
    private static final double MAX_EXPONENT = 700.0;

    private ReactionKinetics() {
    }

    public static double baseRate(ReactionChamberRecipe recipe) {
        return 1.0 / recipe.getProcessingTime();
    }

    public static double multiplyConcentration(double current, double activity, double order) {
        if (!Double.isFinite(current) || current >= MAX_CONCENTRATION_FACTOR)
            return MAX_CONCENTRATION_FACTOR;
        if (order <= 0.0)
            return current;
        double factor = Math.pow(Math.max(0.0, activity), order);
        if (!Double.isFinite(factor))
            return MAX_CONCENTRATION_FACTOR;
        double result = current * factor;
        if (!Double.isFinite(result) || result >= MAX_CONCENTRATION_FACTOR)
            return MAX_CONCENTRATION_FACTOR;
        return result;
    }

    public static double temperatureFactor(ReactionChamberRecipe recipe, double temperatureK) {
        double temperature = Math.max(1.0, temperatureK);
        double exponent = -recipe.getActivationEnergyKj() * CNPConfig.SERVER.activationEnergyScale.get()
                * 1000.0 / GAS_CONSTANT
                * (1.0 / temperature - 1.0 / REFERENCE_TEMPERATURE_K);
        exponent = Math.max(-MAX_EXPONENT, Math.min(MAX_EXPONENT, exponent));
        return Math.min(MAX_TEMPERATURE_FACTOR, Math.exp(exponent));
    }

    public static double gasOrder(ReactionChamberRecipe recipe) {
        double total = 0.0;
        for (ReactionChamberRecipe.FluidInput input : recipe.getFluidInputs()) {
            if (isGas(input.fluid()))
                total += input.order();
        }
        return total;
    }

    public static boolean hasGasInputs(ReactionChamberRecipe recipe) {
        for (ReactionChamberRecipe.FluidInput input : recipe.getFluidInputs()) {
            if (isGas(input.fluid()))
                return true;
        }
        return false;
    }

    public static double pressureOrder(ReactionChamberRecipe recipe) {
        return gasOrder(recipe);
    }

    public static double pressureFactor(ReactionChamberRecipe recipe, double pressureRatio) {
        double order = pressureOrder(recipe);
        if (order <= 0.0)
            return 1.0;
        if (Double.isInfinite(pressureRatio))
            return Double.POSITIVE_INFINITY;
        return Math.pow(Math.max(0.0, pressureRatio), order);
    }

    public static boolean isGas(FluidStack stack) {
        return ModFluidTags.isGas(stack);
    }

    public static double rate(ReactionChamberRecipe recipe, double concentrationFactor, double temperatureK) {
        return rate(recipe, concentrationFactor, temperatureK, 1.0);
    }

    public static double rate(ReactionChamberRecipe recipe, double concentrationFactor, double temperatureK,
                              double pressureFactor) {
        double capped = Math.min(MAX_CONCENTRATION_FACTOR, Math.max(0.0, concentrationFactor));
        return baseRate(recipe) * capped * temperatureFactor(recipe, temperatureK) * pressureFactor;
    }

    public static double hypotheticalRate(ReactionChamberRecipe recipe, double temperatureK, double pressureKpa) {
        double pressureFactor = pressureFactor(recipe,
                Math.max(0.0, pressureKpa) / REFERENCE_PRESSURE_KPA);
        return rate(recipe, 1.0, temperatureK, pressureFactor)
                * ReactionThermodynamics.standardForwardFactor(recipe, temperatureK);
    }
}
