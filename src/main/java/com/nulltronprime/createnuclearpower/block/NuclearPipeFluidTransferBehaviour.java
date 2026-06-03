package com.nulltronprime.createnuclearpower.block;

import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.PipeConnection;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public class NuclearPipeFluidTransferBehaviour extends FluidTransportBehaviour {

    public NuclearPipeFluidTransferBehaviour(SmartBlockEntity be) {
        super(be);
    }

    @Override
    public void addPressure(Direction side, boolean inbound, float pressure) {
        if (interfaces == null) {
            interfaces = new java.util.HashMap<>();
            for (Direction s : Direction.values()) {
                if (canHaveFlowToward(blockEntity.getBlockState(), s)) {
                    interfaces.put(s, new NuclearPipeConnection(s));
                }
            }
        }
        PipeConnection connection = interfaces.get(side);
        if (connection != null) {
            connection.addPressure(inbound, pressure);
        }
        blockEntity.sendData();
    }

    @Override
    public boolean canHaveFlowToward(BlockState state, Direction direction) {
        return true;
    }
}
