package com.nulltronprime.createnuclearpower.gas;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.HashMap;
import java.util.Map;

public final class GasPressure {

    private static final Map<String, Double> ATOMIC_MASSES = Map.ofEntries(
            Map.entry("H", 1.008),
            Map.entry("He", 4.002602),
            Map.entry("N", 14.007),
            Map.entry("O", 15.999),
            Map.entry("F", 18.998403163),
            Map.entry("S", 32.06),
            Map.entry("U", 238.02891)
    );

    private static final Map<ResourceLocation, String> FORMULAS = Map.ofEntries(
            Map.entry(id("hydrogen_gas"), "H2"),
            Map.entry(id("helium_gas"), "He"),
            Map.entry(id("nitrogen_gas"), "N2"),
            Map.entry(id("ammonia_gas"), "NH3"),
            Map.entry(id("nitrogen_monoxide_gas"), "NO"),
            Map.entry(id("oxygen_gas"), "O2"),
            Map.entry(id("fluorine_gas"), "F2"),
            Map.entry(id("nitrogen_dioxide_gas"), "NO2"),
            Map.entry(id("hydrogen_fluoride_gas"), "HF"),
            Map.entry(id("sulfur_dioxide_gas"), "SO2"),
            Map.entry(id("sulfur_trioxide_gas"), "SO3"),
            Map.entry(id("uranium_hexafluoride_gas"), "UF6")
    );

    private static final Map<ResourceLocation, Float> PRESSURE_FACTORS;

    static {
        double reference = molarMass("N2");
        Map<ResourceLocation, Float> factors = new HashMap<>();
        FORMULAS.forEach((id, formula) -> factors.put(id, (float) (molarMass(formula) / reference)));
        PRESSURE_FACTORS = Map.copyOf(factors);
    }

    private GasPressure() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID, path);
    }

    public static float getPressureFactor(FluidStack stack) {
        return stack.isEmpty() ? 1f : getPressureFactor(stack.getFluid());
    }

    public static float getPressureFactor(Fluid fluid) {
        return PRESSURE_FACTORS.getOrDefault(BuiltInRegistries.FLUID.getKey(fluid), 1f);
    }

    public static double getMolarMass(FluidStack stack) {
        return stack.isEmpty() ? 0 : getMolarMass(stack.getFluid());
    }

    public static double getMolarMass(Fluid fluid) {
        String formula = FORMULAS.get(BuiltInRegistries.FLUID.getKey(fluid));
        return formula == null ? molarMass("N2") : molarMass(formula);
    }

    public static double molarMass(String formula) {
        double total = 0;
        int index = 0;
        while (index < formula.length()) {
            char first = formula.charAt(index);
            if (!Character.isUpperCase(first))
                throw new IllegalArgumentException("Invalid formula: " + formula);

            int start = index++;
            while (index < formula.length() && Character.isLowerCase(formula.charAt(index)))
                index++;
            String symbol = formula.substring(start, index);
            Double atomicMass = ATOMIC_MASSES.get(symbol);
            if (atomicMass == null)
                throw new IllegalArgumentException("Unknown element: " + symbol);

            int count = 0;
            while (index < formula.length() && Character.isDigit(formula.charAt(index))) {
                count = count * 10 + Character.digit(formula.charAt(index), 10);
                index++;
            }
            if (count == 0)
                count = 1;

            total += atomicMass * count;
        }
        return total;
    }
}
