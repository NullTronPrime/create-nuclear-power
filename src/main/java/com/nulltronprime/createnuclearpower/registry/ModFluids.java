package com.nulltronprime.createnuclearpower.registry;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModFluids {

    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(net.minecraft.core.registries.Registries.FLUID, CreateNuclearPower.MOD_ID);

    public static DeferredHolder<Fluid, BaseFlowingFluid> FLUORINE_GAS;
    public static DeferredHolder<Fluid, BaseFlowingFluid> FLUORINE_GAS_FLOWING;
    public static DeferredHolder<Fluid, BaseFlowingFluid> HYDROGEN_GAS;
    public static DeferredHolder<Fluid, BaseFlowingFluid> HYDROGEN_GAS_FLOWING;
    public static DeferredHolder<Fluid, BaseFlowingFluid> NITROGEN_GAS;
    public static DeferredHolder<Fluid, BaseFlowingFluid> NITROGEN_GAS_FLOWING;
    public static DeferredHolder<Fluid, BaseFlowingFluid> NITROGEN_DIOXIDE_GAS;
    public static DeferredHolder<Fluid, BaseFlowingFluid> NITROGEN_DIOXIDE_GAS_FLOWING;
    public static DeferredHolder<Fluid, BaseFlowingFluid> URANIUM_HEXAFLUORIDE_GAS;
    public static DeferredHolder<Fluid, BaseFlowingFluid> URANIUM_HEXAFLUORIDE_GAS_FLOWING;

    static {
        FLUORINE_GAS = registerGasPair("fluorine_gas", ModFluidTypes.FLUORINE_GAS,
                () -> ModItems.FLUORINE_GAS_BUCKET.get());
        FLUORINE_GAS_FLOWING = FLUORINE_GAS; // not used, same as source

        HYDROGEN_GAS = registerGasPair("hydrogen_gas", ModFluidTypes.HYDROGEN_GAS,
                () -> ModItems.HYDROGEN_GAS_BUCKET.get());
        HYDROGEN_GAS_FLOWING = HYDROGEN_GAS;

        NITROGEN_GAS = registerGasPair("nitrogen_gas", ModFluidTypes.NITROGEN_GAS,
                () -> ModItems.NITROGEN_GAS_BUCKET.get());
        NITROGEN_GAS_FLOWING = NITROGEN_GAS;

        NITROGEN_DIOXIDE_GAS = registerGasPair("nitrogen_dioxide_gas", ModFluidTypes.NITROGEN_DIOXIDE_GAS,
                () -> ModItems.NITROGEN_DIOXIDE_GAS_BUCKET.get());
        NITROGEN_DIOXIDE_GAS_FLOWING = NITROGEN_DIOXIDE_GAS;

        URANIUM_HEXAFLUORIDE_GAS = registerGasPair("uranium_hexafluoride_gas",
                ModFluidTypes.URANIUM_HEXAFLUORIDE_GAS,
                () -> ModItems.URANIUM_HEXAFLUORIDE_GAS_BUCKET.get());
        URANIUM_HEXAFLUORIDE_GAS_FLOWING = URANIUM_HEXAFLUORIDE_GAS;
    }

    private static DeferredHolder<Fluid, BaseFlowingFluid> registerGasPair(
            String name,
            Supplier<? extends FluidType> type,
            Supplier<? extends Item> bucket) {
        DeferredHolder<Fluid, BaseFlowingFluid>[] ref = new DeferredHolder[1];
        ref[0] = FLUIDS.register(name, () -> new BaseFlowingFluid.Source(
                new BaseFlowingFluid.Properties(type, ref[0], ref[0])
                        .bucket(bucket)
                        .tickRate(5)
                        .slopeFindDistance(0)
                        .levelDecreasePerBlock(0)
                        .explosionResistance(0)
        ));
        return ref[0];
    }
}
