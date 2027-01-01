package com.nulltronprime.createnuclearpower.heat;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

public interface HeatSource {

    double getTargetKelvin();

    double offerHeat(int ticks);

    void takeHeat(double heat);

    boolean isRemoved();

    static List<HeatSource> findBelow(Level level, BlockPos origin, int width) {
        List<HeatSource> found = new ArrayList<>();
        BlockPos first = origin.below();
        for (BlockPos pos : BlockPos.betweenClosed(first, first.offset(width - 1, 0, width - 1))) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof HeatSource source)
                found.add(source);
        }
        return found.isEmpty() ? List.of() : found;
    }

    static boolean anyHotter(List<HeatSource> sources, double kelvin) {
        for (HeatSource source : sources) {
            if (!source.isRemoved() && source.getTargetKelvin() > kelvin)
                return true;
        }
        return false;
    }

    static double warm(List<HeatSource> sources, double kelvin, double capacity, int ticks) {
        return warm(sources, kelvin, capacity, ticks, 1.0);
    }

    static double warm(List<HeatSource> sources, double kelvin, double capacity, int ticks,
                       double conductivityFactor) {
        int count = sources.size();
        double[] targets = new double[count];
        double[] left = new double[count];
        double[] given = new double[count];
        double factor = Double.isFinite(conductivityFactor) ? Math.max(0.0, conductivityFactor) : 1.0;
        for (int i = 0; i < count; i++) {
            HeatSource source = sources.get(i);
            targets[i] = source.isRemoved() ? 0.0 : source.getTargetKelvin();
            left[i] = targets[i] > kelvin ? source.offerHeat(ticks) * factor : 0.0;
        }
        while (true) {
            double nearest = Double.POSITIVE_INFINITY;
            double offered = 0.0;
            for (int i = 0; i < count; i++) {
                if (left[i] <= 0.0 || targets[i] <= kelvin)
                    continue;
                nearest = Math.min(nearest, targets[i]);
                offered += left[i];
            }
            if (offered <= 0.0)
                break;
            double share = Math.min(1.0, (nearest - kelvin) * capacity / offered);
            for (int i = 0; i < count; i++) {
                if (left[i] <= 0.0 || targets[i] <= kelvin)
                    continue;
                given[i] += left[i] * share;
                left[i] -= left[i] * share;
            }
            kelvin = share < 1.0 ? nearest : kelvin + offered / capacity;
        }
        for (int i = 0; i < count; i++) {
            if (given[i] > 0.0)
                sources.get(i).takeHeat(given[i]);
        }
        return kelvin;
    }
}
