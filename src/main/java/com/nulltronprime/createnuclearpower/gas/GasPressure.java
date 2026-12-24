package com.nulltronprime.createnuclearpower.gas;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Map;

public final class GasPressure {

    private static final Map<ResourceLocation, Float> PRESSURE_FACTORS = Map.of(
            id("hydrogen_gas"), 0.5f,
            id("nitrogen_gas"), 1.0f,
            id("fluorine_gas"), 1.3f,
            id("nitrogen_dioxide_gas"), 1.7f,
            id("uranium_hexafluoride_gas"), 4.0f
    );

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
}
