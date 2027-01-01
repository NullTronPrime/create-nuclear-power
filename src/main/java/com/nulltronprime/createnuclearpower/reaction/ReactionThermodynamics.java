package com.nulltronprime.createnuclearpower.reaction;

import com.nulltronprime.createnuclearpower.gas.GasThermal;
import net.neoforged.neoforge.fluids.FluidStack;

public final class ReactionThermodynamics {

    public static final double GAS_CONSTANT = 8.314462618;
    public static final double STANDARD_PRESSURE_KPA = 100.0;
    public static final double FLUID_MB_PER_MOL = 1000.0;
    public static final double MINIMUM_GAS_AMOUNT_MB = 1.0;
    private static final double MAX_EXPONENT = 700.0;

    private ReactionThermodynamics() {
    }

    public static double standardGibbsKj(ReactionChamberRecipe recipe, double temperatureK) {
        if (!recipe.hasThermodynamicData())
            return 0.0;
        double temperature = Math.max(1.0, temperatureK);
        return recipe.getReactionEnthalpyKjPerBatch()
                - temperature * recipe.getReactionEntropyJPerBatchK() / 1000.0;
    }

    public static double standardTransitionTemperatureK(ReactionChamberRecipe recipe) {
        if (!recipe.hasThermodynamicData())
            return Double.NaN;
        double entropy = recipe.getReactionEntropyJPerBatchK();
        if (Math.abs(entropy) <= 1.0e-12)
            return Double.NaN;
        double transition = recipe.getReactionEnthalpyKjPerBatch() * 1000.0 / entropy;
        return transition > 0.0 ? transition : Double.NaN;
    }

    public static double standardForwardFactor(ReactionChamberRecipe recipe, double temperatureK) {
        if (!recipe.hasThermodynamicData())
            return 1.0;
        if (recipe.requiresExternalWork())
            return 1.0;
        return forwardFactor(standardGibbsKj(recipe, temperatureK), temperatureK);
    }

    public static double forwardFactor(ReactionChamberRecipe recipe, FluidStack[] gases,
                                       long headspaceMb, double temperatureK) {
        if (!recipe.hasThermodynamicData())
            return 1.0;
        if (recipe.requiresExternalWork())
            return 1.0;
        double logQuotient = logReactionQuotient(recipe, gases, headspaceMb, temperatureK);
        if (!Double.isFinite(logQuotient))
            return 0.0;
        double gibbsJ = standardGibbsKj(recipe, temperatureK) * 1000.0
                + GAS_CONSTANT * Math.max(1.0, temperatureK) * logQuotient;
        return forwardFactor(gibbsJ / 1000.0, temperatureK);
    }

    private static double forwardFactor(double gibbsKj, double temperatureK) {
        double temperature = Math.max(1.0, temperatureK);
        double gibbsJ = gibbsKj * 1000.0;
        if (gibbsJ >= 0.0)
            return 0.0;
        double exponent = Math.max(-MAX_EXPONENT, gibbsJ / (GAS_CONSTANT * temperature));
        return 1.0 - Math.exp(exponent);
    }

    public static double logReactionQuotient(ReactionChamberRecipe recipe, FluidStack[] gases,
                                             long headspaceMb, double temperatureK) {
        if (!recipe.hasThermodynamicData())
            return Double.NaN;
        boolean hasGas = false;
        for (FluidStack product : recipe.getFluidOutputs())
            hasGas |= ReactionKinetics.isGas(product);
        for (ReactionChamberRecipe.FluidInput input : recipe.getFluidInputs())
            hasGas |= ReactionKinetics.isGas(input.fluid());
        if (!hasGas)
            return 0.0;
        if (headspaceMb <= 0L)
            return Double.NaN;
        double logQuotient = 0.0;
        for (FluidStack product : recipe.getFluidOutputs()) {
            if (!ReactionKinetics.isGas(product))
                continue;
            double coefficient = product.getAmount() / FLUID_MB_PER_MOL;
            logQuotient += coefficient * logGasActivity(product, gases, headspaceMb, temperatureK);
        }
        for (ReactionChamberRecipe.FluidInput input : recipe.getFluidInputs()) {
            if (!ReactionKinetics.isGas(input.fluid()))
                continue;
            double coefficient = input.fluid().getAmount() / FLUID_MB_PER_MOL;
            logQuotient -= coefficient * logGasActivity(input.fluid(), gases, headspaceMb, temperatureK);
        }
        return logQuotient;
    }

    private static double logGasActivity(FluidStack requirement, FluidStack[] gases,
                                         long headspaceMb, double temperatureK) {
        double effectiveAmountMb = 0.0;
        for (FluidStack gas : gases) {
            if (!gas.isEmpty() && ReactionKinetics.isGas(gas) && GasThermal.sameGas(gas, requirement))
                effectiveAmountMb += GasThermal.effectiveAmountMb(gas);
        }
        double minimumEffective = GasThermal.effectiveAmountMb(MINIMUM_GAS_AMOUNT_MB, temperatureK);
        double partialPressureKpa = Math.max(effectiveAmountMb, minimumEffective) / headspaceMb;
        double activity = Math.max(partialPressureKpa / STANDARD_PRESSURE_KPA, 1.0e-300);
        return Math.log(activity);
    }

    public static double reactionHeatJ(ReactionChamberRecipe recipe, double extent) {
        if (!recipe.hasThermodynamicData() || recipe.requiresExternalWork() || extent == 0.0)
            return 0.0;
        return -recipe.getReactionEnthalpyKjPerBatch() * 1000.0 * extent;
    }
}
