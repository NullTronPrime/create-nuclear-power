package com.nulltronprime.createnuclearpower.gas;

import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public final class GasThermal {

    public static final double AMBIENT_TEMPERATURE_K = 298.15;
    public static final double MINIMUM_TEMPERATURE_K = 1.0;
    public static final double MAXIMUM_TEMPERATURE_K = 10000.0;
    public static final double REFERENCE_PRESSURE_KPA = 1.0;
    public static final double CONTAINER_HEAT_CAPACITY_J_PER_K_PER_DM3 = 10.0;
    public static final double GAS_CONTAINER_HEAT_TRANSFER_W_PER_K = 100.0;
    public static final double HEATER_HEAT_TRANSFER_W_PER_K = 2000.0;
    public static final double AMBIENT_HEAT_TRANSFER_W_PER_K_PER_DM3 = 1.0;
    public static final double THERMAL_UPDATE_INTERVAL_SECONDS = 1.0;
    public static final String TEMPERATURE_TAG = "GasTemperature";

    private static final double GAS_CONSTANT = 8.314462618;
    private static final double MOLES_PER_MB = REFERENCE_PRESSURE_KPA * 1000.0 * 0.001
            / (GAS_CONSTANT * AMBIENT_TEMPERATURE_K) / 1000.0;

    private GasThermal() {
    }

    public static double clampTemperature(double temperatureK) {
        if (!Double.isFinite(temperatureK))
            return AMBIENT_TEMPERATURE_K;
        return Math.max(MINIMUM_TEMPERATURE_K, Math.min(MAXIMUM_TEMPERATURE_K, temperatureK));
    }

    public static boolean hasTemperature(FluidStack stack) {
        if (stack.isEmpty())
            return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().contains(TEMPERATURE_TAG, Tag.TAG_DOUBLE);
    }

    public static double getTemperatureK(FluidStack stack) {
        if (stack.isEmpty())
            return AMBIENT_TEMPERATURE_K;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null)
            return AMBIENT_TEMPERATURE_K;
        CompoundTag tag = data.copyTag();
        if (!tag.contains(TEMPERATURE_TAG, Tag.TAG_DOUBLE))
            return AMBIENT_TEMPERATURE_K;
        double temperatureK = tag.getDouble(TEMPERATURE_TAG);
        if (!Double.isFinite(temperatureK) || temperatureK <= 0.0)
            return AMBIENT_TEMPERATURE_K;
        return Math.max(MINIMUM_TEMPERATURE_K, Math.min(MAXIMUM_TEMPERATURE_K, temperatureK));
    }

    public static void setTemperatureK(FluidStack stack, double temperatureK) {
        if (stack.isEmpty())
            return;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = data == null ? new CompoundTag() : data.copyTag();
        tag.putDouble(TEMPERATURE_TAG, clampTemperature(temperatureK));
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static FluidStack withTemperature(FluidStack stack, double temperatureK) {
        FluidStack result = stack.copy();
        setTemperatureK(result, temperatureK);
        return result;
    }

    public static boolean sameGas(FluidStack first, FluidStack second) {
        if (first.isEmpty() || second.isEmpty())
            return false;
        if (!FluidStack.isSameFluid(first, second))
            return false;
        FluidStack strippedFirst = first.copy();
        FluidStack strippedSecond = second.copy();
        stripTemperature(strippedFirst);
        stripTemperature(strippedSecond);
        return FluidStack.isSameFluidSameComponents(strippedFirst, strippedSecond);
    }

    private static void stripTemperature(FluidStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null)
            return;
        CompoundTag tag = data.copyTag();
        tag.remove(TEMPERATURE_TAG);
        if (tag.isEmpty())
            stack.remove(DataComponents.CUSTOM_DATA);
        else
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static double effectiveAmountMb(FluidStack stack) {
        return stack.isEmpty() ? 0.0 : effectiveAmountMb(stack.getAmount(), getTemperatureK(stack));
    }

    public static double effectiveAmountMb(double amountMb, double temperatureK) {
        return amountMb * clampTemperature(temperatureK) / AMBIENT_TEMPERATURE_K;
    }

    public static double pressureKpa(double amountMb, double temperatureK, double volumeMb) {
        if (volumeMb <= 0.0)
            return amountMb > 0.0 ? Double.POSITIVE_INFINITY : 0.0;
        return effectiveAmountMb(amountMb, temperatureK) / volumeMb;
    }

    public static double pressureKpa(FluidStack[] gases, long volumeMb) {
        if (volumeMb <= 0L) {
            for (FluidStack gas : gases) {
                if (!gas.isEmpty())
                    return Double.POSITIVE_INFINITY;
            }
            return 0.0;
        }
        double effectiveAmountMb = 0.0;
        for (FluidStack gas : gases)
            effectiveAmountMb += effectiveAmountMb(gas);
        return effectiveAmountMb / volumeMb;
    }

    public static double mixTemperatureK(double firstAmountMb, double firstTemperatureK,
                                         double secondAmountMb, double secondTemperatureK) {
        double totalAmountMb = firstAmountMb + secondAmountMb;
        if (totalAmountMb <= 0.0)
            return AMBIENT_TEMPERATURE_K;
        return clampTemperature((firstAmountMb * clampTemperature(firstTemperatureK)
                + secondAmountMb * clampTemperature(secondTemperatureK)) / totalAmountMb);
    }

    public static FluidStack mergeGas(FluidStack existing, FluidStack incoming, int amount) {
        if (amount <= 0 || incoming.isEmpty())
            return existing;
        double temperatureK = mixTemperatureK(existing.getAmount(), getTemperatureK(existing),
                amount, getTemperatureK(incoming));
        existing.grow(amount);
        setTemperatureK(existing, temperatureK);
        return existing;
    }

    public static int fillMixing(FluidTank tank, FluidStack resource, IFluidHandler.FluidAction action) {
        if (resource.isEmpty() || !tank.isFluidValid(resource))
            return 0;
        FluidStack stored = tank.getFluid();
        if (stored.isEmpty()) {
            int accepted = Math.min(resource.getAmount(), tank.getCapacity());
            if (accepted <= 0)
                return 0;
            if (action.execute()) {
                FluidStack filled = resource.copyWithAmount(accepted);
                setTemperatureK(filled, getTemperatureK(resource));
                tank.setFluid(filled);
            }
            return accepted;
        }
        if (!sameGas(stored, resource))
            return 0;
        int accepted = Math.min(resource.getAmount(), tank.getCapacity() - stored.getAmount());
        if (accepted <= 0)
            return 0;
        if (action.execute()) {
            FluidStack merged = stored.copy();
            mergeGas(merged, resource, accepted);
            tank.setFluid(merged);
        }
        return accepted;
    }

    public static double heatCapacityJPerK(FluidStack stack) {
        if (stack.isEmpty() || !ModFluidTags.isGas(stack))
            return 0.0;
        return stack.getAmount() * MOLES_PER_MB * GasPressure.getMolarHeatCapacity(stack);
    }

    public static Equalization equalize(FluidStack[] gases, double containerTemperatureK,
                                        double containerHeatCapacityJPerK, double conductanceWPerK,
                                        double intervalSeconds) {
        double containerTemperature = clampTemperature(containerTemperatureK);
        if (!Double.isFinite(containerHeatCapacityJPerK) || containerHeatCapacityJPerK <= 0.0
                || conductanceWPerK <= 0.0 || intervalSeconds <= 0.0)
            return new Equalization(containerTemperature, false);
        boolean gasChanged = false;
        for (FluidStack gas : gases) {
            if (gas.isEmpty() || !ModFluidTags.isGas(gas))
                continue;
            double gasCapacity = heatCapacityJPerK(gas);
            if (gasCapacity <= 0.0)
                continue;
            double gasTemperature = getTemperatureK(gas);
            double combinedCapacity = gasCapacity + containerHeatCapacityJPerK;
            double equilibrium = (gasCapacity * gasTemperature
                    + containerHeatCapacityJPerK * containerTemperature) / combinedCapacity;
            double exponent = -conductanceWPerK * intervalSeconds * combinedCapacity
                    / (gasCapacity * containerHeatCapacityJPerK);
            double alpha = 1.0 - Math.exp(Math.max(-700.0, exponent));
            double nextGasTemperature = gasTemperature + alpha * (equilibrium - gasTemperature);
            double nextContainerTemperature = containerTemperature
                    + alpha * (equilibrium - containerTemperature);
            if (Math.abs(nextGasTemperature - gasTemperature) > 1.0e-9) {
                setTemperatureK(gas, nextGasTemperature);
                gasChanged = true;
            }
            containerTemperature = nextContainerTemperature;
        }
        return new Equalization(containerTemperature, gasChanged);
    }

    public static double relax(double currentTemperatureK, double targetTemperatureK,
                               double heatCapacityJPerK, double conductanceWPerK,
                               double intervalSeconds) {
        if (!Double.isFinite(heatCapacityJPerK) || heatCapacityJPerK <= 0.0
                || conductanceWPerK <= 0.0 || intervalSeconds <= 0.0)
            return currentTemperatureK;
        double exponent = -conductanceWPerK * intervalSeconds / heatCapacityJPerK;
        return targetTemperatureK + (currentTemperatureK - targetTemperatureK)
                * Math.exp(Math.max(-700.0, exponent));
    }

    public record Equalization(double containerTemperatureK, boolean gasChanged) {
    }
}
