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
import java.util.LinkedHashMap;
import java.util.Map;

public class ModFluidTypes {

    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, CreateNuclearPower.MOD_ID);

    public static final DeferredHolder<FluidType, FluidType> FLUORINE_GAS =
            FLUID_TYPES.register("fluorine_gas", () -> createGasType("fluorine_gas", 0xA0FFF6B6));

    public static final DeferredHolder<FluidType, FluidType> HYDROGEN_GAS =
            FLUID_TYPES.register("hydrogen_gas", () -> createGasType("hydrogen_gas", 0x20F0F8FF));

    public static final DeferredHolder<FluidType, FluidType> NITROGEN_GAS =
            FLUID_TYPES.register("nitrogen_gas", () -> createGasType("nitrogen_gas", 0x40E8F0F8));

    public static final DeferredHolder<FluidType, FluidType> NITROGEN_DIOXIDE_GAS =
            FLUID_TYPES.register("nitrogen_dioxide_gas", () -> createGasType("nitrogen_dioxide_gas", 0xC08B4513));

    public static final DeferredHolder<FluidType, FluidType> URANIUM_HEXAFLUORIDE_GAS =
            FLUID_TYPES.register("uranium_hexafluoride_gas", () -> createGasType("uranium_hexafluoride_gas", 0xE8F0F0FF));

    public static final DeferredHolder<FluidType, FluidType> HELIUM_GAS =
            FLUID_TYPES.register("helium_gas", () -> createGasType("helium_gas", 0x40F0F8FF));

    public static final DeferredHolder<FluidType, FluidType> AMMONIA_GAS =
            FLUID_TYPES.register("ammonia_gas", () -> createGasType("ammonia_gas", 0x40E8F0F0));

    public static final DeferredHolder<FluidType, FluidType> NITROGEN_MONOXIDE_GAS =
            FLUID_TYPES.register("nitrogen_monoxide_gas", () -> createGasType("nitrogen_monoxide_gas", 0x40E8E8E8));

    public static final DeferredHolder<FluidType, FluidType> OXYGEN_GAS =
            FLUID_TYPES.register("oxygen_gas", () -> createGasType("oxygen_gas", 0x40D8E8FF));

    public static final DeferredHolder<FluidType, FluidType> HYDROGEN_FLUORIDE_GAS =
            FLUID_TYPES.register("hydrogen_fluoride_gas", () -> createGasType("hydrogen_fluoride_gas", 0x40F0F4F4));

    public static final DeferredHolder<FluidType, FluidType> SULFUR_DIOXIDE_GAS =
            FLUID_TYPES.register("sulfur_dioxide_gas", () -> createGasType("sulfur_dioxide_gas", 0x40E8E8E0));

    public static final DeferredHolder<FluidType, FluidType> SULFUR_TRIOXIDE_GAS =
            FLUID_TYPES.register("sulfur_trioxide_gas", () -> createGasType("sulfur_trioxide_gas", 0x40F0F0E8));

    public static final DeferredHolder<FluidType, FluidType> SULFURIC_ACID =
            FLUID_TYPES.register("sulfuric_acid", () -> createLiquidType("sulfuric_acid", 0xFFD8E6F0));

    public static final DeferredHolder<FluidType, FluidType> NITRIC_ACID =
            FLUID_TYPES.register("nitric_acid", () -> createLiquidType("nitric_acid", 0xFFE8E0F0));

    public static final DeferredHolder<FluidType, FluidType> DISTILLED_WATER =
            FLUID_TYPES.register("distilled_water", () -> createDistilledWaterType("distilled_water", 0xFF00DCFF));

    private static final Map<String, DeferredHolder<FluidType, FluidType>> PHASE_TYPES = new LinkedHashMap<>();

    static {
        phaseLiquid("liquid_fluorine", 0xFFB0FFB6, 1500);
        phaseLiquid("liquid_hydrogen", 0xFFB0E8FF, 71);
        phaseLiquid("liquid_nitrogen", 0xFF9AC7E8, 808);
        phaseLiquid("liquid_nitrogen_dioxide", 0xFFC08B45, 1440);
        phaseLiquid("liquid_uranium_hexafluoride", 0xFFD0E8E8, 5070);
        phaseLiquid("liquid_helium", 0xFFB0F8FF, 125);
        phaseLiquid("liquid_ammonia", 0xFFB8E8F0, 682);
        phaseLiquid("liquid_nitrogen_monoxide", 0xFFC8D8D8, 1230);
        phaseLiquid("liquid_oxygen", 0xFF80C8FF, 1141);
        phaseLiquid("liquid_hydrogen_fluoride", 0xFFD8E8E8, 990);
        phaseLiquid("liquid_sulfur_dioxide", 0xFFD8D0A0, 1460);
        phaseLiquid("liquid_sulfur_trioxide", 0xFFD8D8C0, 1970);
        phaseGas("water_vapor_gas", 0xD0D8F0FF);
        phaseGas("distilled_water_gas", 0xD000DCFF);
        phaseGas("sulfuric_acid_gas", 0xD0D8E6F0);
        phaseGas("nitric_acid_gas", 0xD0E8E0F0);
        phaseGas("lava_gas", 0xD0FF7A28);
    }

    public static DeferredHolder<FluidType, FluidType> phase(String name) {
        DeferredHolder<FluidType, FluidType> type = PHASE_TYPES.get(name);
        if (type == null)
            throw new IllegalArgumentException("Unknown phase fluid type: " + name);
        return type;
    }

    private static void phaseLiquid(String name, int tint, int density) {
        PHASE_TYPES.put(name, FLUID_TYPES.register(name,
                () -> createLiquidType(name, tint, null, density, density)));
    }

    private static void phaseGas(String name, int tint) {
        PHASE_TYPES.put(name, FLUID_TYPES.register(name, () -> createGasType(name, tint)));
    }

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
                        float pressure = CNPRenderHooks.gasTankPressure;
                        float maxPressure = CNPRenderHooks.gasTankMaxPressure;
                        if (pressure <= 0f || maxPressure <= 0f)
                            return (baseColor & 0x00FFFFFF) | 0xFF000000;
                        int minAlpha = 20;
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

    private static FluidType createLiquidType(String name, int tint) {
        return createLiquidType(name, tint, null);
    }

    private static FluidType createDistilledWaterType(String name, int tint) {
        return createLiquidType(name, tint, ResourceLocation.withDefaultNamespace("block/water_overlay"));
    }

    private static FluidType createLiquidType(String name, int tint, ResourceLocation overlay) {
        int density = overlay == null ? 1200 : 1000;
        return createLiquidType(name, tint, overlay, density, density);
    }

    private static FluidType createLiquidType(String name, int tint, ResourceLocation overlay,
                                              int density, int viscosity) {
        String descId = "fluid." + CreateNuclearPower.MOD_ID + "." + name;
        return new FluidType(FluidType.Properties.create()
                .descriptionId(descId)
                .density(density)
                .viscosity(viscosity)
                .temperature(300)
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
                    public ResourceLocation getOverlayTexture() {
                        return overlay;
                    }

                    @Override
                    public int getTintColor() {
                        return tint;
                    }

                    @Override
                    public int getTintColor(FluidStack stack) {
                        return tint;
                    }

                    @Override
                    public int getTintColor(FluidState state, BlockAndTintGetter getter, BlockPos pos) {
                        return tint;
                    }
                });
            }
        };
    }
}
