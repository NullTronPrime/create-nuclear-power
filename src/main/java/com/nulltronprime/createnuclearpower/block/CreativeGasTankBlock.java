package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class CreativeGasTankBlock extends FluidTankBlock {

    public CreativeGasTankBlock(Properties properties) {
        super(properties, true);
    }

    @Override
    public BlockEntityType<? extends FluidTankBlockEntity> getBlockEntityType() {
        return ModBlockEntityTypes.CREATIVE_GAS_TANK.get();
    }
}
