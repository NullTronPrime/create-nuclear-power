package com.nulltronprime.createnuclearpower.gas;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.simibubi.create.content.kinetics.steamEngine.SteamJetParticleData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public final class VesselBurst {

    public static final int WARNING_TICKS = 100;
    private static final int CHECK_INTERVAL = 20;
    private static final int STEAM_INTERVAL = 2;
    private static final int HISS_INTERVAL = 20;
    private static final int LAST_CHECK = 3;
    private static final String TAG = "Overpressure";

    private final Runnable sync;
    private int checks;
    private boolean warning;

    public VesselBurst(Runnable sync) {
        this.sync = sync;
    }

    public boolean isWarning() {
        return warning;
    }

    public void reset() {
        checks = 0;
        warning = false;
    }

    public boolean tick(Level level, BlockPos pos, float pressure, float maxPressure) {
        if (Math.floorMod(level.getGameTime() + pos.hashCode(), CHECK_INTERVAL) != 0)
            return false;
        if (pressure <= maxPressure) {
            if (warning) {
                reset();
                sync.run();
            }
            return false;
        }
        if (!warning) {
            warning = true;
            sync.run();
        }
        int late = checks++ - WARNING_TICKS / CHECK_INTERVAL;
        return late > 0 && level.random.nextFloat() < pressure / maxPressure - 1.0f + (float) late / LAST_CHECK;
    }

    public static void explode(Level level, BlockPos origin, int width, int height, int gasMb) {
        Block vessel = level.getBlockState(origin).getBlock();
        BlockPos pos = origin.offset(level.random.nextInt(width), level.random.nextInt(height),
                level.random.nextInt(width));
        float power = GasPressureHandler.getRupturePower(gasMb);
        CreateNuclearPower.LOGGER.info("Vessel burst at {} ({} dm\u00B3, power={})", pos, gasMb / 1000, power);
        for (BlockPos part : BlockPos.betweenClosed(origin, origin.offset(width - 1, height - 1, width - 1))) {
            if (level.getBlockState(part).is(vessel))
                level.removeBlock(part, false);
        }
        level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, power,
                Level.ExplosionInteraction.BLOCK);
    }

    public void tickEffects(Level level, BlockPos origin, int width, int height) {
        if (!warning)
            return;
        RandomSource random = level.random;
        if (level.getGameTime() % STEAM_INTERVAL == 0L) {
            Direction side = Direction.getRandom(random);
            double x = along(random, side.getStepX(), width);
            double y = along(random, side.getStepY(), height);
            double z = along(random, side.getStepZ(), width);
            level.addParticle(new SteamJetParticleData(1.0f), origin.getX() + x, origin.getY() + y,
                    origin.getZ() + z, side.getStepX(), side.getStepY(), side.getStepZ());
        }
        if (level.getGameTime() % HISS_INTERVAL == 0L)
            level.playLocalSound(origin.getX() + width / 2.0, origin.getY() + height / 2.0,
                    origin.getZ() + width / 2.0, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6f,
                    0.8f + random.nextFloat() * 0.3f, false);
    }

    private static double along(RandomSource random, int step, int size) {
        return step == 0 ? random.nextDouble() * size : step > 0 ? size : 0.0;
    }

    public void writeClient(CompoundTag tag) {
        tag.putBoolean(TAG, warning);
    }

    public void readClient(CompoundTag tag) {
        warning = tag.getBoolean(TAG);
    }

    public static Component tooltip() {
        return Component.translatable("create_nuclear_power.overpressure").withStyle(ChatFormatting.RED);
    }
}
