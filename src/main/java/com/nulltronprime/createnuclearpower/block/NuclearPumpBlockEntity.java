package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.pump.PumpBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class NuclearPumpBlockEntity extends PumpBlockEntity {

    private static final float FLOW_MULTIPLIER = 16f;
    private static final float STRESS_MULTIPLIER = 16f;

    private boolean distributingPressure = false;

    public NuclearPumpBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public NuclearPumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntityTypes.NUCLEAR_PUMP.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.removeIf(b -> b instanceof FluidTransportBehaviour);
        behaviours.add(new NuclearPumpFluidTransferBehaviour(this, this));
    }

    public boolean isPumpFront(Direction side) {
        return isFront(side);
    }

    @Override
    public float calculateStressApplied() {
        float baseImpact = (float) BlockStressValues.getImpact(getStressConfigKey());
        this.lastStressApplied = baseImpact;
        return baseImpact * STRESS_MULTIPLIER;
    }

    @Override
    public float getSpeed() {
        if (distributingPressure)
            return super.getSpeed() * FLOW_MULTIPLIER;
        return super.getSpeed();
    }

    @Override
    protected void distributePressureTo(Direction direction) {
        distributingPressure = true;
        try {
            super.distributePressureTo(direction);
        } finally {
            distributingPressure = false;
        }
    }
}
