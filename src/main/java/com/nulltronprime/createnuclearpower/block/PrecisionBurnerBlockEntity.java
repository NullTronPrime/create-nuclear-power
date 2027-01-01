package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.CNPConfig;
import com.nulltronprime.createnuclearpower.heat.BurnerFuel;
import com.nulltronprime.createnuclearpower.heat.HeatSource;
import com.nulltronprime.createnuclearpower.heat.VesselHeat;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.kinetics.fan.IAirCurrentSource;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class PrecisionBurnerBlockEntity extends SmartBlockEntity implements HeatSource, IHaveGoggleInformation {

    public static final int MIN_CELSIUS = 50;
    public static final int STEP_CELSIUS = 25;
    private static final int DEFAULT_CELSIUS = 100;
    private static final double BURNT_OUT = 1.0e-6;

    private final ItemStackHandler fuelInventory = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return BurnerFuel.of(stack) != null;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            sendData();
        }
    };
    private ScrollValueBehaviour target;
    @Nullable
    private BurnerFuel burning;
    private double heatLeft;
    private long burnedAt = Long.MIN_VALUE;

    public PrecisionBurnerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public PrecisionBurnerBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntityTypes.PRECISION_BURNER.get(), pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntityTypes.PRECISION_BURNER.get(),
                (burner, side) -> burner.fuelInventory);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        target = new TargetBehaviour();
        target.between(0, stepsTo(BurnerFuel.HOTTEST_CELSIUS));
        target.withFormatter(step -> Integer.toString(celsiusAt(step)));
        target.value = stepsTo(DEFAULT_CELSIUS);
        behaviours.add(target);
        behaviours.add(new DirectBeltInputBehaviour(this));
    }

    private static int stepsTo(int celsius) {
        return (celsius - MIN_CELSIUS) / STEP_CELSIUS;
    }

    private static int celsiusAt(int step) {
        return MIN_CELSIUS + step * STEP_CELSIUS;
    }

    public int getTargetCelsius() {
        return celsiusAt(target.getValue());
    }

    public void setTargetCelsius(int celsius) {
        target.setValue(stepsTo(celsius));
    }

    public ItemStackHandler getFuelInventory() {
        return fuelInventory;
    }

    public ItemStack removeFuel() {
        ItemStack removed = fuelInventory.getStackInSlot(0);
        fuelInventory.setStackInSlot(0, ItemStack.EMPTY);
        return removed;
    }

    public double getHeatLeft() {
        return heatLeft;
    }

    @Nullable
    public BurnerFuel getFuel() {
        return heatLeft > 0.0 ? burning : BurnerFuel.of(fuelInventory.getStackInSlot(0));
    }

    public double getStoredHeat() {
        ItemStack stack = fuelInventory.getStackInSlot(0);
        BurnerFuel next = BurnerFuel.of(stack);
        return heatLeft + (next == null ? 0.0 : next.heatOf(stack) * stack.getCount());
    }

    public int getFuelSignal() {
        ItemStack stack = fuelInventory.getStackInSlot(0);
        if (stack.isEmpty())
            return heatLeft > 0.0 ? 1 : 0;
        return 1 + 14 * stack.getCount() / stack.getMaxStackSize();
    }

    public boolean hasFan() {
        for (Direction side : Direction.values()) {
            BlockPos neighbour = worldPosition.relative(side);
            if (level.isLoaded(neighbour) && level.getBlockEntity(neighbour) instanceof IAirCurrentSource fan
                    && fan.getAirFlowDirection() == side.getOpposite())
                return true;
        }
        return false;
    }

    @Override
    public double getTargetKelvin() {
        BurnerFuel fuel = getFuel();
        if (fuel == null || getBlockState().getValue(PrecisionBurnerBlock.POWERED))
            return 0.0;
        int celsius = Math.min(getTargetCelsius(), fuel.getMaxCelsius());
        int withoutFan = CNPConfig.SERVER.burnerCelsiusWithoutFan.get();
        if (celsius > withoutFan && !hasFan())
            celsius = withoutFan;
        return celsius + VesselHeat.CELSIUS_OFFSET;
    }

    @Override
    public double offerHeat(int ticks) {
        BurnerFuel fuel = getFuel();
        if (fuel == null)
            return 0.0;
        ItemStack next = fuelInventory.getStackInSlot(0);
        double stored = heatLeft + (BurnerFuel.of(next) == fuel ? fuel.heatOf(next) : 0.0);
        return Math.min(fuel.getPower() * ticks, stored);
    }

    @Override
    public void takeHeat(double heat) {
        if (heat > heatLeft)
            lightNext();
        heatLeft -= heat;
        if (heatLeft < BURNT_OUT)
            heatLeft = 0.0;
        burnedAt = level.getGameTime();
        setLit(true);
        setChanged();
    }

    private void lightNext() {
        ItemStack next = fuelInventory.getStackInSlot(0);
        BurnerFuel fuel = BurnerFuel.of(next);
        if (fuel == null || heatLeft > 0.0 && fuel != burning)
            return;
        burning = fuel;
        heatLeft += fuel.heatOf(next);
        fuelInventory.setStackInSlot(0, next.copyWithCount(next.getCount() - 1));
    }

    private void setLit(boolean lit) {
        BlockState state = getBlockState();
        if (state.getValue(PrecisionBurnerBlock.LIT) != lit)
            level.setBlock(worldPosition, state.setValue(PrecisionBurnerBlock.LIT, lit), Block.UPDATE_CLIENTS);
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide || !getBlockState().getValue(PrecisionBurnerBlock.LIT))
            return;
        long time = level.getGameTime();
        if (burnedAt == Long.MIN_VALUE)
            burnedAt = time;
        if (time - burnedAt > 2L * VesselHeat.INTERVAL)
            setLit(false);
    }

    @Override
    public void destroy() {
        super.destroy();
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), removeFuel());
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Fuel", fuelInventory.serializeNBT(registries));
        tag.putDouble("HeatLeft", heatLeft);
        if (burning != null)
            tag.putString("Burning", burning.getId());
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        fuelInventory.deserializeNBT(registries, tag.getCompound("Fuel"));
        burning = BurnerFuel.byId(tag.getString("Burning"));
        heatLeft = burning == null ? 0.0 : Math.max(0.0, tag.getDouble("HeatLeft"));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.empty());
        tooltip.add(getBlockState().getBlock().getName().withStyle(ChatFormatting.WHITE));
        tooltip.add(text("target", getTargetCelsius()).withStyle(ChatFormatting.GRAY));
        ItemStack stack = fuelInventory.getStackInSlot(0);
        BurnerFuel fuel = getFuel();
        if (!stack.isEmpty())
            tooltip.add(text("fuel", stack.getCount(), stack.getHoverName()).withStyle(ChatFormatting.GRAY));
        else
            tooltip.add(text(fuel == null ? "no_fuel" : "last_fuel").withStyle(ChatFormatting.GOLD));
        if (getBlockState().getValue(PrecisionBurnerBlock.POWERED))
            tooltip.add(text("powered").withStyle(ChatFormatting.GOLD));
        if (fuel == null)
            return true;
        if (getTargetCelsius() > fuel.getMaxCelsius())
            tooltip.add(text("fuel_limit", fuel.getMaxCelsius()).withStyle(ChatFormatting.GOLD));
        int withoutFan = CNPConfig.SERVER.burnerCelsiusWithoutFan.get();
        if (Math.min(getTargetCelsius(), fuel.getMaxCelsius()) > withoutFan && !hasFan())
            tooltip.add(text("needs_fan", withoutFan).withStyle(ChatFormatting.GOLD));
        return true;
    }

    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("create_nuclear_power.precision_burner." + key, args);
    }

    private class TargetBehaviour extends ScrollValueBehaviour {

        private TargetBehaviour() {
            super(Component.translatable("create_nuclear_power.precision_burner.setting"),
                    PrecisionBurnerBlockEntity.this,
                    new CenteredSideValueBoxTransform((state, side) -> side.getAxis().isHorizontal()));
        }

        private int reachableStep() {
            BurnerFuel fuel = getFuel();
            return stepsTo(fuel == null ? BurnerFuel.HOTTEST_CELSIUS : fuel.getMaxCelsius());
        }

        @Override
        public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
            return new ValueSettingsBoard(label, reachableStep(), 10,
                    List.of(Component.translatable("create_nuclear_power.precision_burner.celsius")),
                    new ValueSettingsFormatter(settings -> Component.literal(
                            Integer.toString(celsiusAt(settings.value())))));
        }

        @Override
        public void setValueSettings(Player player, ValueSettings settings, boolean ctrlDown) {
            super.setValueSettings(player, new ValueSettings(0, Math.min(settings.value(), reachableStep())), ctrlDown);
        }
    }
}
