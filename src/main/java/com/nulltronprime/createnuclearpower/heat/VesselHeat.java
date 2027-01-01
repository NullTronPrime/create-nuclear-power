package com.nulltronprime.createnuclearpower.heat;

import com.nulltronprime.createnuclearpower.gas.GasThermal;
import com.nulltronprime.createnuclearpower.gas.FluidThermal;
import com.nulltronprime.createnuclearpower.reaction.ReactionKinetics;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.List;
import java.util.function.DoubleSupplier;

public class VesselHeat {

    public static final double AMBIENT_K = ReactionKinetics.REFERENCE_TEMPERATURE_K;
    public static final double CELSIUS_OFFSET = 273.15;
    public static final int INTERVAL = 10;
    public static final int SYNC_INTERVAL = 20;
    public static final double SYNC_STEP_K = 1.0;
    public static final double CAPACITY_PER_BLOCK = 10.0;
    public static final double CAPACITY_PER_LIQUID_MB = 0.002;
    public static final double CAPACITY_PER_GAS_MB = 0.0001;
    private static final double LIQUID_CAPACITY_UNITS_PER_JOULE_PER_KELVIN =
            CAPACITY_PER_LIQUID_MB / (1000.0 * 1.0e-6 * 4184.0);
    private static final double GAS_CAPACITY_UNITS_PER_JOULE_PER_KELVIN =
            CAPACITY_PER_GAS_MB / GasThermal.DIATOMIC_HEAT_CAPACITY_J_PER_K_PER_MB;
    public static final double CAPACITY_PER_ITEM = 0.2;
    public static final double LOSS_PER_FACE = 0.002;
    public static final double EXCHANGE_PER_BLOCK = 0.1;
    public static final int BURNER_SCAN_INTERVAL = 200;
    private static final double SETTLED_K = 0.01;
    private static final double MIN_K = 1.0;
    private static final double MAX_K = Double.MAX_VALUE;
    private static final int DEFAULT_FLUID_TEMPERATURE = 300;
    private static final String TAG = "Temperature";

    private final Runnable onChange;
    private final DoubleSupplier contentsNow;
    private final DoubleSupplier conductivityNow;
    private double kelvin = AMBIENT_K;
    private double sentKelvin = AMBIENT_K;
    private double arrivingKelvin = Double.NaN;
    private long sentAt;
    private int blocks = 1;
    private boolean held;
    private double gasDrift;
    private BurnerHeat burners;
    private List<HeatSource> sources = List.of();

    public VesselHeat(Runnable onChange, DoubleSupplier contentsNow) {
        this(onChange, contentsNow, () -> 1.0);
    }

    public VesselHeat(Runnable onChange, DoubleSupplier contentsNow, DoubleSupplier conductivityNow) {
        this.onChange = onChange;
        this.contentsNow = contentsNow;
        this.conductivityNow = conductivityNow;
    }

    public double getKelvin() {
        return kelvin;
    }

    public void setKelvin(double value) {
        if (!Double.isFinite(value))
            return;
        double clamped = Math.max(MIN_K, Math.min(MAX_K, value));
        if (clamped == kelvin)
            return;
        kelvin = clamped;
        onChange.run();
    }

    public void setBlocks(int blocks) {
        this.blocks = Math.max(1, blocks);
        sentKelvin = Double.NaN;
        forgetBurners();
    }

    public void forgetBurners() {
        burners = null;
    }

    public void lookForBurners(Level level, BlockPos pos, int width, int height) {
        long time = level.getGameTime() + pos.hashCode();
        if (Math.floorMod(time, INTERVAL) == 0
                && (burners == null || Math.floorMod(time, BURNER_SCAN_INTERVAL) == 0)) {
            burners = BurnerHeat.find(level, pos, width, height);
            sources = HeatSource.findBelow(level, pos, width);
        }
    }

    public void addHeat(double heat) {
        setKelvin(kelvin + heat / getCapacity());
    }

    public void driveToward(double target, double heatPerBlock) {
        double step = heatPerBlock * blocks / getCapacity();
        setKelvin(kelvin + Math.max(-step, Math.min(step, target - kelvin)));
        held = true;
    }

    public void driveTo(double target) {
        setKelvin(target);
        held = true;
    }

    private double getCapacity() {
        return blocks * CAPACITY_PER_BLOCK + contentsNow.getAsDouble();
    }

    public static double capacityOf(FluidStack stack) {
        return FluidThermal.liquidHeatCapacityJPerK(stack) * LIQUID_CAPACITY_UNITS_PER_JOULE_PER_KELVIN;
    }

    public static double gasCapacityOf(FluidStack stack) {
        return GasThermal.heatCapacityJPerK(stack) * GAS_CAPACITY_UNITS_PER_JOULE_PER_KELVIN;
    }

    public int fill(IFluidHandler handler, FluidStack stack, double stackKelvin) {
        arrivingKelvin = stackKelvin;
        try {
            return handler.fill(stack, IFluidHandler.FluidAction.EXECUTE);
        } finally {
            arrivingKelvin = Double.NaN;
        }
    }

    public void receiveFluid(FluidStack stack, int amount) {
        if (amount <= 0)
            return;
        double arriving = Double.isNaN(arrivingKelvin) ? ownTemperature(stack) : arrivingKelvin;
        receive(capacityOf(stack.copyWithAmount(amount)), arriving);
    }

    public void receive(double capacity, double otherKelvin) {
        if (capacity <= 0.0 || otherKelvin == kelvin)
            return;
        mix(Math.max(blocks * CAPACITY_PER_BLOCK, getCapacity() - capacity), capacity, otherKelvin);
    }

    public void joinBlock(double otherKelvin) {
        if (otherKelvin != kelvin)
            mix(getCapacity(), CAPACITY_PER_BLOCK, otherKelvin);
        blocks++;
    }

    private void mix(double own, double capacity, double otherKelvin) {
        setKelvin((own * kelvin + capacity * otherKelvin) / (own + capacity));
        sentKelvin = Double.NaN;
    }

    private static double ownTemperature(FluidStack stack) {
        if (GasThermal.hasTemperature(stack))
            return GasThermal.getTemperatureK(stack);
        int temperature = stack.getFluidType().getTemperature(stack);
        return temperature == DEFAULT_FLUID_TEMPERATURE ? AMBIENT_K : temperature;
    }

    private void exchange(FluidStack[] gases) {
        double total = 0.0;
        for (FluidStack gas : gases)
            total += gasCapacityOf(gas);
        double drift = 0.0;
        for (FluidStack gas : gases) {
            double capacity = gasCapacityOf(gas);
            double before = GasThermal.getTemperatureK(gas);
            if (capacity <= 0.0 || before == kelvin)
                continue;
            double after = AMBIENT_K;
            if (kelvin != AMBIENT_K || Math.abs(before - AMBIENT_K) >= SETTLED_K) {
                double own = getCapacity();
                double settled = (capacity * before + own * kelvin) / (capacity + own);
                double conductance = EXCHANGE_PER_BLOCK * blocks * capacity / total
                        * FluidThermal.relativeThermalConductivity(gas);
                double left = Math.exp(-conductance * INTERVAL * (capacity + own) / (capacity * own));
                after = settled + (before - settled) * left;
                setKelvin(settled + (kelvin - settled) * left);
            }
            GasThermal.setTemperatureK(gas, after);
            drift = Math.max(drift, Math.abs(after - before));
        }
        if (drift > 0.0) {
            gasDrift += drift;
            onChange.run();
        }
    }

    private static boolean anyWarmGas(FluidStack[] gases) {
        for (FluidStack gas : gases) {
            if (GasThermal.hasTemperature(gas))
                return true;
        }
        return false;
    }

    private void loseAndGain(int width, int height) {
        double next = kelvin;
        if (kelvin != AMBIENT_K) {
            int faces = 2 * width * width + 4 * width * height - countSources();
            double left = (kelvin - AMBIENT_K) * Math.exp(-LOSS_PER_FACE * faces * INTERVAL / getCapacity());
            next = Math.abs(left) < SETTLED_K ? AMBIENT_K : AMBIENT_K + left;
        }
        if (burners != null)
            next = burners.warm(next, getCapacity(), INTERVAL, thermalConductivityFactor());
        setKelvin(HeatSource.warm(sources, next, getCapacity(), INTERVAL, thermalConductivityFactor()));
    }

    private int countSources() {
        int count = 0;
        for (HeatSource source : sources) {
            if (!source.isRemoved())
                count++;
        }
        return count;
    }

    private double thermalConductivityFactor() {
        double factor = conductivityNow.getAsDouble();
        return Double.isFinite(factor) && factor > 0.0 ? factor : 1.0;
    }

    public boolean tick(long gameTime, BlockPos pos, int width, int height, FluidStack... gases) {
        if (Math.floorMod(gameTime + pos.hashCode(), INTERVAL) != 0)
            return false;
        boolean burning = burners != null && burners.isActive() || HeatSource.anyHotter(sources, kelvin);
        if (kelvin == AMBIENT_K && sentKelvin == AMBIENT_K && gasDrift == 0.0 && !burning && !anyWarmGas(gases))
            return false;
        exchange(gases);
        if (held)
            held = false;
        else
            loseAndGain(width, height);
        if (Math.abs(gameTime - sentAt) < SYNC_INTERVAL)
            return false;
        boolean unsent = sentKelvin != kelvin || gasDrift > 0.0;
        boolean settled = kelvin == AMBIENT_K && !anyWarmGas(gases);
        if (Math.abs(kelvin - sentKelvin) < SYNC_STEP_K && gasDrift < SYNC_STEP_K && !(settled && unsent))
            return false;
        sentKelvin = kelvin;
        gasDrift = 0.0;
        sentAt = gameTime;
        return true;
    }

    public void write(CompoundTag tag) {
        tag.putDouble(TAG, kelvin);
    }

    public void read(CompoundTag tag, int blocks) {
        setBlocks(blocks);
        setKelvin(tag.contains(TAG, Tag.TAG_ANY_NUMERIC) ? tag.getDouble(TAG) : AMBIENT_K);
    }

    public Component tooltip() {
        return Component.translatable("create_nuclear_power.temperature", celsius(kelvin))
                .withStyle(ChatFormatting.GRAY);
    }

    public static Component gasTooltip(FluidStack gas) {
        return Component.translatable("create_nuclear_power.gas_temperature",
                celsius(GasThermal.getTemperatureK(gas))).withStyle(ChatFormatting.GRAY);
    }

    public static String celsius(double kelvin) {
        return Long.toString(Math.round(kelvin - CELSIUS_OFFSET));
    }
}
