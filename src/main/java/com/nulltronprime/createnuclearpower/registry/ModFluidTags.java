package com.nulltronprime.createnuclearpower.registry;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

public class ModFluidTags {

    public static final TagKey<Fluid> GASES = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID, "gases"));

    public static boolean isGas(FluidStack stack) {
        return !stack.isEmpty() && isGas(stack.getFluid());
    }

    public static boolean isGas(Fluid fluid) {
        return fluid.builtInRegistryHolder().is(GASES) || fluid.getFluidType().getDensity() < 0;
    }
}
