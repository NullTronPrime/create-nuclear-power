package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.gas.GasPressureHandler;
import com.nulltronprime.createnuclearpower.gas.GasThermal;
import com.nulltronprime.createnuclearpower.heat.VesselHeat;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.simibubi.create.foundation.fluid.SmartFluidTank;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.IFluidTank;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.List;

public class CreativeGasTankBlockEntity extends GasTankBlockEntity {

    public CreativeGasTankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.gasHandler = createCreativeGasHandler();
    }

    public CreativeGasTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntityTypes.CREATIVE_GAS_TANK.get(), pos, state);
        this.gasHandler = createCreativeGasHandler();
    }

    private GasPressureHandler createCreativeGasHandler() {
        return new GasPressureHandler(Float.MAX_VALUE) {
            @Override
            public int getGasAmountDm3() {
                return Integer.MAX_VALUE;
            }

            @Override
            public float getPressure() {
                return Float.MAX_VALUE;
            }

            @Override
            public boolean tickRupture(Level level, BlockPos controllerPos, int width, int height) {
                return false;
            }
        };
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntityTypes.CREATIVE_GAS_TANK.get(),
                (be, context) -> {
                    if (be.isController()) {
                        if (be.boiler.isActive())
                            return be.boiler.createHandler();
                        return be.getTankInventory();
                    }
                    FluidTankBlockEntity controller = be.getControllerBE();
                    if (controller != null) {
                        if (controller.boiler.isActive())
                            return controller.boiler.createHandler();
                        return controller.getTankInventory();
                    }
                    return new FluidTank(0);
                }
        );
    }

    @Override
    protected VesselHeat createHeat() {
        return new VesselHeat(() -> {
        }, () -> 0.0) {
            @Override
            public void setKelvin(double value) {
            }
        };
    }

    @Override
    public IFluidTank getTank(int tank) {
        return tankInventory;
    }

    @Override
    protected SmartFluidTank createInventory() {
        return createCreativeTank();
    }

    @Override
    protected FluidTank createGasTank() {
        return createCreativeTank();
    }

    @Override
    public void applyFluidTankSize(int blocks) {
        if (tankInventory != null)
            tankInventory.setCapacity(Integer.MAX_VALUE);
        updateGasState();
    }

    @Override
    public void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        if (tankInventory != null)
            tankInventory.setCapacity(Integer.MAX_VALUE);
    }

    private SmartFluidTank createCreativeTank() {
        return new SmartFluidTank(Integer.MAX_VALUE,
                stack -> CreativeGasTankBlockEntity.this.onFluidStackChanged(stack)) {
            @Override
            public int fill(FluidStack resource, FluidAction action) {
                if (!ModFluidTags.isGas(resource))
                    return 0;
                if (action.execute())
                    setFluid(GasThermal.withTemperature(resource, VesselHeat.AMBIENT_K));
                return resource.getAmount();
            }

            @Override
            public FluidStack drain(int maxDrain, FluidAction action) {
                FluidStack stored = getFluid();
                if (stored.isEmpty())
                    return FluidStack.EMPTY;
                stored.setAmount(Math.min(maxDrain, Integer.MAX_VALUE));
                return stored;
            }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                FluidStack stored = getFluid();
                if (stored.isEmpty() || !GasThermal.sameGas(stored, resource))
                    return FluidStack.EMPTY;
                return stored.copyWithAmount(resource.getAmount());
            }

            @Override
            public FluidStack getFluid() {
                FluidStack stored = super.getFluid();
                if (stored.isEmpty())
                    return FluidStack.EMPTY;
                FluidStack result = stored.copy();
                result.setAmount(Integer.MAX_VALUE);
                return result;
            }

            @Override
            public int getFluidAmount() {
                return super.getFluid().isEmpty() ? 0 : Integer.MAX_VALUE;
            }

            @Override
            protected void onContentsChanged() {
                CreativeGasTankBlockEntity.this.onFluidStackChanged(getFluid());
            }
        };
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        CreativeGasTankBlockEntity controllerBE = (CreativeGasTankBlockEntity) getControllerBE();
        if (controllerBE == null)
            return false;

        if (controllerBE.boiler.addToGoggleTooltip(tooltip, isPlayerSneaking, controllerBE.getTotalTankSize()))
            return true;

        IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, controllerBE.getBlockPos(), null);
        if (handler == null)
            return false;

        var fluidStack = handler.getFluidInTank(0);
        if (fluidStack.isEmpty())
            return super.addToGoggleTooltip(tooltip, isPlayerSneaking);

        boolean isGas = ModFluidTags.isGas(fluidStack);
        if (!isGas)
            return super.addToGoggleTooltip(tooltip, isPlayerSneaking);

        tooltip.add(Component.empty());
        Component fluidName = fluidStack.getHoverName().copy().withStyle(ChatFormatting.WHITE);
        tooltip.add(fluidName);
        tooltip.add(Component.literal("\u221E dm\u00B3  ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal("\u221E / \u221E kPa")
                        .withStyle(ChatFormatting.GOLD)));
        tooltip.add(Component.translatable("create_nuclear_power.gas_tank_tooltip.gas")
                .withStyle(ChatFormatting.AQUA));

        return true;
    }
}
