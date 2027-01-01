package com.nulltronprime.createnuclearpower.gas;

import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Map;

public final class FluidThermal {

    public static final double DEFAULT_SPECIFIC_HEAT_J_PER_KG_K = 4184.0;
    public static final double DEFAULT_LIQUID_CONDUCTIVITY_W_PER_METER_K = 0.606;
    public static final double DEFAULT_GAS_CONDUCTIVITY_W_PER_METER_K = 0.0258;
    private static final double MB_TO_CUBIC_METRES = 1.0e-6;
    private static final Map<ResourceLocation, Double> SPECIFIC_HEATS = Map.ofEntries(
            Map.entry(ResourceLocation.withDefaultNamespace("water"), 4184.0),
            Map.entry(ResourceLocation.withDefaultNamespace("lava"), 1000.0),
            Map.entry(id("distilled_water"), 4184.0),
            Map.entry(id("sulfuric_acid"), 1380.0),
            Map.entry(id("nitric_acid"), 1720.0),
            Map.entry(id("liquid_fluorine"), 1680.0),
            Map.entry(id("liquid_hydrogen"), 9700.0),
            Map.entry(id("liquid_nitrogen"), 2040.0),
            Map.entry(id("liquid_nitrogen_dioxide"), 1400.0),
            Map.entry(id("liquid_uranium_hexafluoride"), 400.0),
            Map.entry(id("liquid_helium"), 4480.0),
            Map.entry(id("liquid_ammonia"), 4700.0),
            Map.entry(id("liquid_nitrogen_monoxide"), 1400.0),
            Map.entry(id("liquid_oxygen"), 1700.0),
            Map.entry(id("liquid_hydrogen_fluoride"), 2500.0),
            Map.entry(id("liquid_sulfur_dioxide"), 1350.0),
            Map.entry(id("liquid_sulfur_trioxide"), 1300.0)
    );
    private static final Map<ResourceLocation, Double> GAS_CONDUCTIVITIES = Map.ofEntries(
            Map.entry(ResourceLocation.fromNamespaceAndPath("create_nuclear_power", "fluorine_gas"), 0.0277),
            Map.entry(ResourceLocation.fromNamespaceAndPath("create_nuclear_power", "hydrogen_gas"), 0.1805),
            Map.entry(ResourceLocation.fromNamespaceAndPath("create_nuclear_power", "nitrogen_gas"), 0.0258),
            Map.entry(ResourceLocation.fromNamespaceAndPath("create_nuclear_power", "nitrogen_dioxide_gas"), 0.0330),
            Map.entry(ResourceLocation.fromNamespaceAndPath("create_nuclear_power", "uranium_hexafluoride_gas"), 0.0130),
            Map.entry(ResourceLocation.fromNamespaceAndPath("create_nuclear_power", "helium_gas"), 0.1513),
            Map.entry(ResourceLocation.fromNamespaceAndPath("create_nuclear_power", "ammonia_gas"), 0.0245),
            Map.entry(ResourceLocation.fromNamespaceAndPath("create_nuclear_power", "nitrogen_monoxide_gas"), 0.0258),
            Map.entry(ResourceLocation.fromNamespaceAndPath("create_nuclear_power", "oxygen_gas"), 0.0263),
            Map.entry(ResourceLocation.fromNamespaceAndPath("create_nuclear_power", "hydrogen_fluoride_gas"), 0.0280),
            Map.entry(ResourceLocation.fromNamespaceAndPath("create_nuclear_power", "sulfur_dioxide_gas"), 0.0086),
            Map.entry(ResourceLocation.fromNamespaceAndPath("create_nuclear_power", "sulfur_trioxide_gas"), 0.0120),
            Map.entry(id("water_vapor_gas"), 0.0248),
            Map.entry(id("distilled_water_gas"), 0.0248),
            Map.entry(id("sulfuric_acid_gas"), 0.0180),
            Map.entry(id("nitric_acid_gas"), 0.0200),
            Map.entry(id("lava_gas"), 0.0300)
    );
    private static final Map<ResourceLocation, Double> LIQUID_CONDUCTIVITIES = Map.ofEntries(
            Map.entry(ResourceLocation.withDefaultNamespace("water"), 0.606),
            Map.entry(ResourceLocation.withDefaultNamespace("lava"), 1.0),
            Map.entry(id("distilled_water"), 0.606),
            Map.entry(id("sulfuric_acid"), 0.26),
            Map.entry(id("nitric_acid"), 0.45),
            Map.entry(id("liquid_fluorine"), 0.14),
            Map.entry(id("liquid_hydrogen"), 0.10),
            Map.entry(id("liquid_nitrogen"), 0.14),
            Map.entry(id("liquid_nitrogen_dioxide"), 0.15),
            Map.entry(id("liquid_uranium_hexafluoride"), 0.10),
            Map.entry(id("liquid_helium"), 0.025),
            Map.entry(id("liquid_ammonia"), 0.50),
            Map.entry(id("liquid_nitrogen_monoxide"), 0.15),
            Map.entry(id("liquid_oxygen"), 0.15),
            Map.entry(id("liquid_hydrogen_fluoride"), 0.40),
            Map.entry(id("liquid_sulfur_dioxide"), 0.20),
            Map.entry(id("liquid_sulfur_trioxide"), 0.20)
    );

    private FluidThermal() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("create_nuclear_power", path);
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

    public static double thermalConductivityWPerMeterK(FluidStack stack) {
        if (stack.isEmpty())
            return 0.0;
        return thermalConductivityWPerMeterK(stack.getFluid(), ModFluidTags.isGas(stack));
    }

    public static double thermalConductivityWPerMeterK(Fluid fluid, boolean gas) {
        ResourceLocation id = BuiltInRegistries.FLUID.getKey(fluid);
        if (gas)
            return GAS_CONDUCTIVITIES.getOrDefault(id, DEFAULT_GAS_CONDUCTIVITY_W_PER_METER_K);
        return LIQUID_CONDUCTIVITIES.getOrDefault(id, DEFAULT_LIQUID_CONDUCTIVITY_W_PER_METER_K);
    }

    public static double relativeThermalConductivity(FluidStack stack) {
        if (stack.isEmpty())
            return 1.0;
        boolean gas = ModFluidTags.isGas(stack);
        double reference = gas ? DEFAULT_GAS_CONDUCTIVITY_W_PER_METER_K
                : DEFAULT_LIQUID_CONDUCTIVITY_W_PER_METER_K;
        return Math.max(0.01, thermalConductivityWPerMeterK(stack) / reference);
    }
}
