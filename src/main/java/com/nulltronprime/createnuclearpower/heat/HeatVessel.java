package com.nulltronprime.createnuclearpower.heat;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public interface HeatVessel {

    VesselHeat getHeat();

    static void neighbourChanged(Level level, BlockPos pos) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof HeatVessel vessel)
            vessel.getHeat().forgetBurners();
    }
}
