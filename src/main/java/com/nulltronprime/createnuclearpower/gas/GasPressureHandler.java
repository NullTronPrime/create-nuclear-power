package com.nulltronprime.createnuclearpower.gas;

import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.fluids.FluidStack;

public class GasPressureHandler {

    public static final float MAX_RUPTURE_POWER = 25.0f;
    private static final float RUPTURE_BASE_CHANCE = 0.05f;

    private final float maxPressure;
    private int gasAmountMb;
    private float currentPressure;
    private double expansion = 1.0;
    private int tankBlocks;
    private boolean holdingGas;

    public GasPressureHandler(float maxPressure) {
        this.maxPressure = maxPressure;
        this.gasAmountMb = 0;
        this.currentPressure = 0;
        this.holdingGas = false;
    }

    public boolean isHoldingGas() {
        return holdingGas;
    }

    public float getPressure() {
        return currentPressure;
    }

    public float getMaxPressure() {
        return maxPressure;
    }

    public int getGasAmountDm3() {
        return gasAmountMb / 1000;
    }

    public int getGasAmountMb() {
        return gasAmountMb;
    }

    public void updateGasState(FluidStack fluid) {
        holdingGas = ModFluidTags.isGas(fluid);
        expansion = GasThermal.expansion(fluid);
        if (!holdingGas) {
            gasAmountMb = 0;
            currentPressure = 0;
        }
    }

    public void setExpansion(double expansion) {
        this.expansion = expansion;
        if (tankBlocks > 0)
            recalculatePressure(tankBlocks);
    }

    public void setGasAmount(int gasMb, int tankBlocks) {
        this.gasAmountMb = gasMb;
        recalculatePressure(tankBlocks);
    }

    public void addGas(int gasMb, int tankBlocks) {
        this.gasAmountMb += gasMb;
        recalculatePressure(tankBlocks);
    }

    public void removeGas(int gasMb, int tankBlocks) {
        this.gasAmountMb = Math.max(0, this.gasAmountMb - gasMb);
        recalculatePressure(tankBlocks);
    }

    private void recalculatePressure(int tankBlocks) {
        this.tankBlocks = tankBlocks;
        if (tankBlocks <= 0) {
            currentPressure = 0;
            return;
        }
        currentPressure = (float) (gasAmountMb * expansion
                / (1000.0 * GasPressure.VOLUME_PER_BLOCK_DM3 * tankBlocks));
    }

    public static float ruptureChance(float pressure, float maxPressure) {
        if (maxPressure <= 0.0f || pressure <= maxPressure)
            return 0.0f;
        return (pressure / maxPressure - 1.0f) * RUPTURE_BASE_CHANCE;
    }

    public static float getRupturePower(int gasMb) {
        return Math.min(MAX_RUPTURE_POWER, 1.0f + gasMb / 1000.0f / 1000.0f);
    }

    public int getMaxDrainableDm3() {
        return getGasAmountDm3();
    }

    public boolean canAcceptGas() {
        return true;
    }

    public CompoundTag writeNBT(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("GasAmountMb", gasAmountMb);
        tag.putFloat("Pressure", currentPressure);
        tag.putBoolean("HoldingGas", holdingGas);
        return tag;
    }

    public void readNBT(HolderLookup.Provider registries, CompoundTag tag) {
        if (tag.contains("GasAmountMb"))
            gasAmountMb = tag.getInt("GasAmountMb");
        else if (tag.contains("GasAmount"))
            gasAmountMb = tag.getInt("GasAmount") * 1000;
        currentPressure = tag.getFloat("Pressure");
        holdingGas = tag.getBoolean("HoldingGas");
    }
}
