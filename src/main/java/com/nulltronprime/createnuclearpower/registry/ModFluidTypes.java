package com.nulltronprime.createnuclearpower.registry;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.client.CNPRenderHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Consumer;

public class ModFluidTypes {

    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, CreateNuclearPower.MOD_ID);

    public static final DeferredHolder<FluidType, FluidType> FLUORINE_GAS =
            FLUID_TYPES.register("fluorine_gas", () -> createGasType("fluorine_gas", 0xA0C0FF00));

    public static final DeferredHolder<FluidType, FluidType> HYDROGEN_GAS =
            FLUID_TYPES.register("hydrogen_gas", () -> createGasType("hydrogen_gas", 0x20D0E8FF));

    public static final DeferredHolder<FluidType, FluidType> NITROGEN_GAS =
            FLUID_TYPES.register("nitrogen_gas", () -> createGasType("nitrogen_gas", 0x40B8D8F8));

    public static final DeferredHolder<FluidType, FluidType> NITROGEN_DIOXIDE_GAS =
            FLUID_TYPES.register("nitrogen_dioxide_gas", () -> createGasType("nitrogen_dioxide_gas", 0xC08B4513));

    public static final DeferredHolder<FluidType, FluidType> URANIUM_HEXAFLUORIDE_GAS =
            FLUID_TYPES.register("uranium_hexafluoride_gas", () -> createGasType("uranium_hexafluoride_gas", 0xE8F0F0FF));

    private static FluidType createGasType(String name, int tint) {
        String descId = "fluid." + CreateNuclearPower.MOD_ID + "." + name;
        return new FluidType(FluidType.Properties.create()
                .descriptionId(descId)
                .density(-10)
                .viscosity(1)
                .temperature(300)
                .canSwim(false)
                .canDrown(false)
                .canPushEntity(false)
                .motionScale(0.0)
                .fallDistanceModifier(1.0f)
        ) {
            @Override
            public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                consumer.accept(new IClientFluidTypeExtensions() {
                    private final ResourceLocation still = ResourceLocation.withDefaultNamespace("block/water_still");
                    private final ResourceLocation flow = ResourceLocation.withDefaultNamespace("block/water_flow");

                    @Override
                    public ResourceLocation getStillTexture() {
                        return still;
                    }

                    @Override
                    public ResourceLocation getFlowingTexture() {
                        return flow;
                    }

                    @Override
                    public int getTintColor() {
                        return getTintColor(FluidStack.EMPTY);
                    }

                    @Override
                    public int getTintColor(FluidStack stack) {
                        int baseColor = tint;
                        int minAlpha = 20;
                        float pressure = CNPRenderHooks.gasTankPressure;
                        float maxPressure = CNPRenderHooks.gasTankMaxPressure;
                        float ratio = Math.min(1.0f, pressure / maxPressure);
                        int alpha = (int) (minAlpha + (255 - minAlpha) * ratio);
                        alpha = Math.min(255, Math.max(0, alpha));
                        return (baseColor & 0x00FFFFFF) | (alpha << 24);
                    }

                    @Override
                    public int getTintColor(FluidState state, BlockAndTintGetter getter, BlockPos pos) {
                        return getTintColor(FluidStack.EMPTY);
                    }
                });
            }
        };
    }
}
