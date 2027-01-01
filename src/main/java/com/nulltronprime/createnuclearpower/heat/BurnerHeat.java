package com.nulltronprime.createnuclearpower.heat;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public record BurnerHeat(int kindled, int seething, int nuclear) {

    public static final BurnerHeat NONE = new BurnerHeat(0, 0, 0);
    public static final double KINDLED_POWER = 10.0;
    public static final double SEETHING_POWER = 20.0;
    public static final double NUCLEAR_POWER = 40.0;

    public static BurnerHeat find(Level level, BlockPos origin, int width, int height) {
        int[] found = new int[3];
        BlockPos last = origin.offset(width - 1, height - 1, width - 1);
        count(level, origin.below(), last.atY(origin.getY() - 1), found);
        count(level, origin.above(height), last.above(), found);
        count(level, origin.west(), last.west(width), found);
        count(level, origin.east(width), last.east(), found);
        count(level, origin.north(), last.north(width), found);
        count(level, origin.south(width), last.south(), found);
        return found[0] + found[1] + found[2] == 0 ? NONE : new BurnerHeat(found[0], found[1], found[2]);
    }

    private static void count(Level level, BlockPos from, BlockPos to, int[] found) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            if (!level.isLoaded(pos))
                continue;
            HeatLevel heat = BlazeBurnerBlock.getHeatLevelOf(level.getBlockState(pos));
            if (heat == HeatLevel.FADING || heat == HeatLevel.KINDLED)
                found[0]++;
            else if (heat == HeatLevel.SEETHING)
                found[1]++;
            else if (heat.name().equals("NUCLEAR"))
                found[2]++;
        }
    }

    public boolean isActive() {
        return kindled + seething + nuclear > 0;
    }

    public double warm(double kelvin, double capacity, int ticks) {
        return warm(kelvin, capacity, ticks, 1.0);
    }

    public double warm(double kelvin, double capacity, int ticks, double conductivityFactor) {
        if (!Double.isFinite(capacity) || capacity <= 0.0)
            return kelvin;
        double power = kindled * KINDLED_POWER + seething * SEETHING_POWER + nuclear * NUCLEAR_POWER;
        double factor = Double.isFinite(conductivityFactor) ? Math.max(0.0, conductivityFactor) : 1.0;
        return kelvin + power * ticks * factor / capacity;
    }
}
