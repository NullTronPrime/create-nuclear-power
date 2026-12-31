package com.nulltronprime.createnuclearpower.gas;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashSet;
import java.util.Set;

public final class ContainerHeatSource {

    public static final double KINDLED_TEMPERATURE_K = 373.15;
    public static final double SEETHING_TEMPERATURE_K = 473.15;
    public static final double NUCLEAR_TEMPERATURE_K = 673.15;

    private ContainerHeatSource() {
    }

    public static HeatSource find(Level level, BlockPos origin, int width, int height) {
        if (level == null)
            return HeatSource.NONE;
        int vesselWidth = Math.max(1, width);
        int vesselHeight = Math.max(1, height);
        Set<BlockPos> checked = new HashSet<>();
        double targetTemperature = 0.0;
        int activeBurners = 0;
        for (int y = 0; y < vesselHeight; y++) {
            for (int x = 0; x < vesselWidth; x++) {
                for (int z = 0; z < vesselWidth; z++) {
                    if (vesselWidth > 1 && y > 0 && y < vesselHeight - 1
                            && x > 0 && x < vesselWidth - 1 && z > 0 && z < vesselWidth - 1)
                        continue;
                    BlockPos vesselPos = origin.offset(x, y, z);
                    for (Direction direction : Direction.values()) {
                        BlockPos neighbour = vesselPos.relative(direction);
                        if (!checked.add(neighbour) || !level.isLoaded(neighbour))
                            continue;
                        BlockState state = level.getBlockState(neighbour);
                        HeatLevel heat = BlazeBurnerBlock.getHeatLevelOf(state);
                        if (heat == HeatLevel.KINDLED) {
                            targetTemperature = Math.max(targetTemperature, KINDLED_TEMPERATURE_K);
                            activeBurners++;
                        } else if (heat == HeatLevel.SEETHING) {
                            targetTemperature = Math.max(targetTemperature, SEETHING_TEMPERATURE_K);
                            activeBurners++;
                        } else if (heat.name().equals("NUCLEAR")) {
                            targetTemperature = Math.max(targetTemperature, NUCLEAR_TEMPERATURE_K);
                            activeBurners++;
                        }
                    }
                }
            }
        }
        if (activeBurners == 0)
            return HeatSource.NONE;
        return new HeatSource(targetTemperature,
                activeBurners * GasThermal.HEATER_HEAT_TRANSFER_W_PER_K);
    }

    public record HeatSource(double temperatureK, double conductanceWPerK) {
        public static final HeatSource NONE = new HeatSource(0.0, 0.0);

        public boolean isActive() {
            return conductanceWPerK > 0.0;
        }
    }
}
