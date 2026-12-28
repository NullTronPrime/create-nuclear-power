package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.gas.GasNetwork;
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

public class GasPumpBlockEntity extends PumpBlockEntity {

    private static final float STRESS_MULTIPLIER = 16f;

    public GasPumpBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public GasPumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntityTypes.GAS_PUMP.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.removeIf(b -> b instanceof FluidTransportBehaviour);
        behaviours.add(new GasPumpFluidTransferBehaviour(this, this));
    }

    public Direction getGasOutputSide() {
        return getFront();
    }

    @Override
    public float calculateStressApplied() {
        float baseImpact = (float) BlockStressValues.getImpact(getStressConfigKey());
        this.lastStressApplied = baseImpact;
        return baseImpact * STRESS_MULTIPLIER;
    }

    @Override
    protected void distributePressureTo(Direction direction) {
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide)
            return;
        if (level.getGameTime() % GasNetwork.INTERVAL != 0L)
            return;
        GasNetwork.tickPump(level, this);
    }
}
