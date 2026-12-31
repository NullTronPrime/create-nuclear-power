package com.nulltronprime.createnuclearpower.gas;

import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Map;

public final class FluidThermal {

    public static final double DEFAULT_SPECIFIC_HEAT_J_PER_KG_K = 4184.0;
    private static final double MB_TO_CUBIC_METRES = 1.0e-6;
    private static final Map<ResourceLocation, Double> SPECIFIC_HEATS = Map.of(
            ResourceLocation.withDefaultNamespace("water"), 4184.0,
            ResourceLocation.withDefaultNamespace("lava"), 1000.0,
            ResourceLocation.fromNamespaceAndPath("create_nuclear_power", "distilled_water"), 4184.0,
            ResourceLocation.fromNamespaceAndPath("create_nuclear_power", "sulfuric_acid"), 1380.0,
            ResourceLocation.fromNamespaceAndPath("create_nuclear_power", "nitric_acid"), 1720.0
    );

    private FluidThermal() {
    }

    public static double specificHeatJPerKgK(FluidStack stack) {
        return stack.isEmpty() ? 0.0 : specificHeatJPerKgK(stack.getFluid());
    }

    public static double specificHeatJPerKgK(Fluid fluid) {
        return SPECIFIC_HEATS.getOrDefault(BuiltInRegistries.FLUID.getKey(fluid),
                DEFAULT_SPECIFIC_HEAT_J_PER_KG_K);
    }

    public static double liquidHeatCapacityJPerK(FluidStack stack) {
        if (stack.isEmpty() || ModFluidTags.isGas(stack))
            return 0.0;
        double density = Math.max(1.0, stack.getFluid().getFluidType().getDensity());
        return stack.getAmount() * MB_TO_CUBIC_METRES * density * specificHeatJPerKgK(stack);
    }

    public static double liquidHeatCapacityJPerK(FluidStack[] stacks) {
        double total = 0.0;
        for (FluidStack stack : stacks)
            total += liquidHeatCapacityJPerK(stack);
        return total;
    }
}
