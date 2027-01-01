package com.nulltronprime.createnuclearpower.phase;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class PhaseTable {

    public record Pair(ResourceLocation liquid, ResourceLocation gas, double temperatureK,
                       double latentHeatJPerMol) {
    }

    public record Transition(ResourceLocation id, FluidStack input, FluidStack output,
                             double temperatureK, boolean vaporization) {
    }

    public record Freeze(ResourceLocation liquid, Item solid, double temperatureK) {
    }

    public record FreezeTransition(ResourceLocation id, FluidStack input, ItemStack output, double temperatureK) {
    }

    public record MeltingTransition(ResourceLocation id, ItemStack input, FluidStack output, double temperatureK) {
    }

    public static final List<String> NEW_GASES = List.of(
            "water_vapor_gas",
            "distilled_water_gas",
            "sulfuric_acid_gas",
            "nitric_acid_gas",
            "lava_gas"
    );

    public static final List<String> NEW_LIQUIDS = List.of(
            "liquid_fluorine",
            "liquid_hydrogen",
            "liquid_nitrogen",
            "liquid_nitrogen_dioxide",
            "liquid_uranium_hexafluoride",
            "liquid_helium",
            "liquid_ammonia",
            "liquid_nitrogen_monoxide",
            "liquid_oxygen",
            "liquid_hydrogen_fluoride",
            "liquid_sulfur_dioxide",
            "liquid_sulfur_trioxide"
    );

    public static final List<Pair> PAIRS = List.of(
            pair(minecraft("water"), mod("water_vapor_gas"), 373.15, 40650.0),
            pair(mod("distilled_water"), mod("distilled_water_gas"), 373.15, 40650.0),
            pair(mod("sulfuric_acid"), mod("sulfuric_acid_gas"), 610.15, 55000.0),
            pair(mod("nitric_acid"), mod("nitric_acid_gas"), 356.15, 39000.0),
            pair(minecraft("lava"), mod("lava_gas"), 2773.15, 600000.0),
            pair(mod("liquid_fluorine"), mod("fluorine_gas"), 85.05, 6620.0),
            pair(mod("liquid_hydrogen"), mod("hydrogen_gas"), 20.28, 904.0),
            pair(mod("liquid_nitrogen"), mod("nitrogen_gas"), 77.36, 5560.0),
            pair(mod("liquid_nitrogen_dioxide"), mod("nitrogen_dioxide_gas"), 294.35, 33000.0),
            pair(mod("liquid_uranium_hexafluoride"), mod("uranium_hexafluoride_gas"), 283.15, 30000.0),
            pair(mod("liquid_helium"), mod("helium_gas"), 4.25, 83.0),
            pair(mod("liquid_ammonia"), mod("ammonia_gas"), 239.85, 23350.0),
            pair(mod("liquid_nitrogen_monoxide"), mod("nitrogen_monoxide_gas"), 121.45, 13830.0),
            pair(mod("liquid_oxygen"), mod("oxygen_gas"), 90.19, 6820.0),
            pair(mod("liquid_hydrogen_fluoride"), mod("hydrogen_fluoride_gas"), 292.65, 30000.0),
            pair(mod("liquid_sulfur_dioxide"), mod("sulfur_dioxide_gas"), 263.15, 24940.0),
            pair(mod("liquid_sulfur_trioxide"), mod("sulfur_trioxide_gas"), 278.15, 40000.0)
    );

    public static final List<Freeze> FREEZING = List.of(
            new Freeze(minecraft("water"), Items.ICE, 273.15),
            new Freeze(mod("distilled_water"), Items.PACKED_ICE, 273.15),
            new Freeze(minecraft("lava"), Items.OBSIDIAN, 1000.0)
    );

    public static final double REFERENCE_PRESSURE_KPA = 2.0;
    public static final double MIN_PRESSURE_KPA = 0.5;
    public static final double MAX_PRESSURE_KPA = 8.0;
    private static final double GAS_CONSTANT = 8.314462618;

    private PhaseTable() {
    }

    private static Pair pair(ResourceLocation liquid, ResourceLocation gas, double temperatureK,
                             double latentHeatJPerMol) {
        return new Pair(liquid, gas, temperatureK, latentHeatJPerMol);
    }

    private static ResourceLocation minecraft(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }

    private static ResourceLocation mod(String path) {
        return ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID, path);
    }

    public static Optional<Fluid> transition(FluidStack stack, double temperatureK) {
        return transition(stack, temperatureK, REFERENCE_PRESSURE_KPA);
    }

    public static Optional<Fluid> transition(FluidStack stack, double temperatureK, double pressureKpa) {
        if (stack.isEmpty())
            return Optional.empty();
        for (Pair pair : PAIRS) {
            double transition = transitionTemperatureK(pair, pressureKpa);
            if (stack.getFluid() == fluid(pair.liquid) && temperatureK >= transition)
                return Optional.of(fluid(pair.gas));
            if (stack.getFluid() == fluid(pair.gas) && temperatureK < transition)
                return Optional.of(fluid(pair.liquid));
        }
        return Optional.empty();
    }

    public static double transitionTemperatureK(Pair pair, double pressureKpa) {
        double pressure = pressureKpa > 0.0
                ? Math.max(MIN_PRESSURE_KPA, Math.min(MAX_PRESSURE_KPA, pressureKpa))
                : REFERENCE_PRESSURE_KPA;
        double exponent = GAS_CONSTANT / pair.latentHeatJPerMol * Math.log(pressure / REFERENCE_PRESSURE_KPA);
        return 1.0 / (1.0 / pair.temperatureK - exponent);
    }

    public static Optional<Freeze> freezing(FluidStack stack, double temperatureK) {
        if (stack.isEmpty())
            return Optional.empty();
        for (Freeze freeze : FREEZING) {
            if (stack.getFluid() == fluid(freeze.liquid) && temperatureK <= freeze.temperatureK)
                return Optional.of(freeze);
        }
        return Optional.empty();
    }

    public static Optional<Freeze> melting(ItemStack stack, double temperatureK) {
        if (stack.isEmpty())
            return Optional.empty();
        for (Freeze freeze : FREEZING) {
            if (stack.is(freeze.solid) && temperatureK > freeze.temperatureK)
                return Optional.of(freeze);
        }
        return Optional.empty();
    }

    public static boolean isSolidPhaseItem(ItemStack stack) {
        if (stack.isEmpty())
            return false;
        for (Freeze freeze : FREEZING) {
            if (stack.is(freeze.solid))
                return true;
        }
        return false;
    }

    public static List<Transition> transitions() {
        List<Transition> transitions = new ArrayList<>();
        for (Pair pair : PAIRS) {
            Fluid liquid = fluid(pair.liquid);
            Fluid gas = fluid(pair.gas);
            transitions.add(new Transition(mod("vaporize_" + pair.liquid.getPath()),
                    new FluidStack(liquid, 1000), new FluidStack(gas, 1000), pair.temperatureK, true));
            transitions.add(new Transition(mod("condense_" + pair.gas.getPath()),
                    new FluidStack(gas, 1000), new FluidStack(liquid, 1000), pair.temperatureK, false));
        }
        return List.copyOf(transitions);
    }

    public static List<FreezeTransition> freezeTransitions() {
        List<FreezeTransition> transitions = new ArrayList<>();
        for (Freeze freeze : FREEZING) {
            transitions.add(new FreezeTransition(mod("freeze_" + freeze.liquid.getPath()),
                    new FluidStack(fluid(freeze.liquid), 1000),
                    new ItemStack(freeze.solid), freeze.temperatureK));
        }
        return List.copyOf(transitions);
    }

    public static List<MeltingTransition> meltingTransitions() {
        List<MeltingTransition> transitions = new ArrayList<>();
        for (Freeze freeze : FREEZING) {
            transitions.add(new MeltingTransition(mod("melt_" + freeze.liquid.getPath()),
                    new ItemStack(freeze.solid), new FluidStack(fluid(freeze.liquid), 1000), freeze.temperatureK));
        }
        return List.copyOf(transitions);
    }

    private static Fluid fluid(ResourceLocation id) {
        return BuiltInRegistries.FLUID.get(id);
    }
}
