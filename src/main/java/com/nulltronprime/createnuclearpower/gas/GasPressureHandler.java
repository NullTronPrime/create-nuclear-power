package com.nulltronprime.createnuclearpower.gas;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

public class GasPressureHandler {

    private static final int RUPTURE_INTERVAL = 20;
    private static final float RUPTURE_BASE_CHANCE = 0.05f;

    private final float maxPressure;
    private int gasAmountMb;
    private float currentPressure;
    private float gasTemperatureK;
    private boolean holdingGas;

    public GasPressureHandler(float maxPressure) {
        this.maxPressure = maxPressure;
        this.gasAmountMb = 0;
        this.currentPressure = 0;
        this.gasTemperatureK = (float) GasThermal.AMBIENT_TEMPERATURE_K;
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

    public float getGasTemperatureK() {
        return gasTemperatureK;
    }

    public void updateGasState(FluidStack fluid) {
        boolean wasHolding = holdingGas;
        holdingGas = ModFluidTags.isGas(fluid);
        if (!holdingGas) {
            gasAmountMb = 0;
            currentPressure = 0;
            gasTemperatureK = (float) GasThermal.AMBIENT_TEMPERATURE_K;
        } else {
            gasTemperatureK = (float) GasThermal.getTemperatureK(fluid);
        }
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
        if (tankBlocks <= 0) {
            currentPressure = 0;
            return;
        }
        currentPressure = (float) GasThermal.pressureKpa(gasAmountMb, gasTemperatureK, 1000.0 * tankBlocks);
    }

    public boolean tickRupture(Level level, BlockPos controllerPos, int width, int height) {
        if (!holdingGas || level.isClientSide || level.getGameTime() % RUPTURE_INTERVAL != 0)
            return false;

        if (currentPressure <= maxPressure)
            return false;

        float excess = currentPressure / maxPressure - 1.0f;
        float chance = excess * RUPTURE_BASE_CHANCE;

        if (level.random.nextFloat() < chance) {
            rupture(level, controllerPos, width, height);
            return true;
        }
        return false;
    }

    private void rupture(Level level, BlockPos controllerPos, int width, int height) {
        int x = level.random.nextInt(width);
        int y = level.random.nextInt(height);
        int z = level.random.nextInt(width);
        BlockPos breakPos = controllerPos.offset(x, y, z);

        float power = 1.0f + gasAmountMb / 1000.0f / 1000.0f;
        int dm3AtRupture = getGasAmountDm3();
        level.explode(null, breakPos.getX() + 0.5, breakPos.getY() + 0.5, breakPos.getZ() + 0.5,
                power, Level.ExplosionInteraction.BLOCK);

        gasAmountMb = 0;
        currentPressure = 0;
        holdingGas = false;

        CreateNuclearPower.LOGGER.info("Gas tank rupture explosion at {} ({} dm\u00B3, power={})",
                breakPos, dm3AtRupture, power);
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
        tag.putFloat("GasTemperature", gasTemperatureK);
        tag.putBoolean("HoldingGas", holdingGas);
        return tag;
    }

    public void readNBT(HolderLookup.Provider registries, CompoundTag tag) {
        if (tag.contains("GasAmountMb"))
            gasAmountMb = tag.getInt("GasAmountMb");
        else if (tag.contains("GasAmount"))
            gasAmountMb = tag.getInt("GasAmount") * 1000;
        currentPressure = tag.getFloat("Pressure");
        gasTemperatureK = tag.contains("GasTemperature")
                ? (float) GasThermal.clampTemperature(tag.getFloat("GasTemperature"))
                : (float) GasThermal.AMBIENT_TEMPERATURE_K;
        holdingGas = tag.getBoolean("HoldingGas");
    }
}
