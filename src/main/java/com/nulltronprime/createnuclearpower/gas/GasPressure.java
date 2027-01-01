package com.nulltronprime.createnuclearpower.gas;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Map;

public final class GasPressure {

    public static final int VOLUME_PER_BLOCK_DM3 = 50;
    private static final double GAS_CONSTANT = 8.314462618;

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
            Map.entry(id("uranium_hexafluoride_gas"), "UF6"),
            Map.entry(id("water_vapor_gas"), "H2O"),
            Map.entry(id("distilled_water_gas"), "H2O"),
            Map.entry(id("sulfuric_acid_gas"), "H2SO4"),
            Map.entry(id("nitric_acid_gas"), "HNO3"),
            Map.entry(id("lava_gas"), "SiO2")
    );

    private GasPressure() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID, path);
    }

    public static double getMolarMass(FluidStack stack) {
        return stack.isEmpty() ? 0 : getMolarMass(stack.getFluid());
    }

    public static double getMolarMass(Fluid fluid) {
        String formula = FORMULAS.get(BuiltInRegistries.FLUID.getKey(fluid));
        return formula == null ? molarMass("N2") : molarMass(formula);
    }

    public static double getMolarHeatCapacity(FluidStack stack) {
        return stack.isEmpty() ? 0.0 : getMolarHeatCapacity(stack.getFluid());
    }

    public static double getMolarHeatCapacity(Fluid fluid) {
        String formula = FORMULAS.get(BuiltInRegistries.FLUID.getKey(fluid));
        if (formula == null)
            return 2.5 * GAS_CONSTANT;
        int atoms = atomCount(formula);
        if (atoms <= 1)
            return 1.5 * GAS_CONSTANT;
        if (atoms == 2)
            return 2.5 * GAS_CONSTANT;
        return 3.0 * GAS_CONSTANT;
    }

    public static String formatPressureKpa(double pressureKpa) {
        if (!Double.isFinite(pressureKpa))
            return Double.toString(pressureKpa);
        if (pressureKpa == 0.0)
            return "0";
        BigDecimal rounded = BigDecimal.valueOf(pressureKpa)
                .round(new MathContext(4, RoundingMode.HALF_UP))
                .stripTrailingZeros();
        return rounded.toString().replace("E+", "e").replace("E-", "e-");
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

    private static int atomCount(String formula) {
        int total = 0;
        int index = 0;
        while (index < formula.length()) {
            char first = formula.charAt(index);
            if (!Character.isUpperCase(first))
                throw new IllegalArgumentException("Invalid formula: " + formula);

            index++;
            while (index < formula.length() && Character.isLowerCase(formula.charAt(index)))
                index++;
            int count = 0;
            while (index < formula.length() && Character.isDigit(formula.charAt(index))) {
                count = count * 10 + Character.digit(formula.charAt(index), 10);
                index++;
            }
            total += count == 0 ? 1 : count;
        }
        return total;
    }
}
