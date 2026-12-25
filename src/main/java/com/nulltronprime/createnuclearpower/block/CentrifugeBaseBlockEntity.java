package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class CentrifugeBaseBlockEntity extends KineticBlockEntity {

    public CentrifugeBaseBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntityTypes.CENTRIFUGE_BASE.get(), pos, state);
    }
}
