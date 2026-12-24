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
    private int gasAmountDm3;
    private float currentPressure;
    private float pressureFactor;
    private boolean holdingGas;

    public GasPressureHandler(float maxPressure) {
        this.maxPressure = maxPressure;
        this.gasAmountDm3 = 0;
        this.currentPressure = 0;
        this.pressureFactor = 1f;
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
        return gasAmountDm3;
    }

    public void updateGasState(FluidStack fluid) {
        boolean wasHolding = holdingGas;
        holdingGas = !fluid.isEmpty() && fluid.getFluid().builtInRegistryHolder().is(ModFluidTags.GASES);
        if (!holdingGas) {
            gasAmountDm3 = 0;
            currentPressure = 0;
            pressureFactor = 1f;
        } else {
            pressureFactor = GasPressure.getPressureFactor(fluid);
        }
    }

    public void setGasAmount(int dm3, int tankBlocks) {
        this.gasAmountDm3 = dm3;
        recalculatePressure(tankBlocks);
    }

    public void addGas(int dm3, int tankBlocks) {
        this.gasAmountDm3 += dm3;
        recalculatePressure(tankBlocks);
    }

    public void removeGas(int dm3, int tankBlocks) {
        this.gasAmountDm3 = Math.max(0, this.gasAmountDm3 - dm3);
        recalculatePressure(tankBlocks);
    }

    private void recalculatePressure(int tankBlocks) {
        if (tankBlocks <= 0) {
            currentPressure = 0;
            return;
        }
        currentPressure = gasAmountDm3 * pressureFactor / tankBlocks;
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

        float power = 1.0f + (float) gasAmountDm3 / 1000.0f;
        int dm3AtRupture = gasAmountDm3;
        level.explode(null, breakPos.getX() + 0.5, breakPos.getY() + 0.5, breakPos.getZ() + 0.5,
                power, Level.ExplosionInteraction.BLOCK);

        gasAmountDm3 = 0;
        currentPressure = 0;
        holdingGas = false;

        CreateNuclearPower.LOGGER.info("Gas tank rupture explosion at {} ({} dm\u00B3, power={})",
                breakPos, dm3AtRupture, power);
    }

    public int getMaxDrainableDm3() {
        return gasAmountDm3;
    }

    public boolean canAcceptGas() {
        return true;
    }

    public CompoundTag writeNBT(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("GasAmount", gasAmountDm3);
        tag.putFloat("Pressure", currentPressure);
        tag.putBoolean("HoldingGas", holdingGas);
        return tag;
    }

    public void readNBT(HolderLookup.Provider registries, CompoundTag tag) {
        if (tag.contains("GasAmount")) {
            gasAmountDm3 = tag.getInt("GasAmount");
            currentPressure = tag.getFloat("Pressure");
            holdingGas = tag.getBoolean("HoldingGas");
        }
    }
}
