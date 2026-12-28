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
    public static DeferredHolder<Fluid, BaseFlowingFluid> HELIUM_GAS;
    public static DeferredHolder<Fluid, BaseFlowingFluid> HELIUM_GAS_FLOWING;
    public static DeferredHolder<Fluid, BaseFlowingFluid> AMMONIA_GAS;
    public static DeferredHolder<Fluid, BaseFlowingFluid> AMMONIA_GAS_FLOWING;
    public static DeferredHolder<Fluid, BaseFlowingFluid> NITROGEN_MONOXIDE_GAS;
    public static DeferredHolder<Fluid, BaseFlowingFluid> NITROGEN_MONOXIDE_GAS_FLOWING;
    public static DeferredHolder<Fluid, BaseFlowingFluid> OXYGEN_GAS;
    public static DeferredHolder<Fluid, BaseFlowingFluid> OXYGEN_GAS_FLOWING;
    public static DeferredHolder<Fluid, BaseFlowingFluid> HYDROGEN_FLUORIDE_GAS;
    public static DeferredHolder<Fluid, BaseFlowingFluid> HYDROGEN_FLUORIDE_GAS_FLOWING;
    public static DeferredHolder<Fluid, BaseFlowingFluid> SULFUR_DIOXIDE_GAS;
    public static DeferredHolder<Fluid, BaseFlowingFluid> SULFUR_DIOXIDE_GAS_FLOWING;
    public static DeferredHolder<Fluid, BaseFlowingFluid> SULFUR_TRIOXIDE_GAS;
    public static DeferredHolder<Fluid, BaseFlowingFluid> SULFUR_TRIOXIDE_GAS_FLOWING;
    public static DeferredHolder<Fluid, BaseFlowingFluid> SULFURIC_ACID;
    public static DeferredHolder<Fluid, BaseFlowingFluid> SULFURIC_ACID_FLOWING;
    public static DeferredHolder<Fluid, BaseFlowingFluid> NITRIC_ACID;
    public static DeferredHolder<Fluid, BaseFlowingFluid> NITRIC_ACID_FLOWING;

    static {
        FLUORINE_GAS = registerFluid("fluorine_gas", ModFluidTypes.FLUORINE_GAS,
                () -> ModItems.FLUORINE_GAS_BUCKET.get());
        FLUORINE_GAS_FLOWING = FLUORINE_GAS;

        HYDROGEN_GAS = registerFluid("hydrogen_gas", ModFluidTypes.HYDROGEN_GAS,
                () -> ModItems.HYDROGEN_GAS_BUCKET.get());
        HYDROGEN_GAS_FLOWING = HYDROGEN_GAS;

        NITROGEN_GAS = registerFluid("nitrogen_gas", ModFluidTypes.NITROGEN_GAS,
                () -> ModItems.NITROGEN_GAS_BUCKET.get());
        NITROGEN_GAS_FLOWING = NITROGEN_GAS;

        NITROGEN_DIOXIDE_GAS = registerFluid("nitrogen_dioxide_gas", ModFluidTypes.NITROGEN_DIOXIDE_GAS,
                () -> ModItems.NITROGEN_DIOXIDE_GAS_BUCKET.get());
        NITROGEN_DIOXIDE_GAS_FLOWING = NITROGEN_DIOXIDE_GAS;

        URANIUM_HEXAFLUORIDE_GAS = registerFluid("uranium_hexafluoride_gas",
                ModFluidTypes.URANIUM_HEXAFLUORIDE_GAS,
                () -> ModItems.URANIUM_HEXAFLUORIDE_GAS_BUCKET.get());
        URANIUM_HEXAFLUORIDE_GAS_FLOWING = URANIUM_HEXAFLUORIDE_GAS;

        HELIUM_GAS = registerFluid("helium_gas", ModFluidTypes.HELIUM_GAS,
                () -> ModItems.HELIUM_GAS_BUCKET.get());
        HELIUM_GAS_FLOWING = HELIUM_GAS;

        AMMONIA_GAS = registerFluid("ammonia_gas", ModFluidTypes.AMMONIA_GAS,
                () -> ModItems.AMMONIA_GAS_BUCKET.get());
        AMMONIA_GAS_FLOWING = AMMONIA_GAS;

        NITROGEN_MONOXIDE_GAS = registerFluid("nitrogen_monoxide_gas",
                ModFluidTypes.NITROGEN_MONOXIDE_GAS,
                () -> ModItems.NITROGEN_MONOXIDE_GAS_BUCKET.get());
        NITROGEN_MONOXIDE_GAS_FLOWING = NITROGEN_MONOXIDE_GAS;

        OXYGEN_GAS = registerFluid("oxygen_gas", ModFluidTypes.OXYGEN_GAS,
                () -> ModItems.OXYGEN_GAS_BUCKET.get());
        OXYGEN_GAS_FLOWING = OXYGEN_GAS;

        HYDROGEN_FLUORIDE_GAS = registerFluid("hydrogen_fluoride_gas",
                ModFluidTypes.HYDROGEN_FLUORIDE_GAS,
                () -> ModItems.HYDROGEN_FLUORIDE_GAS_BUCKET.get());
        HYDROGEN_FLUORIDE_GAS_FLOWING = HYDROGEN_FLUORIDE_GAS;

        SULFUR_DIOXIDE_GAS = registerFluid("sulfur_dioxide_gas",
                ModFluidTypes.SULFUR_DIOXIDE_GAS,
                () -> ModItems.SULFUR_DIOXIDE_GAS_BUCKET.get());
        SULFUR_DIOXIDE_GAS_FLOWING = SULFUR_DIOXIDE_GAS;

        SULFUR_TRIOXIDE_GAS = registerFluid("sulfur_trioxide_gas",
                ModFluidTypes.SULFUR_TRIOXIDE_GAS,
                () -> ModItems.SULFUR_TRIOXIDE_GAS_BUCKET.get());
        SULFUR_TRIOXIDE_GAS_FLOWING = SULFUR_TRIOXIDE_GAS;

        SULFURIC_ACID = registerFluid("sulfuric_acid", ModFluidTypes.SULFURIC_ACID,
                () -> ModItems.SULFURIC_ACID_BUCKET.get());
        SULFURIC_ACID_FLOWING = SULFURIC_ACID;

        NITRIC_ACID = registerFluid("nitric_acid", ModFluidTypes.NITRIC_ACID,
                () -> ModItems.NITRIC_ACID_BUCKET.get());
        NITRIC_ACID_FLOWING = NITRIC_ACID;
    }

    private static DeferredHolder<Fluid, BaseFlowingFluid> registerFluid(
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
