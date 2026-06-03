package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.fluids.pump.PumpBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class NuclearPumpBlock extends PumpBlock {

    public NuclearPumpBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntityType<? extends PumpBlockEntity> getBlockEntityType() {
        return ModBlockEntityTypes.NUCLEAR_PUMP.get();
    }
}
